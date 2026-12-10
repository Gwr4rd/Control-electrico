package com.gerar.controlelectrico.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Signed differences use the bill as reference: positive means still unallocated. */
data class Reconciliation(
    val bill: Double, val services: Double, val electricityAllocated: Double,
    val servicesAllocated: Double, val rounding: Double
) {
    val expected get() = cents(bill + services)
    val distributed get() = cents(electricityAllocated + servicesAllocated + rounding)
    val difference get() = cents(expected - distributed)
    val electricGap get() = cents(bill - electricityAllocated)
    val serviceGap get() = cents(services - servicesAllocated)
    companion object {
        private fun cents(n: Double) = BigDecimal.valueOf(n).setScale(2, RoundingMode.HALF_UP).toDouble()
        fun from(receipt: MonthlyReceipt, summary: PeriodSummary): Reconciliation {
            val electricity = summary.results.sumOf { it.finalTotal }
            val services = summary.results.sumOf { it.serviceShare }
            val charged = summary.results.sumOf { cents(it.finalTotalWithServices) }
            return Reconciliation(cents(receipt.monthlyBill), cents(summary.serviceExpensesTotal),
                cents(electricity), cents(services), cents(charged - cents(electricity) - cents(services)))
        }
    }
}
