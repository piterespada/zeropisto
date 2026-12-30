package hn.piterespada.zeropisto.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import hn.piterespada.zeropisto.model.Ledger
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinanceStoreTest {
    @Test fun encryptedLedgerRoundTrip()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="test-"+UUID.randomUUID()+".db"
        val key=ByteArray(32){(it+1).toByte()}
        System.loadLibrary("sqlcipher")
        fun open()=Room.databaseBuilder(context,FinanceDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(key.copyOf())).addMigrations(FinanceDatabase.MIGRATION_1_2).build()
        var db=open()
        try{
            val s=FinanceStore(db)
            val start=System.currentTimeMillis()-10000
            s.load()
            s.account(null,"BAC","HNL",10000,start,0,"bank",false,false)
            s.account(null,"Efectivo","HNL",0,start,0,"cash",false,false)
            val a=s.load().accounts.first{it.name=="BAC"}
            val b=s.load().accounts.first{it.name=="Efectivo"}
            val cats=s.load().categories.take(2)
            s.normal(null,a.id,"Compra",-1000,System.currentTimeMillis(),mapOf(cats[0].id to 400L,cats[1].id to 600L),false,null,null)
            s.transfer(null,a.id,b.id,2000,2000,"Retiro",System.currentTimeMillis())
            var d=s.load()
            assertEquals(7000L,Ledger.balance(a,d.movements))
            assertEquals(2000L,Ledger.balance(b,d.movements))
            assertEquals(1000L,d.movements.filter(Ledger::spending).sumOf{-it.amountMinor})
            val t=d.movements.first{it.kind=="transfer"}
            s.trash(t,false)
            d=s.load()
            assertEquals(9000L,Ledger.balance(a,d.movements))
            assertEquals(0L,Ledger.balance(b,d.movements))
            s.trash(t,true)
            s.reconcile(a.id,7200,"Ajuste")
            val m=s.load().movements.first{it.description=="Compra"}
            s.receipt(m.id,"test.pdf","application/pdf",byteArrayOf(1,2,3))
            db.close()
            db=open()
            val restored=FinanceStore(db)
            d=restored.load()
            assertEquals(7200L,Ledger.balance(a,d.movements))
            assertEquals(2000L,Ledger.balance(b,d.movements))
            assertEquals(2,d.parts(m).size)
            assertArrayEquals(byteArrayOf(1,2,3),restored.receiptBytes(d.receipts.single().id))
        }finally{db.close();context.deleteDatabase(name)}
    }
}
