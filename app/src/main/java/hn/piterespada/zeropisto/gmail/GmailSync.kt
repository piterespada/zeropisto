package hn.piterespada.zeropisto.gmail

import android.accounts.Account
import android.content.Context
import android.text.Html
import android.util.Base64
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.room.withTransaction
import androidx.work.*
import hn.piterespada.zeropisto.data.*
import hn.piterespada.zeropisto.security.Vault
import hn.piterespada.zeropisto.model.Ledger
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.UUID

object GmailAuth {
    const val SCOPE="https://www.googleapis.com/auth/gmail.readonly"
    fun request(email:String?=null)=AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).apply{
        if(email!=null)setAccount(Account(email,"com.google"))
    }.build()
}
class GmailApi(private val token:String){
    private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
    private suspend fun get(path:String):JSONObject=withContext(Dispatchers.IO){
        val connection=URL("https://gmail.googleapis.com/gmail/v1/users/me/"+path).openConnection() as javax.net.ssl.HttpsURLConnection
        try{
            connection.instanceFollowRedirects=false
            connection.connectTimeout=15000;connection.readTimeout=20000
            connection.setRequestProperty("Authorization","Bearer "+token)
            val status=connection.responseCode
            if(status!=200)throw GmailFailure(status)
            val bytes=connection.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=8_000_000);out.write(buf,0,n)};out.toByteArray()}
            JSONObject(String(bytes,Charsets.UTF_8))
        }finally{connection.disconnect()}
    }
    suspend fun email()=get("profile").getString("emailAddress").lowercase(java.util.Locale.ROOT)
    suspend fun page(query:String,cursor:String?):Pair<List<String>,String?>{
        val page=get("messages?maxResults=50&q="+enc(query)+(cursor?.let{"&pageToken="+enc(it)}?:""))
        val ids=page.optJSONArray("messages")
        return (0 until (ids?.length()?:0)).map{ids!!.getJSONObject(it).getString("id")} to page.optString("nextPageToken").takeIf{it.isNotBlank()}
    }
    private fun text(payload:JSONObject):String{
        val mime=payload.optString("mimeType")
        val data=payload.optJSONObject("body")?.optString("data").orEmpty()
        if(data.isNotEmpty()&&(mime=="text/plain"||mime=="text/html")){
            val decoded=String(Base64.decode(data,Base64.URL_SAFE or Base64.NO_WRAP),Charsets.UTF_8)
            return if(mime=="text/html")Html.fromHtml(decoded.replace(Regex("(?i)</(?:td|th|tr)>"),"<br>"),Html.FROM_HTML_MODE_LEGACY).toString() else decoded
        }
        val parts=payload.optJSONArray("parts")?:return ""
        val children=(0 until parts.length()).map{parts.getJSONObject(it)}
        if(mime=="multipart/alternative"){
            val plain=children.firstOrNull{it.optString("mimeType")=="text/plain"}
            if(plain!=null&&text(plain).isNotBlank())return text(plain)
        }
        return children.filter{it.optString("filename").isBlank()}.joinToString("\n"){text(it)}
    }
    suspend fun notice(email:String,id:String):BankNotice?{
        val m=get("messages/"+enc(id)+"?format=full")
        val p=m.getJSONObject("payload")
        val headers=p.optJSONArray("headers")
        val h=(0 until (headers?.length()?:0)).associate{val j=headers!!.getJSONObject(it);j.getString("name").lowercase(java.util.Locale.ROOT) to j.optString("value")}
        return BankParser.parse(email,id,h["from"].orEmpty(),h["subject"].orEmpty(),text(p),m.getString("internalDate").toLong())
    }
}
class GmailFailure(val status:Int):Exception("Gmail HTTP "+status)

object ImportCoordinator {
    private val mutex=Mutex()
    suspend fun sync(db:FinanceDatabase,token:String,mailbox:String):Int=mutex.withLock{
        val dao=db.finance();val api=GmailApi(token)
        require(api.email()==mailbox){"La cuenta autorizada no coincide."}
        val old=dao.mailboxes().firstOrNull{it.email==mailbox}?:return@withLock 0
        val started=System.currentTimeMillis()
        val query=BankParser.query+if(old.historyComplete&&old.lastSync>0)" after:"+((old.lastSync-7*86400000L).coerceAtLeast(0)/1000) else ""
        // Complete one historical page per invocation. For incremental scans retain the watermark until every page finishes.
        val (ids,next)=try{api.page(query,old.cursor)}catch(e:GmailFailure){
            if(e.status==400&&old.cursor!=null){dao.upsertMailbox(old.copy(cursor=null,status="Reiniciar página; no se duplicarán avisos."));return@withLock 0}
            throw e
        }
        var count=0
        for(id in ids){
            val notice=api.notice(mailbox,id)?:continue
            db.withTransaction{
                if(dao.mailboxes().any{it.email==mailbox}&&dao.insertNotice(notice)!=-1L)count++
            }
        }
        db.withTransaction{
            val current=dao.mailboxes().firstOrNull{it.email==mailbox}
            if(current!=null)dao.upsertMailbox(current.copy(cursor=next,historyComplete=old.historyComplete||next==null,lastSync=if(next==null){if(!old.historyComplete&&old.lastSync>0)old.lastSync else started} else if(!old.historyComplete&&old.lastSync==0L)started else old.lastSync,status=if(next!=null)"Hay más páginas pendientes." else "Sincronización completa."))
        }
        count
    }
    fun suggestedCategory(n:BankNotice,d:LedgerSnapshot):String{
        val name=Ledger.normalized(n.merchant)
        d.rules.firstOrNull{it.key==name}?.let{return it.categoryId}
        val normalized=BankParser.norm(n.merchant)
        val key=when {
            listOf("supermerc","restaur","pizza","cafe","comida","pollo").any{normalized.contains(it)}->"food"
            listOf("gasolin","texaco","puma","uber","combustible").any{normalized.contains(it)}->"car"
            listOf("farmacia","hospital","clinica").any{normalized.contains(it)}->"health"
            listOf("internet","energia","tigo","claro").any{normalized.contains(it)}->"bolt"
            listOf("netflix","spotify","cine","steam").any{normalized.contains(it)}->"game"
            else->"other"
        }
        return d.categories.firstOrNull{it.id=="default-"+key}?.id?:d.categories.firstOrNull()?.id.orEmpty()
    }
    fun linkKey(n:BankNotice)=n.mailbox+"|"+n.bank+"|"+(n.suffix?:"unknown")+"|"+n.currency
    suspend fun confirm(db:FinanceDatabase,n:BankNotice,accountId:String,description:String,amount:Long,category:String,remember:Boolean,epoch:Long)=db.withTransaction{
        val dao=db.finance()
        val actual=dao.notices().firstOrNull{it.id==n.id&&it.state=="review"}?:error("Aviso ya revisado.")
        val account=dao.allAccounts().firstOrNull{it.id==accountId&&!it.archived}?:error("Cuenta no disponible.")
        require(amount!=0L&&amount in -Ledger.MAX_MINOR..Ledger.MAX_MINOR&&description.isNotBlank()&&epoch<=System.currentTimeMillis())
        require(amount>0||dao.categories().any{it.id==category}){"Selecciona categoría."}
        require(dao.movementBySource("gmail:"+n.id)==null){"Aviso ya importado."}
        val m=Movement(UUID.randomUUID().toString(),account.id,description.trim(),amount,account.currency,epoch,if(amount<0)category else null,sourceKey="gmail:"+n.id,state="posted",originalCurrency=actual.currency?.takeIf{it!=account.currency&&actual.amountMinor!=null},originalMinor=actual.amountMinor?.let{kotlin.math.abs(it)}?.takeIf{actual.currency!=null&&actual.currency!=account.currency})
        dao.insertMovement(m)
        if(amount<0)dao.insertAllocations(listOf(Allocation(m.id,category,-amount)))
        dao.updateNotice(actual.copy(state="confirmed"))
        if(remember&&actual.suffix!=null&&actual.currency!=null)dao.upsertLink(BankLink(linkKey(actual),accountId))
    }
    suspend fun ignore(db:FinanceDatabase,n:BankNotice)=db.withTransaction{
        val dao=db.finance();dao.notices().firstOrNull{it.id==n.id&&it.state=="review"}?.let{dao.updateNotice(it.copy(state="ignored"))}
    }
}
class GmailWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){
        // Do not initialize a new vault from a worker; background sync is explicitly opted in.
        if(!applicationContext.getDatabasePath(FinanceDatabase.NAME).exists())return@withContext Result.success()
        val db=try{val secret=Vault(applicationContext).passphrase();try{FinanceDatabase.open(applicationContext,secret)}finally{secret.fill(0)}}catch(e:Exception){return@withContext Result.retry()}
        try{
            var retry=false
            for(mail in db.finance().mailboxes().filter{it.automatic}){
                try{
                    val auth=Identity.getAuthorizationClient(applicationContext).authorize(GmailAuth.request(mail.email)).await()
                    if(auth.hasResolution()||auth.accessToken.isNullOrBlank()){
                        db.finance().mailboxes().firstOrNull{it.email==mail.email}?.let{db.finance().upsertMailbox(it.copy(status="Reconecta Gmail desde la app."))}
                    }else ImportCoordinator.sync(db,requireNotNull(auth.accessToken),mail.email)
                }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){retry=true}
            }
            if(retry)Result.retry() else Result.success()
        }finally{db.close()}
    }
    companion object{
        fun schedule(context:Context){
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("gmail-sync-v3",ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<GmailWorker>(6,TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        }
    }
}
