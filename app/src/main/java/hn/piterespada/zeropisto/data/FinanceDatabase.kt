package hn.piterespada.zeropisto.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String,
    val name: String,
    val currency: String,
    val openingMinor: Long,
    val archived: Boolean = false,
    val excluded: Boolean = false
)

@Entity(tableName = "movements",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("accountId"), Index(value = ["sourceKey"], unique = true)])
data class Movement(
    @PrimaryKey val id: String,
    val accountId: String,
    val description: String,
    val amountMinor: Long,
    val currency: String,
    val epochMillis: Long,
    val categoryId: String?,
    val sourceKey: String? = null,
    val state: String = "pending"
)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM accounts ORDER BY name")
    fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM movements ORDER BY epochMillis DESC")
    fun movements(): Flow<List<Movement>>
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: Account)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMovement(movement: Movement)
}

@Database(entities = [Account::class, Movement::class], version = 1, exportSchema = true)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun finance(): FinanceDao
    companion object {
        const val NAME = "zeropisto.db"
        fun open(context: Context, secret: ByteArray): FinanceDatabase {
            require(secret.size == 32)
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context.applicationContext, FinanceDatabase::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(secret.copyOf()))
                .build()
        }
    }
}
