package hn.piterespada.zeropisto.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String,
    val name: String,
    val currency: String,
    val openingMinor: Long,
    val archived: Boolean = false,
    val excluded: Boolean = false,
    @ColumnInfo(defaultValue="0") val openingEpoch: Long = 0,
    @ColumnInfo(defaultValue="0") val color: Int = 0,
    @ColumnInfo(defaultValue="'wallet'") val icon: String = "wallet"
)

@Entity(tableName = "movements",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("accountId"), Index(value = ["sourceKey"], unique = true), Index("transferId")])
data class Movement(
    @PrimaryKey val id: String,
    val accountId: String,
    val description: String,
    val amountMinor: Long,
    val currency: String,
    val epochMillis: Long,
    val categoryId: String?,
    val sourceKey: String? = null,
    val state: String = "pending",
    @ColumnInfo(defaultValue="'normal'") val kind: String = "normal",
    val transferId: String? = null,
    val deletedAt: Long? = null,
    val originalCurrency: String? = null,
    val originalMinor: Long? = null
)

@Entity(tableName="categories")
data class LedgerCategory(@PrimaryKey val id:String, val name:String, val color:Int, val icon:String)
@Entity(tableName="allocations", primaryKeys=["movementId","categoryId"],
    foreignKeys=[ForeignKey(entity=Movement::class,parentColumns=["id"],childColumns=["movementId"],onDelete=ForeignKey.CASCADE)],
    indices=[Index("movementId")])
data class Allocation(val movementId:String,val categoryId:String,val amountMinor:Long)
@Entity(tableName="rules")
data class CategoryRule(@PrimaryKey val key:String,val categoryId:String)
@Entity(tableName="attachments",foreignKeys=[ForeignKey(entity=Movement::class,parentColumns=["id"],childColumns=["movementId"],onDelete=ForeignKey.CASCADE)],indices=[Index("movementId")])
data class Receipt(@PrimaryKey val id:String,val movementId:String,val name:String,val mime:String,val bytes:ByteArray)
data class ReceiptInfo(val id:String,val movementId:String,val name:String,val mime:String)

@Dao interface FinanceDao {
    @Query("SELECT * FROM accounts ORDER BY name") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM movements ORDER BY epochMillis DESC") fun movements(): Flow<List<Movement>>
    @Query("SELECT * FROM accounts ORDER BY name") suspend fun allAccounts(): List<Account>
    @Query("SELECT * FROM movements ORDER BY epochMillis DESC") suspend fun allMovements(): List<Movement>
    @Query("SELECT * FROM categories ORDER BY name") suspend fun categories():List<LedgerCategory>
    @Query("SELECT * FROM allocations") suspend fun allocations():List<Allocation>
    @Query("SELECT * FROM rules ORDER BY key") suspend fun rules():List<CategoryRule>
    @Query("SELECT id,movementId,name,mime FROM attachments") suspend fun receipts():List<ReceiptInfo>
    @Query("SELECT * FROM attachments WHERE id=:id") suspend fun receipt(id:String):Receipt?
    @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun insertAccount(account:Account)
    @Update suspend fun updateAccount(account:Account)
    @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun insertMovement(movement:Movement)
    @Update suspend fun updateMovement(movement:Movement)
    @Upsert suspend fun upsertCategory(category:LedgerCategory)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun seedCategories(categories:List<LedgerCategory>)
    @Insert suspend fun insertAllocations(allocations:List<Allocation>)
    @Query("DELETE FROM allocations WHERE movementId=:id") suspend fun clearAllocations(id:String)
    @Upsert suspend fun upsertRule(rule:CategoryRule)
    @Query("DELETE FROM rules WHERE `key`=:key") suspend fun deleteRule(key:String)
    @Insert suspend fun insertReceipt(receipt:Receipt)
    @Query("DELETE FROM attachments WHERE id=:id") suspend fun deleteReceipt(id:String)
}

@Database(entities=[Account::class,Movement::class,LedgerCategory::class,Allocation::class,CategoryRule::class,Receipt::class],version=2,exportSchema=true)
abstract class FinanceDatabase:RoomDatabase(){
    abstract fun finance():FinanceDao
    companion object{
        const val NAME="zeropisto.db"
        val MIGRATION_1_2=object:Migration(1,2){
            override fun migrate(db:SupportSQLiteDatabase){
                db.execSQL("ALTER TABLE accounts ADD COLUMN openingEpoch INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN icon TEXT NOT NULL DEFAULT 'wallet'")
                db.execSQL("ALTER TABLE movements ADD COLUMN kind TEXT NOT NULL DEFAULT 'normal'")
                db.execSQL("ALTER TABLE movements ADD COLUMN transferId TEXT")
                db.execSQL("ALTER TABLE movements ADD COLUMN deletedAt INTEGER")
                db.execSQL("ALTER TABLE movements ADD COLUMN originalCurrency TEXT")
                db.execSQL("ALTER TABLE movements ADD COLUMN originalMinor INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_movements_transferId ON movements(transferId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS categories (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL, icon TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS allocations (movementId TEXT NOT NULL, categoryId TEXT NOT NULL, amountMinor INTEGER NOT NULL, PRIMARY KEY(movementId,categoryId), FOREIGN KEY(movementId) REFERENCES movements(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_allocations_movementId ON allocations(movementId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS rules (`key` TEXT NOT NULL PRIMARY KEY, categoryId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS attachments (id TEXT NOT NULL PRIMARY KEY,movementId TEXT NOT NULL,name TEXT NOT NULL,mime TEXT NOT NULL,bytes BLOB NOT NULL,FOREIGN KEY(movementId) REFERENCES movements(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_movementId ON attachments(movementId)")
            }
        }
        fun open(context:Context,secret:ByteArray):FinanceDatabase{
            require(secret.size==32)
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context.applicationContext,FinanceDatabase::class.java,NAME)
                .openHelperFactory(SupportOpenHelperFactory(secret.copyOf()))
                .addMigrations(MIGRATION_1_2).build()
        }
    }
}
