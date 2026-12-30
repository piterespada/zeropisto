package hn.piterespada.zeropisto.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import hn.piterespada.zeropisto.data.*
import hn.piterespada.zeropisto.MainActivity
import hn.piterespada.zeropisto.model.Ledger
import kotlinx.coroutines.*
import java.time.LocalDate
import java.math.BigDecimal

internal class FinanceSession(val store:FinanceStore,private val scope:CoroutineScope){
    var data by mutableStateOf(LedgerSnapshot());private set
    var busy by mutableStateOf(true);private set
    var ready by mutableStateOf(false);private set
    var error by mutableStateOf("");private set
    fun load(){ if(ready)return; run({}) }
    fun run(action:suspend FinanceStore.()->Unit,done:()->Unit={}){
        if(busy&&ready)return
        busy=true;error=""
        scope.launch{
            try{store.action();data=store.load();ready=true;done()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error=when(e){is IllegalArgumentException,is IllegalStateException->e.message?:"Revisa los datos.";else->"No se pudo completar la operación. Verifica los datos."}}
            finally{busy=false}
        }
    }
    fun clear(){error=""}
}
internal fun iconFor(key:String):ImageVector=when(key){
    "food"->Icons.Outlined.Restaurant;"car"->Icons.Outlined.DirectionsCar;"bag"->Icons.Outlined.ShoppingBag;"bolt"->Icons.Outlined.Bolt
    "game"->Icons.Outlined.SportsEsports;"health"->Icons.Outlined.FavoriteBorder;"person"->Icons.Outlined.Person
    "bank"->Icons.Outlined.AccountBalance;"cash"->Icons.Outlined.Payments;"other"->Icons.Outlined.MoreHoriz
    else->Icons.Outlined.AccountBalanceWallet
}
internal val iconKeys=listOf("wallet","bank","cash","food","car","bag","bolt","game","health","person","other")
@Composable internal fun Choice(label:String,value:String,options:List<Pair<String,String>>,onChange:(String)->Unit,modifier:Modifier=Modifier){
    var open by remember{mutableStateOf(false)}
    Box(modifier){
        OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){
            Text(label+": "+(options.find{it.first==value}?.second?:value),modifier=Modifier.weight(1f),maxLines=1)
            Icon(Icons.Outlined.ExpandMore,null)
        }
        DropdownMenu(expanded=open,onDismissRequest={open=false}){options.forEach{(id,n)->DropdownMenuItem(text={Text(n)},onClick={onChange(id);open=false})}}
    }
}
@Composable private fun Field(label:String,value:String,onChange:(String)->Unit,number:Boolean=false,enabled:Boolean=true){
    OutlinedTextField(value,onChange,label={Text(label)},singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth(),
        keyboardOptions=KeyboardOptions(keyboardType=if(number)KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun Editor(title:String,busy:Boolean,close:()->Unit,save:()->Unit,body:@Composable ColumnScope.()->Unit){
    Dialog(onDismissRequest={if(!busy)close()}){
        Surface(shape=RoundedCornerShape(16.dp),tonalElevation=3.dp){
            Column(Modifier.padding(16.dp).heightIn(max=620.dp)){
                Text(title,style=MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp),content=body)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                    TextButton(onClick=close,enabled=!busy){Text("Cancelar")}
                    Button(onClick=save,enabled=!busy){Text(if(busy)"Guardando…" else "Guardar")}
                }
            }
        }
    }
}
@Composable private fun Failure(s:FinanceSession){
    if(s.error.isNotEmpty())Text(s.error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
}
@Composable private fun ColorChoice(color:Int,onColor:(Int)->Unit){
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Defaults.palette.forEach{c->Surface(color=Color(c),shape=RoundedCornerShape(10.dp),modifier=Modifier.size(32.dp).clickable{onColor(c)}){
            if(c==color)Icon(Icons.Outlined.Check,"Color seleccionado",Modifier.padding(6.dp),tint=Color.Black)
        }}
    }
}
@Composable internal fun AccountsScreen(s:FinanceSession){
    val d=s.data
    var editing by remember{mutableStateOf<Account?>(null)}
    var editor by remember{mutableStateOf(false)}
    var reconciling by remember{mutableStateOf<Account?>(null)}
    var history by remember{mutableStateOf<String?>(null)}
    var archived by remember{mutableStateOf(false)}
    var hidden by remember{mutableStateOf(false)}
    var rateOpen by remember{mutableStateOf(false)}
    var rateText by remember{mutableStateOf("")}
    var manualRate by remember{mutableStateOf<BigDecimal?>(null)}
    val accounts=d.accounts.filter{if(archived)it.archived else !it.archived}
    val totalH=d.accounts.filter{!it.archived&&!it.excluded&&it.currency=="HNL"}.sumOf{Ledger.balance(it,d.movements)}
    val totalU=d.accounts.filter{!it.archived&&!it.excluded&&it.currency=="USD"}.sumOf{Ledger.balance(it,d.movements)}
    fun amount(n:Long,c:String)=if(hidden)"••••••" else Ledger.format(n,c)
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Text("Saldo registrado",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f));IconButton(onClick={hidden=!hidden}){Icon(if(hidden)Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,"Ocultar montos")}}
        Text(amount(totalH,"HNL"),style=MaterialTheme.typography.headlineMedium)
        Text(amount(totalU,"USD"),style=MaterialTheme.typography.titleLarge)
        manualRate?.let{r->Text("Equivalente estimado: "+amount(totalH+Ledger.conversion(totalU,r),"HNL"),style=MaterialTheme.typography.bodyMedium)}
        Row{TextButton(onClick={rateOpen=true}){Text("Tasa manual")};TextButton(onClick={archived=!archived}){Text(if(archived)"Ver activas" else "Ver archivadas")}}
        Failure(s)
        Button(onClick={s.clear();editing=null;editor=true},modifier=Modifier.fillMaxWidth(),enabled=!s.busy){Icon(Icons.Outlined.Add,null);Text("Nueva cuenta")}
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(vertical=12.dp)){
            items(accounts,key={it.id}){a->
                val c=Color(if(a.color==0)Defaults.palette[0] else a.color)
                Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(12.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Surface(color=c.copy(alpha=.18f),shape=RoundedCornerShape(12.dp)){Icon(iconFor(a.icon),null,Modifier.padding(12.dp),tint=c)}
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)){Text(a.name,style=MaterialTheme.typography.titleMedium);Text(a.currency+if(a.excluded)" · Excluida" else "",style=MaterialTheme.typography.labelMedium)}
                            Text(amount(Ledger.balance(a,d.movements),a.currency))
                        }
                        Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
                            TextButton(onClick={s.clear();editing=a;editor=true}){Text("Editar")}
                            TextButton(onClick={history=if(history==a.id)null else a.id}){Text("Historial")}
                            if(!a.archived)TextButton(onClick={s.clear();reconciling=a}){Text("Conciliar")}
                        }
                        if(history==a.id){
                            val period=d.movements.filter{Ledger.posted(it)&&it.accountId==a.id&&it.kind=="normal"}
                            Text("Entradas: "+amount(period.filter{it.amountMinor>0}.sumOf{it.amountMinor},a.currency))
                            Text("Salidas: "+amount(-period.filter{it.amountMinor<0}.sumOf{it.amountMinor},a.currency))
                            Text("Saldo inicial: "+amount(a.openingMinor,a.currency))
                            d.movements.filter{Ledger.posted(it)&&it.accountId==a.id&&it.epochMillis>=a.openingEpoch}.sortedByDescending{it.epochMillis}.take(20).forEach{m->
                                Text(Ledger.date(m.epochMillis).toString()+" · "+amount(Ledger.balance(a,d.movements,m.epochMillis+1),a.currency),style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if(accounts.isEmpty())item{Text(if(archived)"No hay cuentas archivadas." else "Agrega BAC, Occidente o efectivo para empezar.")}
        }
    }
    if(editor)AccountEditor(s,editing){editor=false}
    reconciling?.let{a->
        var actual by remember(a.id){mutableStateOf(Ledger.input(Ledger.balance(a,d.movements)))}
        var note by remember(a.id){mutableStateOf("")}
        Editor("Conciliar "+a.name,s.busy,{reconciling=null},{
            s.run({reconcile(a.id,Ledger.parse(actual,true),note)},{reconciling=null})
        }){Text("Saldo calculado: "+Ledger.format(Ledger.balance(a,d.movements),a.currency));Field("Saldo bancario real",actual,{actual=it},true);Field("Nota",note,{note=it});Text("La diferencia es un ajuste, no un gasto ni ingreso.");Failure(s)}
    }
    if(rateOpen)Editor("Tasa de referencia HNL por USD",false,{rateOpen=false},{
        manualRate=runCatching{BigDecimal(rateText.replace(',','.')).takeIf{it>BigDecimal.ZERO&&it<=BigDecimal(1000)}}.getOrNull()
        rateOpen=false
    }){Field("Lempiras por dólar",rateText,{rateText=it},true);Text("Estimación de esta sesión. No modifica los saldos ni sustituye el monto liquidado por el banco.")}
}
@Composable private fun AccountEditor(s:FinanceSession,a:Account?,close:()->Unit){
    var name by remember{mutableStateOf(a?.name?:"")}
    var currency by remember{mutableStateOf(a?.currency?:"HNL")}
    var opening by remember{mutableStateOf(Ledger.input(a?.openingMinor?:0))}
    var date by remember{mutableStateOf(a?.openingEpoch?.takeIf{it>0}?.let{Ledger.date(it).toString()}?:Ledger.today().toString())}
    var color by remember{mutableIntStateOf(a?.color?.takeIf{it!=0}?:Defaults.palette[0])}
    var icon by remember{mutableStateOf(a?.icon?:"wallet")}
    var excluded by remember{mutableStateOf(a?.excluded?:false)}
    var archived by remember{mutableStateOf(a?.archived?:false)}
    val hasHistory=a!=null&&s.data.movements.any{it.accountId==a.id}
    Editor(if(a==null)"Nueva cuenta" else "Editar cuenta",s.busy,close,{
        s.run({account(a,name,currency,Ledger.parse(opening,true),if(a!=null&&a.openingEpoch==0L&&hasHistory)0L else Ledger.dayMillis(LocalDate.parse(date)),color,icon,excluded,archived)},close)
    }){
        Field("Nombre",name,{name=it})
        if(!hasHistory){Choice("Moneda",currency,listOf("HNL" to "Lempiras","USD" to "Dólares"),{currency=it});Field("Saldo inicial",opening,{opening=it},true);Field("Fecha de referencia (AAAA-MM-DD)",date,{date=it})}
        else Text("El saldo de referencia y la moneda se conservan. Usa conciliación para ajustes.")
        ColorChoice(color){color=it};Choice("Icono",icon,iconKeys.map{it to it},{icon=it})
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(excluded,{excluded=it});Text("Excluir del saldo total")}
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(archived,{archived=it});Text("Archivar cuenta")}
        Failure(s)
    }
}
private data class EditRequest(val movement:Movement?=null,val transfer:Boolean=false)
@Composable internal fun MovementsScreen(s:FinanceSession){
    val d=s.data
    var query by remember{mutableStateOf("")};var type by remember{mutableStateOf("all")}
    var account by remember{mutableStateOf("all")};var category by remember{mutableStateOf("all")}
    var period by remember{mutableStateOf("Todos")};var showTrash by remember{mutableStateOf(false)}
    var editor by remember{mutableStateOf<EditRequest?>(null)}
    var inspect by remember{mutableStateOf<Movement?>(null)}
    var confirm by remember{mutableStateOf<Movement?>(null)}
    val visible=d.movements.filter{m->
        (m.deletedAt!=null)==showTrash&&(m.transferId==null||m.amountMinor<0||account==m.accountId)&&
        (account=="all"||m.accountId==account)&&(category=="all"||m.categoryId==category||d.parts(m).containsKey(category))&&
        (query.isBlank()||(m.description+" "+d.accounts.find{it.id==m.accountId}?.name).contains(query,true))&&
        (type=="all"||type=="expense"&&m.kind=="normal"&&m.amountMinor<0||type=="income"&&m.kind=="normal"&&m.amountMinor>0||type==m.kind)&&
        (period=="Todos"||Ledger.date(m.epochMillis).let{it>=Ledger.range(period).first&&it<=Ledger.range(period).second})
    }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
        Row{Button(onClick={s.clear();editor=EditRequest()},enabled=!s.busy&&d.accounts.any{!it.archived},modifier=Modifier.weight(1f)){Text("+ Movimiento")};Spacer(Modifier.width(8.dp));OutlinedButton(onClick={s.clear();editor=EditRequest(transfer=true)},enabled=d.accounts.count{!it.archived}>=2&&!s.busy){Text("Transferir")}}
        if(d.accounts.none{!it.archived})Text("Crea una cuenta para registrar movimientos.")
        Field("Buscar",query,{query=it})
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Choice("Tipo",type,listOf("all" to "Todos","expense" to "Gastos","income" to "Ingresos","transfer" to "Transferencias","adjustment" to "Ajustes"),{type=it},Modifier.weight(1f))
            Choice("Cuenta",account,listOf("all" to "Todas")+d.accounts.map{it.id to it.name},{account=it},Modifier.weight(1f))
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Choice("Categoría",category,listOf("all" to "Todas")+d.categories.map{it.id to it.name},{category=it},Modifier.weight(1f))
            Choice("Periodo",period,listOf("Todos","Mes","31 días","Semana","Quincena").map{it to it},{period=it},Modifier.weight(1f))
        }
        TextButton(onClick={showTrash=!showTrash}){Text(if(showTrash)"Ver movimientos" else "Papelera")}
        Failure(s)
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
            items(visible,key={it.id}){m->
                val cat=d.categories.find{it.id==m.categoryId}
                val c=Color(cat?.color?:Defaults.palette[0])
                Row(Modifier.fillMaxWidth().clickable{inspect=m}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                    Surface(color=c.copy(alpha=.18f),shape=RoundedCornerShape(12.dp)){Icon(if(m.kind=="transfer")Icons.Outlined.SwapHoriz else iconFor(cat?.icon?:"other"),null,Modifier.padding(12.dp),tint=c)}
                    Column(Modifier.weight(1f).padding(horizontal=10.dp)){Text(m.description);Text(Ledger.date(m.epochMillis).toString()+" · "+(d.accounts.find{it.id==m.accountId}?.name?:"Cuenta"),style=MaterialTheme.typography.labelSmall)}
                    Text(Ledger.format(m.amountMinor,m.currency),color=if(m.amountMinor>0)Color(0xFF2EBB87) else MaterialTheme.colorScheme.onSurface)
                }
            }
            if(visible.isEmpty())item{Text("No hay movimientos con estos filtros.")}
        }
    }
    editor?.let{e->if(e.transfer)TransferEditor(s,e.movement){editor=null} else MovementEditor(s,e.movement){editor=null}}
    inspect?.let{original->
        val m=d.movements.find{it.id==original.id}?:original
        MovementDetails(s,m,{inspect=null},{inspect=null;editor=EditRequest(m,m.kind=="transfer")},{inspect=null;confirm=m})
    }
    confirm?.let{m->AlertDialog(onDismissRequest={confirm=null},title={Text(if(m.deletedAt==null)"Mover a papelera" else "Restaurar movimiento")},text={Text(if(m.transferId!=null)"Se aplicará a las dos partes de la transferencia." else m.description)},confirmButton={TextButton(onClick={s.run({trash(m,m.deletedAt!=null)},{confirm=null})},enabled=!s.busy){Text("Confirmar")}},dismissButton={TextButton(onClick={confirm=null}){Text("Cancelar")}})}
}
@Composable private fun MovementEditor(s:FinanceSession,m:Movement?,close:()->Unit){
    val d=s.data;val accounts=d.accounts.filter{!it.archived||it.id==m?.accountId}
    var account by remember{mutableStateOf(m?.accountId?:accounts.firstOrNull()?.id.orEmpty())}
    var desc by remember{mutableStateOf(m?.description?:"")};var amount by remember{mutableStateOf(m?.amountMinor?.let{Ledger.input(kotlin.math.abs(it))}?:"")}
    var date by remember{mutableStateOf(m?.let{Ledger.date(it.epochMillis).toString()}?:Ledger.today().toString())}
    var expense by remember{mutableStateOf(m==null||m.amountMinor<0)}
    val existing=m?.let{d.parts(it)}?:emptyMap()
    var cat by remember{mutableStateOf(existing.keys.firstOrNull()?:d.categories.firstOrNull()?.id.orEmpty())}
    var split by remember{mutableStateOf(existing.size>1)}
    var parts by remember{mutableStateOf(existing.mapValues{Ledger.input(it.value)})}
    var rule by remember{mutableStateOf(false)}
    var orig by remember{mutableStateOf(m?.originalMinor!=null)}
    var originalAmount by remember{mutableStateOf(m?.originalMinor?.let{Ledger.input(it)}?:"")}
    val currency=accounts.find{it.id==account}?.currency?:"HNL"
    val auto=d.rules.firstOrNull{it.key==Ledger.normalized(desc)}?.categoryId
    LaunchedEffect(auto){if(auto!=null&&m==null&&!split)cat=auto}
    Editor(if(m==null)"Nuevo movimiento" else "Editar movimiento",s.busy,close,{
        s.run({
            val n=Ledger.parse(amount);val day=LocalDate.parse(date)
            val epoch=if(m!=null&&day==Ledger.date(m.epochMillis))m.epochMillis else if(day==Ledger.today())System.currentTimeMillis() else Ledger.dayMillis(day)
            val allocations=if(!expense)emptyMap() else if(split)parts.filterValues{it.isNotBlank()}.mapValues{Ledger.parse(it.value)} else mapOf(cat to n)
            normal(m,account,desc,if(expense)-n else n,epoch,allocations,rule,if(orig)if(currency=="USD")"HNL" else "USD" else null,if(orig)Ledger.parse(originalAmount) else null)
        },close)
    }){
        Row{FilterChip(selected=expense,onClick={expense=true},label={Text("Gasto")});Spacer(Modifier.width(8.dp));FilterChip(selected=!expense,onClick={expense=false},label={Text("Ingreso")})}
        Choice("Cuenta",account,accounts.map{it.id to (it.name+" · "+it.currency)},{account=it})
        Field("Descripción o comercio",desc,{desc=it});Field("Importe liquidado ("+currency+")",amount,{amount=it},true)
        Field("Fecha AAAA-MM-DD",date,{date=it})
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(orig,{orig=it});Text("Compra en otra moneda")}
        if(orig)Field("Importe original ("+(if(currency=="USD")"HNL" else "USD")+")",originalAmount,{originalAmount=it},true)
        if(expense){
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(split,{split=it});Text("Dividir entre categorías")}
            if(split){
                d.categories.forEach{c->Field(c.name,parts[c.id]?:"",{v->parts=parts+(c.id to v)},true)}
                Text("La suma debe coincidir con el importe liquidado.")
            } else {
                Choice("Categoría",cat,d.categories.map{it.id to it.name},{cat=it})
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(rule,{rule=it});Text("Recordar categoría del comercio")}
            }
        }
        Failure(s)
    }
}
@Composable private fun TransferEditor(s:FinanceSession,m:Movement?,close:()->Unit){
    val d=s.data;val ac=d.accounts.filter{!it.archived}
    val pair=d.movements.filter{m?.transferId!=null&&it.transferId==m.transferId}
    var from by remember{mutableStateOf(pair.find{it.amountMinor<0}?.accountId?:ac.firstOrNull()?.id.orEmpty())}
    var to by remember{mutableStateOf(pair.find{it.amountMinor>0}?.accountId?:ac.firstOrNull{it.id!=from}?.id.orEmpty())}
    var amount by remember{mutableStateOf(pair.find{it.amountMinor<0}?.let{Ledger.input(-it.amountMinor)}?:"")}
    var received by remember{mutableStateOf(pair.find{it.amountMinor>0}?.let{Ledger.input(it.amountMinor)}?:"")}
    var desc by remember{mutableStateOf(m?.description?:"")}
    var date by remember{mutableStateOf(m?.let{Ledger.date(it.epochMillis).toString()}?:Ledger.today().toString())}
    val a=ac.find{it.id==from};val b=ac.find{it.id==to}
    val cross=a?.currency!=b?.currency
    Editor("Transferencia propia",s.busy,close,{
        s.run({val n=Ledger.parse(amount);val day=LocalDate.parse(date);transfer(m,from,to,n,if(cross)Ledger.parse(received) else n,desc,if(m!=null&&day==Ledger.date(m.epochMillis))m.epochMillis else if(day==Ledger.today())System.currentTimeMillis() else Ledger.dayMillis(day))},close)
    }){
        Choice("Origen",from,ac.map{it.id to it.name+" · "+it.currency},{from=it;if(to==it)to=ac.firstOrNull{acc->acc.id!=it}?.id.orEmpty()})
        Choice("Destino",to,ac.filter{it.id!=from}.map{it.id to it.name+" · "+it.currency},{to=it})
        Field("Importe enviado ("+(a?.currency?:"")+")",amount,{amount=it},true)
        if(cross)Field("Importe recibido ("+(b?.currency?:"")+")",received,{received=it},true)
        Field("Descripción",desc,{desc=it});Field("Fecha AAAA-MM-DD",date,{date=it})
        Text("No se contabiliza como ingreso ni gasto.");Failure(s)
    }
}
@Composable private fun MovementDetails(s:FinanceSession,m:Movement,close:()->Unit,edit:()->Unit,trash:()->Unit){
    val d=s.data;val ctx=LocalContext.current
    val activity=generateSequence(ctx){(it as? android.content.ContextWrapper)?.baseContext?.takeIf{base->base!==it}}.filterIsInstance<MainActivity>().firstOrNull()
    var exportId by remember{mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        activity?.endDocumentPicker()
        if(uri!=null)s.run({
            val r=withContext(Dispatchers.IO){
                val resolver=ctx.contentResolver
                val mime=resolver.getType(uri)?:"application/octet-stream"
                val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"comprobante"
                val bytes=resolver.openInputStream(uri)?.use{java.io.ByteArrayOutputStream().use{out->val buffer=ByteArray(8192);while(true){val n=it.read(buffer);if(n<0)break;require(out.size()+n<=5_000_000){"Comprobante demasiado grande."};out.write(buffer,0,n)};out.toByteArray()}}?:error("No se pudo leer el comprobante.")
                Triple(name,mime,bytes)
            }
            receipt(m.id,r.first,r.second,r.third)
        })
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        activity?.endDocumentPicker()
        if(uri!=null&&exportId.isNotEmpty())s.run({val bytes=receiptBytes(exportId);withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri)?.use{it.write(bytes)}?:error("No se pudo guardar.")}})
    }
    var remove by remember{mutableStateOf<String?>(null)}
    Dialog(onDismissRequest=close){Surface(shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(16.dp).heightIn(max=620.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(m.description,style=MaterialTheme.typography.titleLarge);Text(Ledger.format(m.amountMinor,m.currency),style=MaterialTheme.typography.headlineMedium)
        Text(Ledger.date(m.epochMillis).toString()+" · "+(d.accounts.find{it.id==m.accountId}?.name?:""))
        if(m.originalMinor!=null&&m.originalCurrency!=null)Text("Original: "+Ledger.format(m.originalMinor,m.originalCurrency))
        if(m.kind=="transfer")d.movements.filter{it.transferId==m.transferId&&it.id!=m.id}.forEach{other->Text("Contraparte: "+Ledger.format(other.amountMinor,other.currency)+" · "+(d.accounts.find{it.id==other.accountId}?.name?:""))}
        d.parts(m).forEach{(id,n)->Text((d.categories.find{it.id==id}?.name?:"Otros")+" · "+Ledger.format(n,m.currency))}
        if(m.kind=="adjustment")Text("Ajuste de conciliación")
        Text("Comprobantes",style=MaterialTheme.typography.titleMedium)
        d.receipts.filter{it.movementId==m.id}.forEach{r->Row(verticalAlignment=Alignment.CenterVertically){Text(r.name,modifier=Modifier.weight(1f));IconButton(onClick={exportId=r.id;activity?.beginDocumentPicker();export.launch(r.name)}){Icon(Icons.Outlined.Download,"Guardar copia")};IconButton(onClick={remove=r.id}){Icon(Icons.Outlined.DeleteOutline,"Eliminar comprobante")}}}
        if(m.deletedAt==null){
            OutlinedButton(onClick={activity?.beginDocumentPicker();picker.launch(arrayOf("image/*","application/pdf"))},enabled=!s.busy){Text("Adjuntar imagen o PDF")}
            if(m.kind!="adjustment"&&m.sourceKey==null)Button(onClick=edit,enabled=!s.busy){Text("Editar")}
        }
        TextButton(onClick=trash,enabled=!s.busy){Text(if(m.deletedAt==null)"Mover a papelera" else "Restaurar")}
        TextButton(onClick=close){Text("Cerrar")};Failure(s)
    }}}
    remove?.let{id->AlertDialog(onDismissRequest={remove=null},title={Text("Eliminar comprobante")},text={Text("Se eliminará la copia de ZeroPisto, no el archivo original.")},confirmButton={TextButton(onClick={s.run({removeReceipt(id)},{remove=null})}){Text("Eliminar")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancelar")}})}
}
@Composable internal fun CategorySettings(s:FinanceSession){
    val d=s.data;var editor by remember{mutableStateOf(false)};var editing by remember{mutableStateOf<LedgerCategory?>(null)}
    var ruleEditor by remember{mutableStateOf(false)};var ruleKey by remember{mutableStateOf("")};var ruleCat by remember{mutableStateOf("")}
    Button(onClick={editing=null;editor=true}){Text("Nueva categoría")}
    d.categories.forEach{c->Row(Modifier.fillMaxWidth().clickable{editing=c;editor=true}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Icon(iconFor(c.icon),null,tint=Color(c.color));Text(c.name,Modifier.weight(1f).padding(horizontal=10.dp));Icon(Icons.Outlined.Edit,null)}}
    HorizontalDivider();Text("Reglas automáticas",style=MaterialTheme.typography.titleLarge)
    Button(onClick={ruleKey="";ruleCat=d.categories.firstOrNull()?.id.orEmpty();ruleEditor=true}){Text("Nueva regla")}
    d.rules.forEach{r->Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable{ruleKey=r.key;ruleCat=r.categoryId;ruleEditor=true}){Text(r.key);Text(d.categories.find{it.id==r.categoryId}?.name?:"Categoría",style=MaterialTheme.typography.labelSmall)};IconButton(onClick={s.run({removeRule(r.key)})},enabled=!s.busy){Icon(Icons.Outlined.DeleteOutline,"Eliminar regla")}}}
    Failure(s)
    if(editor){
        var name by remember{mutableStateOf(editing?.name?:"")};var color by remember{mutableIntStateOf(editing?.color?:Defaults.palette[0])};var icon by remember{mutableStateOf(editing?.icon?:"other")}
        Editor("Categoría",s.busy,{editor=false},{s.run({category(editing,name,color,icon)},{editor=false})}){Field("Nombre",name,{name=it});ColorChoice(color){color=it};Choice("Icono",icon,iconKeys.map{it to it},{icon=it});Failure(s)}
    }
    if(ruleEditor)Editor("Regla de comercio exacto",s.busy,{ruleEditor=false},{s.run({rule(ruleKey,ruleCat)},{ruleEditor=false})}){Field("Comercio",ruleKey,{ruleKey=it});Choice("Categoría",ruleCat,d.categories.map{it.id to it.name},{ruleCat=it});Failure(s)}
}
