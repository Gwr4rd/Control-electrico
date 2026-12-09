package com.gerar.controlelectrico.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Signed differences use the bill as reference: positive means still unallocated. */
data class Reconciliation(
    val bill: Double, val services: Double, val electricityAllocated: Double,
    val servicesAllocated: Double, val rounding: Double
) {
    val expected get() = cents(bill + services)
    val distributed get() = cents(electricityAllocated + servicesAllocated)
    val difference get() = cents(expected - distributed)
    val electricGap get() = cents(bill - electricityAllocated)
    val serviceGap get() = cents(services - servicesAllocated)
    companion object {
        private fun cents(n: Double) = BigDecimal.valueOf(n).setScale(2, RoundingMode.HALF_UP).toDouble()
        fun from(receipt: MonthlyReceipt, summary: PeriodSummary): Reconciliation {
            val rawNormal = summary.results.filterNot { it.isResidual }.sumOf { it.totalBeforeRounding }
            val raw = rawNormal + summary.results.filter { it.isResidual }.sumOf { (receipt.monthlyBill - rawNormal).coerceAtLeast(0.0) }
            val assigned = summary.results.sumOf { it.finalTotal }
            // The ledger displays the charge per user to cents, before previous debts or payments.
            val currentCharges = summary.results.sumOf { cents(it.finalTotal + it.serviceShare) }
            return Reconciliation(cents(receipt.monthlyBill), cents(summary.serviceExpensesTotal),
                cents(assigned), cents(currentCharges - cents(assigned)), cents(assigned - raw))
        }
    }
}
