package hn.piterespada.zeropisto.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import androidx.navigation.NavGraph.Companion.findStartDestination
import hn.piterespada.zeropisto.R
import hn.piterespada.zeropisto.model.ChartMath
import hn.piterespada.zeropisto.model.Ledger
import hn.piterespada.zeropisto.data.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.*

private data class Tab(val route: String, val name: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("stats","Estadísticas",Icons.Outlined.PieChart), Tab("movements","Movimientos",Icons.Outlined.SwapHoriz),
    Tab("accounts","Cuentas",Icons.Outlined.AccountBalanceWallet), Tab("budgets","Presupuestos",Icons.Outlined.TrackChanges),
    Tab("calendar","Calendario",Icons.Outlined.CalendarToday))
private data class Category(val name:String,val color:Color,val icon:ImageVector,val amount:Long,val merchant:String)
private val categories = listOf(
    Category("Alimentación",Color(0xFF9561E2),Icons.Outlined.Restaurant,420000,"Supermercado"),
    Category("Transporte",Color(0xFF2EBB87),Icons.Outlined.DirectionsCar,280000,"Transporte"),
    Category("Compras",Color(0xFFFF9D42),Icons.Outlined.ShoppingBag,190000,"Compra en línea"),
    Category("Servicios",Color(0xFF438FE9),Icons.Outlined.Bolt,140000,"Internet"),
    Category("Entretenimiento",Color(0xFFEC639A),Icons.Outlined.SportsEsports,95000,"Videojuegos"),
    Category("Salud",Color(0xFFE3C34F),Icons.Outlined.FavoriteBorder,120000,"Farmacia"))
private fun money(minor: Long) = "L " + String.format(Locale.US,"%,.2f", minor / 100.0)

@Composable fun LockScreen(busy:Boolean, message:String, unlock:()->Unit, demo:()->Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), verticalArrangement=Arrangement.Center, horizontalAlignment=Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.ic_coin), "Moneda ZeroPisto", Modifier.size(104.dp))
            Spacer(Modifier.height(20.dp))
            Text("ZeroPisto",style=MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(24.dp))
            Button(onClick=unlock,enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text(if(busy) "Abriendo bóveda…" else "Desbloquear") }
            OutlinedButton(onClick=demo,enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Explorar demostración") }
            if(message.isNotEmpty()) Text(message,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ZeroApp(demo:Boolean, db:FinanceDatabase?, mode:ThemeMode, onMode:(ThemeMode)->Unit, onLock:()->Unit) {
    val scope=rememberCoroutineScope()
    val session=remember(db){db?.let{FinanceSession(FinanceStore(it),scope)}}
    LaunchedEffect(session){session?.load()}
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route
    Scaffold(topBar={
        TopAppBar(title={Text(if(route=="settings") "Configuración" else tabs.find{it.route==route}?.name ?: "ZeroPisto")},
            actions={
                if(route!="settings" && hn.piterespada.zeropisto.updates.Updates.available!=null) TextButton(onClick={nav.navigate("settings"){launchSingleTop=true}}){Text("Actualizar")}
                if(route!="settings") IconButton(onClick={nav.navigate("settings"){launchSingleTop=true}}) {Icon(Icons.Outlined.Settings,"Configuración")}
                IconButton(onClick=onLock){Icon(Icons.Outlined.Lock,"Bloquear")}
            })
    }, bottomBar={
        NavigationBar {
            tabs.forEach{t ->
                NavigationBarItem(selected=route==t.route, onClick={
                    nav.navigate(t.route){popUpTo(nav.graph.findStartDestination().id){saveState=true};launchSingleTop=true;restoreState=true}
                }, icon={Icon(t.icon,t.name)}, label={Text(t.name,style=MaterialTheme.typography.labelSmall,maxLines=1)}, alwaysShowLabel=false)
            }
        }
    }){padding ->
        NavHost(nav,startDestination="stats",modifier=Modifier.padding(padding).fillMaxSize()) {
            composable("stats"){if(demo) Stats(true) else if(session?.ready==true) RealStats(session.data) else Loading(session)}
            composable("movements"){if(session?.ready==true)MovementsScreen(session) else if(demo)Pending("Movimientos",Icons.Outlined.SwapHoriz) else Loading(session)}
            composable("accounts"){if(session?.ready==true)AccountsScreen(session) else if(demo)Pending("Cuentas",Icons.Outlined.AccountBalanceWallet) else Loading(session)}
            tabs.drop(3).forEach { t -> composable(t.route){Pending(t.name,t.icon)} }
            composable("settings"){
                Column(Modifier.padding(20.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("Apariencia",style=MaterialTheme.typography.titleLarge)
                    ThemeMode.entries.forEach{m ->
                        Row(Modifier.fillMaxWidth().clickable{onMode(m)},verticalAlignment=Alignment.CenterVertically){
                            RadioButton(selected=mode==m,onClick={onMode(m)})
                            Text(when(m){ThemeMode.SYSTEM->"Sistema";ThemeMode.DARK->"Oscuro";ThemeMode.LIGHT->"Claro"})
                        }
                    }
                    Text("Versión 0.3.0")
                    UpdatePanel()
                    if(session?.ready==true && db!=null)GmailPanel(db,session)
                    if(session?.ready==true)CategorySettings(session)
                }
            }
        }
    }
}
@Composable private fun Pending(name:String, icon:ImageVector) {
    Column(Modifier.fillMaxSize().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Icon(icon,null,Modifier.size(54.dp),tint=MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(name,style=MaterialTheme.typography.headlineSmall)
        Text("Disponible en próximas etapas.",style=MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Stats(demo:Boolean) {
    if(!demo) {
        Pending("Sin movimientos",Icons.Outlined.PieChart)
        return
    }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var rolling by rememberSaveable { mutableStateOf(false) }
    var account by rememberSaveable { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    val names=listOf("Todas las cuentas","BAC","Occidente")
    val amounts=categories.mapIndexed { i,c -> c.amount * (if(rolling) 100L+(i+1)*3L else 100L)/100L * (when(account){1->40L+i*7;2->60L-i*7;else->100L})/100L }
    val total=amounts.sum()
    val animated by animateFloatAsState((if(selected<0)total else amounts[selected]).toFloat(), spring(dampingRatio=0.82f,stiffness=Spring.StiffnessLow),label="amount")
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text("Demostración · datos ficticios",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Box {
                TextButton(onClick={expanded=true}){Text(names[account]);Icon(Icons.Outlined.ExpandMore,null)}
                DropdownMenu(expanded,{expanded=false}){names.forEachIndexed{i,n->DropdownMenuItem(text={Text(n)},onClick={account=i;expanded=false})}}
            }
            TextButton(onClick={rolling=!rolling}){Text(if(rolling)"Últimos 31 días" else "Este mes");Icon(Icons.Outlined.ExpandMore,null)}
        }
        val scales=categories.indices.map{i->animateFloatAsState(if(selected==i)1.17f else 1f,spring(dampingRatio=0.53f,stiffness=Spring.StiffnessMedium),label="segment"+i).value}
        val alphas=categories.indices.map{i->animateFloatAsState(if(selected<0||selected==i)1f else .32f,label="alpha"+i).value}
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max=320.dp).aspectRatio(1f),contentAlignment=Alignment.Center) {
            val dim=minOf(maxWidth,maxHeight)
            val radius=dim*.36f
            val stroke=dim*.15f
            Canvas(Modifier.fillMaxSize().pointerInput(amounts,selected){
                detectTapGestures{p->
                    val x=p.x-size.width/2f;val y=p.y-size.height/2f
                    val r=min(size.width,size.height)*.36f;val w=min(size.width,size.height)*.15f
                    if(hypot(x,y)<r-w/2) selected=-1
                    else ChartMath.hit(x,y,r,w*1.17f,amounts)?.let{selected=if(selected==it)-1 else it}
                }
            }){
                val r=size.minDimension*.36f
                val w=size.minDimension*.15f
                var start=-90f
                categories.forEachIndexed{i,c->
                    val sweep=amounts[i].toFloat()/total*360f
                    drawArc(brush=Brush.linearGradient(listOf(c.color,c.color.copy(alpha=.80f))),
                        startAngle=start+1.5f,sweepAngle=(sweep-3f).coerceAtLeast(0f),useCenter=false,
                        topLeft=Offset(center.x-r,center.y-r),size=Size(r*2,r*2),alpha=alphas[i],style=Stroke(w*scales[i]))
                    start+=sweep
                }
            }
            var angle=-90f
            categories.forEachIndexed{i,c->
                val sweep=amounts[i].toFloat()/total*360f
                val mid=(angle+sweep/2)*PI/180
                Icon(c.icon,c.name,Modifier.offset(x=radius*cos(mid).toFloat(),y=radius*sin(mid).toFloat())
                    .size(27.dp).clickable{selected=if(selected==i)-1 else i},tint=Color(0xFF191B1F).copy(alpha=alphas[i]))
                angle+=sweep
            }
            Column(Modifier.width(dim*.54f).clickable{selected=-1}.semantics{contentDescription="Restaurar gastos totales"},horizontalAlignment=Alignment.CenterHorizontally){
                Text(if(selected<0)"Gastos totales" else categories[selected].name,style=MaterialTheme.typography.bodyMedium)
                Text(money(animated.toLong()),style=MaterialTheme.typography.headlineSmall,maxLines=1)
                Text(if(selected<0)"6 categorías" else String.format(Locale.US,"%.1f%% del total",amounts[selected].toDouble()/total*100),style=MaterialTheme.typography.labelMedium)
            }
        }
        Text("Movimientos",modifier=Modifier.align(Alignment.Start).padding(vertical=10.dp),style=MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
            items(categories.indices.filter{selected<0||selected==it}){i->
                val c=categories[i]
                Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                    Surface(color=c.color.copy(alpha=.18f),shape=RoundedCornerShape(12.dp)){Icon(c.icon,null,Modifier.padding(12.dp),tint=c.color)}
                    Column(Modifier.weight(1f).padding(horizontal=12.dp)){Text(c.merchant);Text(c.name,style=MaterialTheme.typography.labelSmall)}
                    Text("−"+money(amounts[i]))
                }
            }
        }
    }
}

@Composable private fun Loading(s:FinanceSession?){
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        if(s?.busy==true)CircularProgressIndicator() else {Text(s?.error?.ifBlank{"No se pudo cargar la bóveda."}?:"No se pudo cargar la bóveda.");Button(onClick={s?.load()}){Text("Reintentar")}}
    }
}
private data class Slice(val id:String,val name:String,val color:Color,val icon:ImageVector,val amount:Long)
@Composable private fun RealStats(d:LedgerSnapshot){
    var selected by rememberSaveable{mutableStateOf<String?>(null)}
    var period by rememberSaveable{mutableStateOf("Mes")}
    var currency by rememberSaveable{mutableStateOf("HNL")}
    var account by rememberSaveable{mutableStateOf("all")}
    var customFrom by rememberSaveable{mutableStateOf(Ledger.today().withDayOfMonth(1).toString())}
    var customTo by rememberSaveable{mutableStateOf(Ledger.today().toString())}
    val accountOptions=listOf("all" to "Todas")+d.accounts.map{it.id to it.name}
    val range=if(period=="Personalizado")runCatching{LocalDate.parse(customFrom) to LocalDate.parse(customTo)}.getOrNull()?.takeIf{it.first<=it.second} else Ledger.range(period)
    val filterCurrency=d.accounts.find{it.id==account}?.currency?:currency
    val filtered=d.movements.filter{m->range!=null&&Ledger.posted(m)&&m.currency==filterCurrency&&(account=="all"||account==m.accountId)&&Ledger.date(m.epochMillis) in range.first..range.second}
    val expenses=filtered.filter(Ledger::spending)
    val sums=mutableMapOf<String,Long>()
    expenses.forEach{m->
        val parts=d.parts(m).ifEmpty{mapOf("uncategorized" to -m.amountMinor)}
        parts.forEach{(id,n)->sums[id]=(sums[id]?:0)+n}
    }
    val slices=sums.map{(id,n)->val c=d.categories.find{it.id==id};Slice(id,c?.name?:"Sin categoría",Color(c?.color?:0xFFA3A9B9.toInt()),iconFor(c?.icon?:"other"),n)}.filter{it.amount>0}.sortedByDescending{it.amount}
    val total=slices.sumOf{it.amount}
    val sel=slices.indexOfFirst{it.id==selected}
    val income=filtered.filter(Ledger::income).sumOf{it.amountMinor}
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Choice("Cuenta",account,accountOptions,{account=it;selected=null},Modifier.weight(1f))
            Choice("Periodo",period,listOf("Mes","31 días","Semana","Quincena","Personalizado").map{it to it},{period=it;selected=null},Modifier.weight(1f))
        }
        if(account=="all")Row{listOf("HNL","USD").forEach{c->FilterChip(selected=currency==c,onClick={currency=c;selected=null},label={Text(c)},modifier=Modifier.padding(horizontal=4.dp))}}
        if(period=="Personalizado")Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedTextField(customFrom,{customFrom=it},label={Text("Desde AAAA-MM-DD")},singleLine=true,modifier=Modifier.weight(1f))
            OutlinedTextField(customTo,{customTo=it},label={Text("Hasta")},singleLine=true,modifier=Modifier.weight(1f))
        }
        if(range==null)Text("Revisa las fechas.",color=MaterialTheme.colorScheme.error)
        if(total>0) ExpenseRing(slices,sel,filterCurrency){i->selected=if(i<0)null else slices[i].id}
        else Box(Modifier.fillMaxWidth().height(220.dp),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Outlined.PieChart,null,Modifier.size(64.dp),tint=MaterialTheme.colorScheme.primary);Text(Ledger.format(0,filterCurrency),style=MaterialTheme.typography.headlineMedium);Text("Sin gastos registrados")}}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Ingresos: "+Ledger.format(income,filterCurrency),style=MaterialTheme.typography.bodySmall);Text("Gastos: "+Ledger.format(total,filterCurrency),style=MaterialTheme.typography.bodySmall)}
        if(range!=null){
            val days=java.time.temporal.ChronoUnit.DAYS.between(range.first,range.second)+1
            val earlier=d.movements.filter{m->Ledger.spending(m)&&m.currency==filterCurrency&&(account=="all"||account==m.accountId)&&Ledger.date(m.epochMillis) in range.first.minusDays(days)..range.first.minusDays(1)}.sumOf{-it.amountMinor}
            Text("Periodo anterior equivalente: "+Ledger.format(earlier,filterCurrency),style=MaterialTheme.typography.labelSmall)
        }
        Text("Movimientos",modifier=Modifier.align(Alignment.Start).padding(vertical=8.dp),style=MaterialTheme.typography.titleMedium)
        val entries=expenses.filter{m->sel<0||d.parts(m).ifEmpty{mapOf("uncategorized" to -m.amountMinor)}.containsKey(slices[sel].id)}
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
            items(entries,key={it.id}){m->
                val parts=d.parts(m).ifEmpty{mapOf("uncategorized" to -m.amountMinor)}
                val shown=if(sel<0)-m.amountMinor else parts[slices[sel].id]?:0
                val cat=if(sel>=0)slices[sel] else slices.firstOrNull{parts.containsKey(it.id)}
                Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                    Surface(color=(cat?.color?:MaterialTheme.colorScheme.primary).copy(alpha=.18f),shape=RoundedCornerShape(12.dp)){Icon(cat?.icon?:Icons.Outlined.MoreHoriz,null,Modifier.padding(12.dp),tint=cat?.color?:MaterialTheme.colorScheme.primary)}
                    Column(Modifier.weight(1f).padding(horizontal=12.dp)){Text(m.description);Text(Ledger.date(m.epochMillis).toString(),style=MaterialTheme.typography.labelSmall)}
                    Text("−"+Ledger.format(shown,filterCurrency))
                }
            }
        }
    }
}
@Composable private fun ExpenseRing(slices:List<Slice>,selected:Int,currency:String,onSelected:(Int)->Unit){
    val amounts=slices.map{it.amount};val total=amounts.sum()
    val target=if(selected<0)total else amounts[selected]
    var previous by remember{mutableLongStateOf(target)}
    val progress=remember{Animatable(1f)}
    LaunchedEffect(target){val start=previous;progress.snapTo(0f);progress.animateTo(1f,spring(dampingRatio=.82f,stiffness=Spring.StiffnessLow));previous=target}
    val displayed=if(progress.value>=1f)target else (previous+(target-previous)*progress.value.toDouble()).toLong()
    val scales=slices.indices.map{i->animateFloatAsState(if(selected==i)1.17f else 1f,spring(dampingRatio=.53f,stiffness=Spring.StiffnessMedium),label="segment"+i).value}
    val alphas=slices.indices.map{i->animateFloatAsState(if(selected<0||selected==i)1f else .32f,label="alpha"+i).value}
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max=290.dp).aspectRatio(1f),contentAlignment=Alignment.Center){
        val dim=minOf(maxWidth,maxHeight);val radius=dim*.36f
        Canvas(Modifier.fillMaxSize().pointerInput(amounts,selected){
            detectTapGestures{p->
                val x=p.x-size.width/2f;val y=p.y-size.height/2f;val r=min(size.width,size.height)*.36f;val w=min(size.width,size.height)*.15f
                if(hypot(x,y)<r-w/2)onSelected(-1)
                else ChartMath.hit(x,y,r,w*1.17f,amounts)?.let{onSelected(if(selected==it)-1 else it)}
            }
        }){
            val r=size.minDimension*.36f;val w=size.minDimension*.15f;var start=-90f
            slices.forEachIndexed{i,c->
                val sweep=(c.amount.toDouble()/total*360).toFloat();val gap=minOf(3f,sweep*.25f)
                drawArc(brush=Brush.linearGradient(listOf(c.color,c.color.copy(alpha=.8f))),startAngle=start+gap/2,sweepAngle=sweep-gap,useCenter=false,topLeft=Offset(center.x-r,center.y-r),size=Size(r*2,r*2),alpha=alphas[i],style=Stroke(w*scales[i]))
                start+=sweep
            }
        }
        var angle=-90f
        slices.forEachIndexed{i,c->
            val sweep=(c.amount.toDouble()/total*360).toFloat();val mid=(angle+sweep/2)*PI/180
            if(sweep>=12f)Icon(c.icon,c.name,Modifier.offset(x=radius*cos(mid).toFloat(),y=radius*sin(mid).toFloat()).size(24.dp).clickable{onSelected(if(selected==i)-1 else i)},tint=Color(0xFF191B1F).copy(alpha=alphas[i]))
            angle+=sweep
        }
        Column(Modifier.width(dim*.54f).clickable{onSelected(-1)},horizontalAlignment=Alignment.CenterHorizontally){
            Text(if(selected<0)"Gastos totales" else slices[selected].name,style=MaterialTheme.typography.bodyMedium,maxLines=2)
            Text(Ledger.format(displayed,currency),style=MaterialTheme.typography.titleLarge,maxLines=1)
            Text(if(selected<0)slices.size.toString()+" categorías" else String.format(Locale.US,"%.1f%% del total",target.toDouble()/total*100),style=MaterialTheme.typography.labelMedium)
        }
    }
}
