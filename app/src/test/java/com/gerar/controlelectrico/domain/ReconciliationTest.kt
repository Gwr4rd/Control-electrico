package com.gerar.controlelectrico.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReconciliationTest {
    private val period = "2025-01"
    private val bill = MonthlyReceipt(period, "2025-01-20", "", 10.0, 10.04, 1.0, 1.0, 0.0, 0.0, 0.0, 0.0)
    private val service = ServiceExpense("s", period, "Agua", 10.0, true, true, 2)
    private val user = ElectricUser(userId = "A", name = "Prueba", internalMeter = "", isResidual = true, isActive = true)
    private fun calculate(expense: ServiceExpense) = Reconciliation.from(bill, ElectricCalculator.calculatePeriod(
        period, listOf(user), bill, emptyList(), listOf(expense), AppSettings()))

    @Test fun explainsUnassignedServiceAndPositiveElectricRounding() {
        val r = calculate(service)
        assertEquals(20.04, r.expected, 0.001)
        assertEquals(15.10, r.distributed, 0.001)
        assertEquals(0.06, r.rounding, 0.001)
        assertEquals(-0.06, r.electricGap, 0.001)
        assertEquals(5.00, r.serviceGap, 0.001)
        assertEquals(4.94, r.difference, 0.001)
    }
    @Test fun roundingSurplusIsNotDebt() {
        val r = calculate(service.copy(participantCount = 1))
        assertEquals(-0.06, r.difference, 0.001)
        assertEquals(0.0, r.serviceGap, 0.001)
    }
}
