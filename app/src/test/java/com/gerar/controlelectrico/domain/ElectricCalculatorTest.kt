package com.gerar.controlelectrico.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import com.gerar.controlelectrico.electricDetail

class ElectricCalculatorTest {
    private val period = "2026-01"
    private val user = ElectricUser("U01", "Ana", "M01", true)
    private fun receipt(fixed: Double = 0.0, rural: Double = 0.0) = MonthlyReceipt(
        period, "2026-01-31", "123", 10.0, 10.0, 1.0, 1.0, fixed, 0.0, 0.0, rural)

    @Test fun floatingPointSumDoesNotAddAnExtraTenth() {
        val result = ElectricCalculator.calculatePeriod(period, listOf(user), receipt(0.1, 0.2),
            emptyList(), settings = AppSettings(igvRate = 0.0)).results.single()
        assertEquals(0.3, result.finalTotal, 0.000001)
    }

    @Test fun zeroIgvAndCentRoundingAreRespected() {
        val reading = MeterReading("r", period, "U01", false, "2026-01-31", 0.0, 10.0)
        val result = ElectricCalculator.calculatePeriod(period, listOf(user), receipt(), listOf(reading),
            settings = AppSettings(igvRate = 0.0, roundUpToTenth = false)).results.single()
        assertEquals(10.0, result.finalTotal, 0.000001)
    }

    @Test fun roundsOnlyTheCombinedChargeAndCarriesPartialPaymentsWithoutRoundingAgain() {
        val service = ServiceExpense("s", period, "Internet", 0.06, true, true, 1)
        fun summary(fixed: Double, round: Boolean = true, legacy: Boolean = false) =
            ElectricCalculator.calculatePeriod(period, listOf(user), receipt(fixed), emptyList(), listOf(service),
                AppSettings(igvRate = 0.0, roundUpToTenth = round), legacy)
        val exact = summary(10.04)
        assertEquals(10.04, exact.results.single().finalTotal, 0.000001)
        assertEquals(10.10, exact.totalAssignedWithServices, 0.000001)
        assertEquals(10.20, summary(10.05).totalAssignedWithServices, 0.000001)
        assertEquals(10.10, summary(10.041).totalAssignedWithServices, 0.000001)
        assertEquals(10.11, summary(10.05, round = false).totalAssignedWithServices, 0.000001)
        assertEquals(10.16, summary(10.04, legacy = true).totalAssignedWithServices, 0.000001)
        val next = "2026-02"
        val ledger = PaymentLedger.calculate(mapOf(period to exact, next to exact.copy(period = next)),
            listOf(UserPayment(id = "p", paymentDate = "2026-01-31", period = period, userId = user.userId, status = PaymentStatus.PARTIAL, amountPaid = 2.03)))
        assertEquals(8.07, ledger.getValue(next to user.userId).previousBalance, 0.000001)
        assertEquals(18.17, ledger.getValue(next to user.userId).totalDue, 0.000001)
    }

    @Test fun normalAndResidualReportsShowOnlyTheirOwnShares() {
        val bill = receipt(fixed = 4.0, rural = 0.0).copy(monthlyBill = 22.0, maintenance = 2.0, publicLighting = 6.0)
        val users = listOf(user, user.copy(userId = "R", isResidual = true))
        val summary = ElectricCalculator.calculatePeriod(period, users, bill, emptyList(), settings = AppSettings(igvRate = 0.0))
        summary.results.forEach { row ->
            val detail = row.electricDetail().toMap()
            assertEquals(2.0, detail.getValue("Cargo fijo"), 0.000001)
            assertEquals(1.0, detail.getValue("Mantenimiento y reposición"), 0.000001)
            assertEquals(3.0, detail.getValue("Alumbrado público"), 0.000001)
            assertEquals(false, detail.keys.any { "rural" in it })
            assertEquals(row.finalTotal, detail.values.sum(), 0.000001)
        }
    }

    @Test fun serviceShareIsChargedOnlyToSelectedUsers() {
        val service = ServiceExpense("s", period, "Internet", 60.0, true, true, 2, listOf("U01"))
        val results = ElectricCalculator.calculatePeriod(period, listOf(user, user.copy(userId = "U02")),
            receipt(), emptyList(), listOf(service)).results
        assertEquals(60.0, results.first { it.userId == "U01" }.serviceShare, 0.001)
        assertEquals(0.0, results.first { it.userId == "U02" }.serviceShare, 0.001)
    }
}
