package com.gerar.controlelectrico.data

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gerar.controlelectrico.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class UpgradeTest {
    @Test fun cleanInstallStartsWithoutSampleAccounts() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(target, ControlElectricoDatabase::class.java).build()
        try {
            val repository = ElectricRepository(target, db)
            assertTrue(repository.users.isEmpty())
            assertTrue(repository.receipts.isEmpty())
            assertTrue(repository.readings.isEmpty())
            assertTrue(repository.payments.isEmpty())
        } finally { db.close() }
    }

    @Test fun fromVersionOne() = exercise(1)
    @Test fun fromVersionTwo() = exercise(2)

    private fun exercise(version: Int) = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val target = runner.targetContext
        val name = "migration-" + UUID.randomUUID()
        val context = object : ContextWrapper(target) {
            override fun getSharedPreferences(n: String, mode: Int) = target.getSharedPreferences(name + n, mode)
        }
        val path = target.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        runner.context.assets.open("room-v$version.db").use { input -> path.outputStream().use { input.copyTo(it) } }
        // Before v3 these settings were stored in preferences, outside Room.
        val prefs = context.getSharedPreferences("electric_control_data", Context.MODE_PRIVATE)
        prefs.edit().putString("supply_alias", "Medidor de prueba").putBoolean("amoled", true).commit()
        fun open() = Room.databaseBuilder(target, ControlElectricoDatabase::class.java, name)
            .addMigrations(ControlElectricoDatabase.MIGRATION_1_2, ControlElectricoDatabase.MIGRATION_2_3).build()
        var db = open()
        try {
            val repo = ElectricRepository(context, db)
            assertEquals("Prueba", repo.users.single().name)
            assertEquals(22.0, repo.readings.single().currentReading!!, 0.0)
            assertEquals("Internet", repo.serviceExpenses.single().name)
            assertEquals(if (version == 2) 1 else 0, repo.payments.size)
            if (version == 2) assertEquals(5.0, repo.payments.single().amountPaid, 0.0)
            assertEquals("Medidor de prueba", repo.settings.value.supplyAlias)
            val receipt = repo.receipts.single()
            val period = receipt.period
            val summary = ElectricCalculator.calculatePeriod(period, repo.users, receipt, repo.readings, repo.serviceExpenses, repo.settings.value)
            val check = Reconciliation.from(receipt, summary)
            assertEquals(28.0, check.expected, 0.001)
            assertEquals(check.expected - check.distributed, check.difference, 0.001)
            repo.write { setPeriodClosed(period, true, "Diferencia revisada", check) }
            fun assertLocked(e: Throwable?) = assertTrue("No bloqueó el cambio: $e", e is IllegalArgumentException && e.message!!.contains("cerrado"))
            assertLocked(runCatching { repo.write { deleteReceipt(receipt) } }.exceptionOrNull())
            val remote = repo.exportSyncPayload()
            remote.getJSONArray("receipts").getJSONObject(0).put("monthlyBill", 500)
            assertLocked(runCatching { repo.write("Supabase") { replaceFromSyncPayload(remote) } }.exceptionOrNull())
            assertEquals(receipt, repo.receipts.single())
            assertLocked(runCatching { repo.write { saveSettings(settings.value.copy(igvRate = 1.0)) } }.exceptionOrNull())
            assertTrue(runCatching { repo.write { setPeriodClosed(period, false, " ", check) } }.isFailure)
            db.close()
            db = open()
            val reopened = ElectricRepository(context, db)
            assertEquals(true, reopened.closedPeriods[period])
            assertEquals(receipt, reopened.receipts.single())
            assertEquals("Medidor de prueba", reopened.settings.value.supplyAlias)
            reopened.write { setPeriodClosed(period, false, "Corrección del recibo", check) }
            reopened.write { saveReceipt(receipt.copy(monthlyBill = 19.0)) }
            if (version == 2) reopened.write { deletePayment(period, "T01") }
            val log = reopened.history(period, 20)
            val correction = log.single { it.kind == "Recibo" }
            assertEquals(18.0, org.json.JSONObject(correction.beforeValue!!).getDouble("monthlyBill"), 0.0)
            assertEquals(19.0, org.json.JSONObject(correction.afterValue!!).getDouble("monthlyBill"), 0.0)
            assertTrue(log.any { it.reason == "Corrección del recibo" })
            if (version == 2) assertTrue(log.any { it.kind == "Pago" && it.beforeValue != null && it.afterValue == null })
        } finally {
            db.close()
            target.deleteDatabase(name)
            target.deleteSharedPreferences(name + "electric_control_data")
        }
    }
}
