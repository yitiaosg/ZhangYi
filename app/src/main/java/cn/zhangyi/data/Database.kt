package cn.zhangyi.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import cn.zhangyi.domain.BackupCodec
import cn.zhangyi.domain.Ledger
import cn.zhangyi.domain.LedgerData
import cn.zhangyi.domain.Rule
import cn.zhangyi.domain.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject

@Entity(tableName = "subscriptions")
data class SubscriptionRow(@PrimaryKey val id: String, val payload: String)
@Entity(tableName = "rules", foreignKeys = [ForeignKey(entity = SubscriptionRow::class, parentColumns = ["id"], childColumns = ["subscriptionId"], onDelete = ForeignKey.CASCADE)], indices = [Index(value = ["subscriptionId", "effectiveFrom"], unique = true)])
data class RuleRow(@PrimaryKey val id: String, val subscriptionId: String, val effectiveFrom: String, val payload: String)
@Entity(tableName = "bills", foreignKeys = [ForeignKey(entity = SubscriptionRow::class, parentColumns = ["id"], childColumns = ["subscriptionId"], onDelete = ForeignKey.CASCADE)], indices = [Index(value = ["subscriptionId", "due"])])
data class BillRow(@PrimaryKey val id: String, val subscriptionId: String, val due: String, val payload: String)
// Durable cross-store restore journal. Until DataStore catches up, these settings are authoritative.
@Entity(tableName = "preference_restore")
data class PreferenceRestore(@PrimaryKey val id: Int = 1, val payload: String)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM subscriptions") suspend fun subscriptions(): List<SubscriptionRow>
    @Query("SELECT * FROM rules") suspend fun rules(): List<RuleRow>
    @Query("SELECT * FROM bills") suspend fun bills(): List<BillRow>
    @Query("SELECT * FROM preference_restore WHERE id = 1") suspend fun pendingPreferences(): PreferenceRestore?
    @Query("SELECT * FROM preference_restore WHERE id = 1") fun observePendingPreferences(): Flow<PreferenceRestore?>
    @Query("SELECT COUNT(*) FROM subscriptions") fun observeChanges(): Flow<Int>
    @Insert suspend fun insertSubscriptions(items: List<SubscriptionRow>)
    @Insert suspend fun insertRules(items: List<RuleRow>)
    @Insert suspend fun insertBills(items: List<BillRow>)
    @Upsert suspend fun stagePreferences(item: PreferenceRestore)
    @Query("DELETE FROM preference_restore") suspend fun clearPreferences()
    @Query("DELETE FROM bills") suspend fun clearBills()
    @Query("DELETE FROM rules") suspend fun clearRules()
    @Query("DELETE FROM subscriptions") suspend fun clearSubscriptions()
}

@Database(entities = [SubscriptionRow::class, RuleRow::class, BillRow::class, PreferenceRestore::class], version = 2, exportSchema = true)
abstract class ZhangYiDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val json = BackupCodec.json
                fun <T> read(table: String, decode: (String) -> T): List<T> = db.query("SELECT payload FROM $table").use { cursor ->
                    buildList { while (cursor.moveToNext()) add(decode(cursor.getString(0))) }
                }
                val subscriptions = read("subscriptions") { json.decodeFromString<Subscription>(it) }
                val rules = read("rules") { json.decodeFromString<Rule>(it) }
                val rows = read("bills") { BackupCodec.legacyBill(json.parseToJsonElement(it).jsonObject) }
                val snapshots = rows.mapNotNull { (bill, snapshot) -> snapshot?.let { bill.id to it } }.toMap()
                val amounts = read("payments") { json.decodeFromString<BackupCodec.LegacyPayment>(it) }.associate { it.billId to it.actualAmount }
                val migrated = Ledger.normalizeLegacy(LedgerData(subscriptions, rules, rows.map { it.first }), snapshots, amounts)
                db.execSQL("DROP TABLE `payments`")
                db.compileStatement("UPDATE rules SET payload = ? WHERE id = ?").use { update ->
                    for (rule in migrated.rules) {
                        update.bindString(1, json.encodeToString(rule))
                        update.bindString(2, rule.id)
                        update.executeUpdateDelete()
                    }
                }
                db.compileStatement("INSERT OR REPLACE INTO bills (id, subscriptionId, due, payload) VALUES (?, ?, ?, ?)").use { upsert ->
                    for (bill in migrated.bills) {
                        upsert.bindString(1, bill.id)
                        upsert.bindString(2, bill.subscriptionId)
                        upsert.bindString(3, bill.due)
                        upsert.bindString(4, json.encodeToString(bill))
                        upsert.executeInsert()
                    }
                }
            }
        }
    }
}
