package hn.piterespada.zeropisto.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.google.android.gms.auth.api.identity.Identity
import hn.piterespada.zeropisto.MainActivity
import hn.piterespada.zeropisto.data.*
import hn.piterespada.zeropisto.gmail.*
import hn.piterespada.zeropisto.model.Ledger
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.room.withTransaction
import java.time.LocalDate

@Composable internal fun GmailPanel(db:FinanceDatabase,s:FinanceSession){
    val ctx=LocalContext.current
    val activity=generateSequence(ctx){(it as? android.content.ContextWrapper)?.baseContext?.takeIf{base->base!==it}}.filterIsInstance<MainActivity>().firstOrNull()
    val scope=rememberCoroutineScope()
    var mails by remember{mutableStateOf(emptyList<Mailbox>())}
    var notices by remember{mutableStateOf(emptyList<BankNotice>())}
    var links by remember{mutableStateOf(emptyList<BankLink>())}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var email by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<BankNotice?>(null)}
    var showAll by remember{mutableStateOf(false)}
    val dao=db.finance()
    suspend fun refresh(){mails=dao.mailboxes();notices=dao.notices();links=dao.links()}
    LaunchedEffect(db){refresh()}
    suspend fun useToken(token:String){
        val address=GmailApi(token).email()
        if(email.isNotBlank()&&!email.trim().equals(address,true))error("La cuenta elegida no coincide.")
        db.withTransaction{if(dao.mailboxes().none{it.email==address})dao.upsertMailbox(Mailbox(address))}
        val n=ImportCoordinator.sync(db,token,address)
        status="Avisos nuevos: "+n
        refresh()
    }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){result->
        activity?.endDocumentPicker()
        scope.launch{
            try{
                val auth=Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(result.data)
                useToken(requireNotNull(auth.accessToken))
            }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){status="No se pudo conectar. Revisa consentimiento, cliente OAuth y conexión."}
            finally{busy=false}
        }
    }
    fun authorize(address:String){
        email=address
        busy=true;status=""
        scope.launch{
            var resolving=false
            try{
                val auth=Identity.getAuthorizationClient(ctx).authorize(GmailAuth.request(address.trim().takeIf{it.isNotBlank()})).await()
                if(auth.hasResolution()){
                    val intent=checkNotNull(auth.pendingIntent)
                    activity?.beginDocumentPicker()
                    launcher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                    resolving=true
                }else useToken(requireNotNull(auth.accessToken))
            }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){status="No se pudo conectar o sincronizar. Verifica el cliente OAuth y Gmail."}
            finally{if(!resolving)busy=false}
        }
    }
    Text("Gmail · avisos bancarios",style=MaterialTheme.typography.titleLarge)
    Text("Solo lectura. Se buscan correos de BAC y Occidente; no se envían ni modifican mensajes. Los avisos se revisan antes de afectar saldos.")
    OutlinedTextField(email,{email=it},label={Text("Correo de Google en el teléfono (opcional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Button(onClick={authorize(email)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Conectar / sincronizar Gmail")}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank())Text(status)
    mails.forEach{m->
        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
            Text(m.email,style=MaterialTheme.typography.titleMedium)
            Text(if(m.historyComplete)"Historial recorrido" else "Historial pendiente")
            if(m.status.isNotBlank())Text(m.status,style=MaterialTheme.typography.bodySmall)
            Row{Switch(m.automatic,{enabled->scope.launch{dao.mailboxes().firstOrNull{it.email==m.email}?.let{dao.upsertMailbox(it.copy(automatic=enabled))};if(enabled)GmailWorker.schedule(ctx);refresh()}});Text("Sincronización automática",Modifier.padding(top=12.dp,start=6.dp))}
            Row{TextButton(onClick={authorize(m.email)},enabled=!busy){Text("Sincronizar página")};TextButton(onClick={scope.launch{dao.disconnect(m.email);refresh()}},enabled=!busy){Text("Desconectar")}}
        }}
    }
    TextButton(onClick={scope.launch{refresh();s.run({})}}){Text("Actualizar bandeja")}
    Text("Por revisar: "+notices.count{it.state=="review"},style=MaterialTheme.typography.titleMedium)
    FilterChip(selected=showAll,onClick={showAll=!showAll},label={Text("Mostrar revisados")})
    val listed=notices.filter{showAll||it.state=="review"}
    listed.take(100).forEach{n->
        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
            Text(n.bank+" · "+n.merchant)
            Text(n.amountMinor?.let{Ledger.format(it,n.currency?:"HNL")}?:"Importe pendiente")
            Text(Ledger.date(n.epochMillis).toString()+" · "+n.reason,style=MaterialTheme.typography.bodySmall)
            if(n.state=="review")Row{TextButton(onClick={selected=n}){Text("Revisar")};TextButton(onClick={scope.launch{ImportCoordinator.ignore(db,n);refresh()}}){Text("Descartar")}} else Text(n.state)
        }}
    }
    if(listed.size>100)Text("Se muestran los 100 avisos más recientes; revisa o descarta para ver más.")
    selected?.let{n->
        val d=s.data;val accounts=d.accounts.filter{!it.archived}
        var account by remember(n.id){mutableStateOf(links.firstOrNull{it.key==ImportCoordinator.linkKey(n)}?.accountId?.takeIf{a->accounts.any{it.id==a}}?:accounts.firstOrNull{it.currency==n.currency}?.id?:accounts.firstOrNull()?.id.orEmpty())}
        var description by remember(n.id){mutableStateOf(n.merchant)}
        var amount by remember(n.id){mutableStateOf(n.amountMinor?.let{Ledger.input(kotlin.math.abs(it))}?:"")}
        var expense by remember(n.id){mutableStateOf(n.amountMinor==null||n.amountMinor<0)}
        var category by remember(n.id){mutableStateOf(ImportCoordinator.suggestedCategory(n,d))}
        var date by remember(n.id){mutableStateOf(Ledger.date(n.epochMillis).toString())}
        var rememberLink by remember(n.id){mutableStateOf(false)}
        var error by remember(n.id){mutableStateOf("")}
        var saving by remember(n.id){mutableStateOf(false)}
        val currency=accounts.find{it.id==account}?.currency?:"HNL"
        val possible=d.movements.any{m->m.accountId==account&&m.deletedAt==null&&m.amountMinor==n.amountMinor&&Ledger.date(m.epochMillis)==Ledger.date(n.epochMillis)}
        val other=notices.any{it.id!=n.id&&it.state=="confirmed"&&it.bank==n.bank&&it.amountMinor==n.amountMinor&&it.currency==n.currency&&Ledger.date(it.epochMillis)==Ledger.date(n.epochMillis)}
        Dialog(onDismissRequest={if(!saving)selected=null}){Surface(shape=MaterialTheme.shapes.large){Column(Modifier.padding(16.dp).heightIn(max=620.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Confirmar aviso",style=MaterialTheme.typography.titleLarge)
            Text(n.reason)
            if(possible||other)Text("Posible coincidencia con otro movimiento. No confirmes si ya lo registraste.",color=MaterialTheme.colorScheme.error)
            if(accounts.isEmpty())Text("Crea una cuenta antes de confirmar.")
            Choice("Cuenta",account,accounts.map{it.id to (it.name+" · "+it.currency)},{account=it})
            Row{FilterChip(expense,{expense=true},{Text("Gasto")});Spacer(Modifier.width(8.dp));FilterChip(!expense,{expense=false},{Text("Ingreso")})}
            OutlinedTextField(description,{description=it},label={Text("Comercio / descripción")})
            OutlinedTextField(amount,{amount=it},label={Text("Importe liquidado "+currency)})
            if(n.currency!=null&&n.currency!=currency)Text("Moneda distinta: introduce el importe liquidado en la moneda de la cuenta.")
            OutlinedTextField(date,{date=it},label={Text("Fecha de liquidación AAAA-MM-DD")})
            if(expense)Choice("Categoría",category,d.categories.map{it.id to it.name},{category=it})
            if(n.suffix!=null)Row{Checkbox(rememberLink,{rememberLink=it});Text("Recordar vinculación de cuenta")}
            Text("Confirma solo después de comprobar el movimiento bancario real. Transferencias propias: regístralas como transferencia y descarta el aviso.")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            Button(enabled=!saving&&accounts.isNotEmpty(),onClick={saving=true;scope.launch{
                try{
                    val v=Ledger.parse(amount);val day=LocalDate.parse(date);val epoch=if(day==Ledger.date(n.epochMillis))n.epochMillis else Ledger.dayMillis(day)
                    ImportCoordinator.confirm(db,n,account,description,if(expense)-v else v,category,rememberLink,epoch)
                    refresh();s.run({});selected=null
                }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){error=e.message?:"No se pudo confirmar."}finally{saving=false}
            }}){Text("Confirmar y contabilizar")}
            TextButton(onClick={selected=null},enabled=!saving){Text("Cancelar")}
        }}}
    }
}
