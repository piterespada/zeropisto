package hn.piterespada.zeropisto.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class Release(val tag:String,val notes:String,val url:String,val sha256:String,val size:Long)
object VersionOrder{
    fun parts(tag:String):List<Int>?=Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(tag)?.groupValues?.drop(1)?.map{it.toIntOrNull()?:return null}
    fun newer(remote:String,installed:String):Boolean{
        val a=parts(remote)?:return false;val b=parts(installed)?:return false
        for(i in 0..2){if(a[i]!=b[i])return a[i]>b[i]}
        return false
    }
}
object Updates {
    private const val API="https://api.github.com/repos/piterespada/zeropisto/releases/latest"
    var available by mutableStateOf<Release?>(null);private set
    var busy by mutableStateOf(false);private set
    var status by mutableStateOf("");private set
    var progress by mutableFloatStateOf(0f);private set
    var ready by mutableStateOf<File?>(null);private set
    fun auto(ctx:Context)=ctx.getSharedPreferences("updates",0).getBoolean("auto",true)
    fun auto(ctx:Context,value:Boolean){ctx.getSharedPreferences("updates",0).edit().putBoolean("auto",value).apply()}
    private fun connection(url:String):HttpsURLConnection{
        val u=URL(url)
        require(u.protocol=="https"&&u.host in setOf("api.github.com","github.com","objects.githubusercontent.com","release-assets.githubusercontent.com","github-releases.githubusercontent.com"))
        return (u.openConnection() as HttpsURLConnection).apply{
            instanceFollowRedirects=false;connectTimeout=15000;readTimeout=30000
            setRequestProperty("User-Agent","ZeroPisto-Android")
        }
    }
    suspend fun check(ctx:Context){
        if(busy)return
        busy=true;status="Buscando versiones…"
        try{
            val current=ctx.packageManager.getPackageInfo(ctx.packageName,0).versionName?:"0.0.0"
            val r=withContext(Dispatchers.IO){
                val con=connection(API)
                try{
                    if(con.responseCode==404)return@withContext null
                    require(con.responseCode==200)
                    val j=JSONObject(con.inputStream.bufferedReader().use{it.readText()})
                    if(j.optBoolean("draft")||j.optBoolean("prerelease")||!VersionOrder.newer(j.getString("tag_name"),current))return@withContext null
                    val assets=j.getJSONArray("assets")
                    val a=(0 until assets.length()).map{assets.getJSONObject(it)}.firstOrNull{it.optString("name")=="ZeroPisto.apk"}?:return@withContext null
                    val digest=a.optString("digest").removePrefix("sha256:")
                    require(digest.matches(Regex("[a-fA-F0-9]{64}"))){"No hay digest verificable."}
                    val url=a.getString("browser_download_url")
                    require(url.startsWith("https://github.com/piterespada/zeropisto/releases/download/"))
                    Release(j.getString("tag_name"),j.optString("body").take(4000),url,digest.lowercase(),a.getLong("size"))
                }finally{con.disconnect()}
            }
            available=r;ready=null;status=if(r==null)"No hay una versión estable más reciente disponible." else "Nueva versión "+r.tag
        }catch(e:CancellationException){throw e}catch(e:Exception){status="No se pudo verificar la actualización. Intenta después."}
        finally{busy=false}
    }
    private fun certs(info:android.content.pm.PackageInfo?):Set<String>{
        return info?.signingInfo?.apkContentsSigners?.map{sig->MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString(""){"%02x".format(it)}}?.toSet().orEmpty()
    }
    suspend fun download(ctx:Context){
        val r=available?:return
        if(busy)return
        busy=true;progress=0f;ready=null;status="Descargando…"
        val dir=File(ctx.cacheDir,"updates").apply{mkdirs()}
        val partial=File(dir,"partial.apk");val file=File(dir,"ZeroPisto.apk")
        try{
            withContext(Dispatchers.IO){
                require(r.size in 1..200_000_000)
                var url=r.url
                var con=connection(url)
                var redirects=0
                try{
                    while(con.responseCode in 300..399){
                        require(++redirects<=5)
                        url=URL(URL(url),requireNotNull(con.getHeaderField("Location"))).toString()
                        con.disconnect();con=connection(url)
                    }
                    require(con.responseCode==200)
                    val hash=MessageDigest.getInstance("SHA-256")
                    var total=0L
                    con.inputStream.use{input->partial.outputStream().use{out->val buf=ByteArray(65536);while(true){
                        val n=input.read(buf);if(n<0)break
                        total+=n;require(total<=r.size);hash.update(buf,0,n);out.write(buf,0,n)
                        withContext(Dispatchers.Main){progress=total.toFloat()/r.size}
                    }}}
                    require(total==r.size&&hash.digest().joinToString(""){"%02x".format(it)}==r.sha256){"Integridad inválida."}
                    val pm=ctx.packageManager
                    val archive=pm.getPackageArchiveInfo(partial.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES)?:error("APK inválido.")
                    val installed=pm.getPackageInfo(ctx.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
                    require(archive.packageName==ctx.packageName&&archive.longVersionCode>installed.longVersionCode&&VersionOrder.newer(archive.versionName.orEmpty(),installed.versionName.orEmpty())&&VersionOrder.parts(archive.versionName.orEmpty())==VersionOrder.parts(r.tag)){"Versión o paquete incorrectos."}
                    require(certs(archive).isNotEmpty()&&certs(archive)==certs(installed)){"La firma no coincide. No se desinstalará la app."}
                    file.delete();require(partial.renameTo(file))
                }finally{con.disconnect()}
            }
            ready=file;status="APK verificado. Listo para instalar."
        }catch(e:CancellationException){throw e}catch(e:Exception){status=e.message?.takeIf{it.contains("firma")||it.contains("Integridad")||it.contains("Versión")}?: "No se pudo descargar o verificar el APK."}
        finally{partial.delete();busy=false}
    }
    fun install(ctx:Context){
        val file=ready?:return
        try{
            if(!ctx.packageManager.canRequestPackageInstalls()){
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                status="Autoriza la instalación de esta fuente y vuelve a pulsar Instalar.";return
            }
            val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".updates",file)
            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }catch(e:Exception){status="No se pudo abrir el instalador."}
    }
}
