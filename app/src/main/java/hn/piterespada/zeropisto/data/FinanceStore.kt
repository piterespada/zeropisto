package hn.piterespada.zeropisto.data

import androidx.room.withTransaction
import hn.piterespada.zeropisto.model.Ledger
import java.util.UUID

data class LedgerSnapshot(
    val accounts:List<Account> = emptyList(),val movements:List<Movement> = emptyList(),
    val categories:List<LedgerCategory> = emptyList(),val allocations:List<Allocation> = emptyList(),
    val rules:List<CategoryRule> = emptyList(),val receipts:List<ReceiptInfo> = emptyList()
){
    fun parts(m:Movement):Map<String,Long> = allocations.filter{it.movementId==m.id}.associate{it.categoryId to it.amountMinor}
        .ifEmpty { if(m.categoryId!=null && m.amountMinor<0) mapOf(m.categoryId to -m.amountMinor) else emptyMap() }
}
object Defaults {
    val palette=listOf(0xFF9561E2.toInt(),0xFF2EBB87.toInt(),0xFFFF9D42.toInt(),0xFF438FE9.toInt(),0xFFEC639A.toInt(),0xFFE3C34F.toInt())
    val categories=listOf("Alimentación" to "food","Transporte" to "car","Compras" to "bag","Servicios" to "bolt","Entretenimiento" to "game","Salud" to "health","Cuidado personal" to "person","Otros" to "other").mapIndexed{i,p->LedgerCategory("default-"+p.second,p.first,palette[i%palette.size],p.second)}
}
class FinanceStore(private val db:FinanceDatabase){
    private val dao=db.finance()
    private fun id()=UUID.randomUUID().toString()
    suspend fun load():LedgerSnapshot=db.withTransaction{
        dao.seedCategories(Defaults.categories)
        LedgerSnapshot(dao.allAccounts(),dao.allMovements(),dao.categories(),dao.allocations(),dao.rules(),dao.receipts())
    }
    suspend fun account(existing:Account?,name:String,currency:String,opening:Long,openingEpoch:Long,color:Int,icon:String,excluded:Boolean,archived:Boolean)=db.withTransaction{
        require(name.isNotBlank() && currency in listOf("HNL","USD") && openingEpoch<=System.currentTimeMillis()){"Nombre y moneda requeridos."}
        val old=existing?.let{e->dao.allAccounts().firstOrNull{it.id==e.id}?:error("Cuenta no encontrada")}
        val hasHistory=old!=null&&dao.allMovements().any{it.accountId==old.id}
        require(!hasHistory||old!!.currency==currency&&old.openingMinor==opening&&old.openingEpoch==openingEpoch){"Usa conciliación para cambiar el saldo de una cuenta con historial."}
        val a=Account(old?.id?:id(),name.trim(),currency,opening,archived,excluded,openingEpoch,color,icon)
        if(old==null)dao.insertAccount(a) else dao.updateAccount(a)
    }
    suspend fun category(existing:LedgerCategory?,name:String,color:Int,icon:String)=db.withTransaction{
        require(name.trim().isNotEmpty()){"Nombre requerido."}
        require(dao.categories().none{it.id!=existing?.id&&it.name.equals(name.trim(),true)}){"Ya existe esa categoría."}
        dao.upsertCategory(LedgerCategory(existing?.id?:id(),name.trim(),color,icon))
    }
    suspend fun rule(text:String,categoryId:String)=db.withTransaction{
        val key=Ledger.normalized(text)
        require(key.isNotBlank()&&dao.categories().any{it.id==categoryId}){"Comercio y categoría requeridos."}
        dao.upsertRule(CategoryRule(key,categoryId))
    }
    suspend fun removeRule(key:String)=dao.deleteRule(key)
    suspend fun normal(existing:Movement?,accountId:String,description:String,amount:Long,epoch:Long,parts:Map<String,Long>,rememberRule:Boolean,originalCurrency:String?,originalMinor:Long?)=db.withTransaction{
        val account=dao.allAccounts().firstOrNull{it.id==accountId}?:error("Cuenta no encontrada.")
        require(!account.archived||existing?.accountId==accountId){"Cuenta archivada."}
        require(description.isNotBlank()&&amount!=0L&&amount in -Ledger.MAX_MINOR..Ledger.MAX_MINOR&&epoch<=System.currentTimeMillis()){"Revisa los datos del movimiento."}
        val old=existing?.let{e->dao.allMovements().firstOrNull{it.id==e.id}?:error("Movimiento no encontrado")}
        require(old==null||old.kind=="normal"&&old.deletedAt==null){"Este movimiento no se puede editar aquí."}
        require(amount>0&&parts.isEmpty()||amount<0&&Ledger.validAllocations(-amount,parts)){"El desglose debe sumar exactamente el gasto."}
        require(parts.keys.all{k->dao.categories().any{it.id==k}}){"Categoría desconocida."}
        require((originalCurrency==null&&originalMinor==null)||(originalCurrency in listOf("HNL","USD")&&originalCurrency!=account.currency&&originalMinor!=null&&originalMinor>0)){"Moneda original inválida."}
        val m=Movement(old?.id?:id(),accountId,description.trim(),amount,account.currency,epoch,parts.keys.singleOrNull(),sourceKey=old?.sourceKey,state="posted",originalCurrency=originalCurrency,originalMinor=originalMinor)
        if(old==null)dao.insertMovement(m) else dao.updateMovement(m)
        dao.clearAllocations(m.id)
        if(parts.isNotEmpty())dao.insertAllocations(parts.map{Allocation(m.id,it.key,it.value)})
        if(rememberRule&&parts.size==1)dao.upsertRule(CategoryRule(Ledger.normalized(description),parts.keys.first()))
        Unit
    }
    suspend fun transfer(existing:Movement?,from:String,to:String,amount:Long,received:Long,description:String,epoch:Long)=db.withTransaction{
        require(from!=to&&amount>0&&received>0&&amount<=Ledger.MAX_MINOR&&received<=Ledger.MAX_MINOR&&epoch<=System.currentTimeMillis()){"Revisa el importe o las cuentas."}
        val accounts=dao.allAccounts()
        val a=accounts.firstOrNull{it.id==from&&!it.archived}?:error("Cuenta de origen no disponible.")
        val b=accounts.firstOrNull{it.id==to&&!it.archived}?:error("Cuenta de destino no disponible.")
        require(a.currency!=b.currency||amount==received){"En la misma moneda los importes deben coincidir."}
        val group=existing?.transferId?:id()
        val previous=dao.allMovements().filter{it.transferId==group}
        require(existing==null||previous.size==2&&previous.all{it.deletedAt==null}){"Transferencia no disponible."}
        val out=Movement(previous.find{it.amountMinor<0}?.id?:id(),from,description.ifBlank{"Transferencia"},-amount,a.currency,epoch,null,state="posted",kind="transfer",transferId=group)
        val inc=Movement(previous.find{it.amountMinor>0}?.id?:id(),to,description.ifBlank{"Transferencia"},received,b.currency,epoch,null,state="posted",kind="transfer",transferId=group)
        if(previous.isEmpty()){dao.insertMovement(out);dao.insertMovement(inc)}else{dao.updateMovement(out);dao.updateMovement(inc)}
    }
    suspend fun reconcile(accountId:String,actual:Long,description:String)=db.withTransaction{
        val a=dao.allAccounts().firstOrNull{it.id==accountId&&!it.archived}?:error("Cuenta no disponible.")
        val now=System.currentTimeMillis()
        require(now>=a.openingEpoch){"La fecha de referencia es futura."}
        val current=Ledger.balance(a,dao.allMovements())
        val diff=Math.subtractExact(actual,current)
        if(diff!=0L)dao.insertMovement(Movement(id(),a.id,description.ifBlank{"Conciliación de saldo"},diff,a.currency,now,null,state="posted",kind="adjustment"))
        Unit
    }
    suspend fun trash(m:Movement,restore:Boolean)=db.withTransaction{
        val all=dao.allMovements()
        val actual=all.firstOrNull{it.id==m.id}?:error("Movimiento no encontrado.")
        val group=if(actual.transferId==null)listOf(actual) else all.filter{it.transferId==actual.transferId}
        group.forEach{dao.updateMovement(it.copy(deletedAt=if(restore)null else System.currentTimeMillis()))}
    }
    suspend fun receipt(movementId:String,name:String,mime:String,bytes:ByteArray)=db.withTransaction{
        require(bytes.size in 1..5_000_000 && (mime.startsWith("image/")||mime=="application/pdf")){"Solo imágenes o PDF de hasta 5 MB."}
        require(dao.allMovements().any{it.id==movementId&&it.deletedAt==null}){"Movimiento no disponible."}
        dao.insertReceipt(Receipt(id(),movementId,name.take(150),mime,bytes))
    }
    suspend fun receiptBytes(id:String)=dao.receipt(id)?.bytes?:error("Comprobante no encontrado.")
    suspend fun removeReceipt(id:String)=dao.deleteReceipt(id)
}
