package cn.zhangyi

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhangyi.data.*
import cn.zhangyi.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: ZhangYiDatabase
    private lateinit var repository: LedgerRepository
    @Before fun before() { db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZhangYiDatabase::class.java).build(); repository = LedgerRepository(db, PreferenceStore(ApplicationProvider.getApplicationContext())) }
    @After fun after() { db.close() }
    private fun sample() = Ledger.add(LedgerData(), Values("测试订阅", 3000, color = Palette.colors.first()), Cycle(), LocalDate.now(), true, true, LocalDate.now())

    @Test fun roomPersistsAndRepeatedRestoreDoesNotDuplicate() = runBlocking {
        val d = sample()
        repository.update { d }
        val raw = repository.backup()
        val backup = BackupCodec.decode(raw)
        repository.restore(backup); repository.restore(backup)
        assertEquals(d, repository.read())
        assertEquals(d.bills.size, repository.read().bills.map { it.id }.distinct().size)
    }
    @Test fun brokenImportNeverChangesExistingData() = runBlocking {
        val d = sample()
        repository.update { d }
        val backup = BackupCodec.decode(repository.backup())
        val ledger = requireNotNull(backup.data)
        val corrupt = backup.copy(data = ledger.copy(bills = ledger.bills + ledger.bills.first()))
        try { repository.restore(corrupt); fail("must reject") } catch (_: IllegalArgumentException) {}
        assertEquals(d, repository.read())
    }
    @Test fun databaseTransactionRollsBackOnFailure() = runBlocking {
        val d = sample()
        repository.update { d }
        try { db.withTransaction { db.ledger().clearSubscriptions(); throw java.io.IOException("simulated write failure") } } catch (_: java.io.IOException) {}
        assertEquals(d, repository.read())
    }

    @Test fun partialRestorePreservesUnselectedContent() = runBlocking {
        val ledger = sample()
        val previous = repository.settings.first()
        val settings = previous.copy(groupByCategory = true, exchangeRateOverrides = mapOf("CNY" to "7.21"))
        try {
            repository.update { ledger }
            repository.restore(BackupCodec.decode(BackupCodec.encode(null, settings)))
            assertEquals(ledger, repository.read())
            assertEquals(settings, repository.settings.first())
            repository.restore(BackupCodec.decode(BackupCodec.encode(LedgerData(), null)))
            assertEquals(LedgerData(), repository.read())
            assertEquals(settings, repository.settings.first())
        } finally {
            repository.setPreferences(previous)
        }
    }
    @Test fun pendingSettingsSurviveCommitAndReplayIntoDataStore() = runBlocking {
        val target = Preferences("DARK", false, "JPY")
        db.ledger().stagePreferences(PreferenceRestore(payload = BackupCodec.json.encodeToString(target)))
        assertEquals(target, repository.settings.first())
        repository.initialize()
        assertNull(db.ledger().pendingPreferences())
        assertEquals(target, repository.settings.first())
        repository.setPreferences(Preferences())
    }

    @Test fun migrationKeepsRecordedAmountAndLegacyNote() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-1-2-test.db"
        context.deleteDatabase(name)
        try {
            val source = sample()
            val selected = source.bills.first()
            val fixture = Room.databaseBuilder(context, ZhangYiDatabase::class.java, name).build()
            try {
                LedgerRepository(fixture, PreferenceStore(context)).update { source }
                val sql = fixture.openHelper.writableDatabase
                sql.execSQL("CREATE TABLE payments (billId TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, FOREIGN KEY(billId) REFERENCES bills(id) ON DELETE CASCADE)")
                val legacyOverrides = """{"title":null,"amount":null,"note":"","noteSet":false,"color":null}"""
                val frozen = BackupCodec.json.encodeToString(Ledger.values(source, selected).copy(note = "已保存备注"))
                val billPayload = """{"id":"${selected.id}","subscriptionId":"${selected.subscriptionId}","scheduleId":"${selected.scheduleId}","due":"${selected.due}","overrides":$legacyOverrides,"snapshot":$frozen,"retired":false}"""
                sql.execSQL("UPDATE bills SET payload = ? WHERE id = ?", arrayOf(billPayload, selected.id))
                sql.execSQL("INSERT INTO payments (billId, payload) VALUES (?, ?)", arrayOf(
                    selected.id, """{"billId":"${selected.id}","paidOn":"${selected.due}","actualAmount":0}""",
                ))
                sql.version = 1
            } finally {
                fixture.close()
            }
            val upgraded = Room.databaseBuilder(context, ZhangYiDatabase::class.java, name)
                .addMigrations(ZhangYiDatabase.MIGRATION_1_2).build()
            try {
                val data = LedgerRepository(upgraded, PreferenceStore(context)).read()
                val row = Ledger.views(data).single { it.bill.id == selected.id }
                assertEquals(selected.due, row.bill.due)
                assertEquals(0L, row.values.amount)
                assertEquals("已保存备注", row.values.note)
                assertEquals(source.bills.size, data.bills.size)
            } finally {
                upgraded.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
