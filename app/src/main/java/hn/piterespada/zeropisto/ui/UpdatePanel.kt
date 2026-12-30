package hn.piterespada.zeropisto.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import hn.piterespada.zeropisto.updates.Updates
import kotlinx.coroutines.launch

@Composable internal fun UpdatePanel(){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var automatic by remember{mutableStateOf(Updates.auto(ctx))}
    Text("Actualizaciones",style=MaterialTheme.typography.titleLarge)
    Row{Switch(automatic,{automatic=it;Updates.auto(ctx,it)});Text("Buscar al iniciar",Modifier.padding(top=12.dp,start=8.dp))}
    OutlinedButton(onClick={scope.launch{Updates.check(ctx)}},enabled=!Updates.busy,modifier=Modifier.fillMaxWidth()){Text("Buscar actualizaciones")}
    if(Updates.status.isNotBlank())Text(Updates.status)
    if(Updates.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    Updates.available?.let{r->
        Text(r.tag,style=MaterialTheme.typography.titleMedium)
        Text(r.notes.ifBlank{"Nueva versión estable"})
        if(Updates.ready==null)Button(onClick={scope.launch{Updates.download(ctx)}},enabled=!Updates.busy){Text("Descargar APK")}
        else Button(onClick={Updates.install(ctx)}){Text("Instalar actualización")}
        if(Updates.busy&&Updates.progress>0)Text((Updates.progress*100).toInt().toString()+"%")
    }
}
