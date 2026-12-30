package hn.piterespada.zeropisto.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import hn.piterespada.zeropisto.gmail.*
import hn.piterespada.zeropisto.model.Ledger
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ImportTest{
    @Test fun uniqueNoticeAndConfirmation()=runBlocking{
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val name="import-test-"+UUID.randomUUID()+".db"
        System.loadLibrary("sqlcipher")
        val db=Room.databaseBuilder(ctx,FinanceDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(ByteArray(32){(it+1).toByte()})).build()
        try{
            val s=FinanceStore(db)
            s.load()
            s.account(null,"Example","HNL",10000,0,0,"bank",false,false)
            val a=s.load().accounts.single()
            val n=BankParser.parse("test@example.com","1","notificaciones@bancocci.hn","TRANSACCION AUTORIZADA","Monto L. 12.34\nComercio: Ejemplo",System.currentTimeMillis())!!
            val dao=db.finance()
            assertTrue(dao.insertNotice(n)>0);assertEquals(-1L,dao.insertNotice(n))
            assertEquals(10000L,Ledger.balance(a,s.load().movements))
            val cat=ImportCoordinator.suggestedCategory(n,s.load())
            ImportCoordinator.confirm(db,n,a.id,n.merchant,-1234L,cat,false,n.epochMillis)
            assertEquals(8766L,Ledger.balance(a,s.load().movements))
            assertTrue(runCatching{ImportCoordinator.confirm(db,n,a.id,n.merchant,-1234L,cat,false,n.epochMillis)}.isFailure)
            assertEquals(1,s.load().movements.size)
        }finally{db.close();ctx.deleteDatabase(name)}
    }
}
