package hn.piterespada.zeropisto.data
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VaultDatabaseTest {
    @Test fun encryptedRoomOpensAndRejectsWrongKey() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="test-vault.db"
        context.deleteDatabase(name)
        System.loadLibrary("sqlcipher")
        fun build(key:ByteArray)=Room.databaseBuilder(context,FinanceDatabase::class.java,name)
            .openHelperFactory(SupportOpenHelperFactory(key)).build()
        fun probe(key: ByteArray): Boolean {
            val db = build(key)
            return try { db.openHelper.writableDatabase.isOpen } finally { db.close() }
        }
        try {
            assertTrue(probe(ByteArray(32){1}))
            assertTrue(runCatching { probe(ByteArray(32){2}) }.isFailure)
            assertTrue(probe(ByteArray(32){1}))
        } finally { context.deleteDatabase(name) }
    }
}
