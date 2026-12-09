package com.gerar.controlelectrico.domain

import org.junit.Assert.assertEquals
import org.junit.Test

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

    @Test fun serviceShareIsChargedOnlyToSelectedUsers() {
        val service = ServiceExpense("s", period, "Internet", 60.0, true, true, 2, listOf("U01"))
        val results = ElectricCalculator.calculatePeriod(period, listOf(user, user.copy(userId = "U02")),
            receipt(), emptyList(), listOf(service)).results
        assertEquals(60.0, results.first { it.userId == "U01" }.serviceShare, 0.001)
        assertEquals(0.0, results.first { it.userId == "U02" }.serviceShare, 0.001)
    }
}
