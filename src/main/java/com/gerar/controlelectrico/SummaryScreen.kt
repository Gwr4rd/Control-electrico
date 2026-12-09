package com.gerar.controlelectrico

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerar.controlelectrico.data.ElectricRepository
import com.gerar.controlelectrico.domain.DebtItem
import com.gerar.controlelectrico.domain.ElectricCalculator
import com.gerar.controlelectrico.domain.PaymentBalance
import com.gerar.controlelectrico.domain.PaymentLedger
import com.gerar.controlelectrico.domain.PaymentResult
import com.gerar.controlelectrico.domain.PaymentStatus
import com.gerar.controlelectrico.domain.PeriodSummary
import com.gerar.controlelectrico.domain.ServiceExpense
import com.gerar.controlelectrico.domain.UserPayment
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SummaryScreen(
    repository: ElectricRepository,
    modifier: Modifier = Modifier,
    onOpenReceipt: () -> Unit = {},
    onOpenReadings: () -> Unit = {},
    onOpenUsers: () -> Unit = {},
    onOpenSync: () -> Unit = {},
    syncConfigured: Boolean = false
) {
    val task = rememberTask()
    val context = LocalContext.current
    val uiPrefs = remember { context.getSharedPreferences("control_electrico_ui", Context.MODE_PRIVATE) }
    var showQuickStart by rememberSaveable {
        mutableStateOf(!uiPrefs.getBoolean(KEY_QUICK_START_DISMISSED, false))
    }
    var period by rememberSaveable { mutableStateOf(repository.receipts.firstOrNull()?.period ?: currentPeriod()) }
    var selectedUserId by rememberSaveable { mutableStateOf(ALL_USERS_OPTION) }
    var pendingPaymentUserId by rememberSaveable { mutableStateOf<String?>(null) }
    val exportScope = rememberCoroutineScope()
    var preparingPdf by remember { mutableStateOf(false) }
    var pendingPdf by remember { mutableStateOf<ByteArray?>(null) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bytes = pendingPdf
        pendingPdf = null
        if (uri != null) exportScope.launch { writeExport(context, uri, bytes) }
    }
    val users = repository.users.toList()
    val receipts = repository.receipts.toList()
    val readings = repository.readings.toList()
    val services = repository.serviceExpenses.toList()
    val payments = repository.payments.toList()
    val settings = repository.settings.value
    val periodOptions = remember(receipts, readings) {
        val periodsWithReadings = readings
            .map { it.period }
            .filter { it.isNotBlank() }
            .toSet()

        receipts
            .map { it.period }
            .filter { it.isNotBlank() && it in periodsWithReadings }
            .distinct()
            .sortedDescending()
    }
    val selectedPeriod = when {
        periodOptions.isEmpty() -> ""
        period in periodOptions -> period
        else -> periodOptions.first()
    }
    val receipt = receipts.firstOrNull { it.period == selectedPeriod }
    val summariesByPeriod = remember(periodOptions, users, receipts, readings, services, settings) {
        periodOptions.associateWith { summaryPeriod ->
            ElectricCalculator.calculatePeriod(
                period = summaryPeriod,
                users = users,
                receipt = receipts.firstOrNull { it.period == summaryPeriod },
                readings = readings,
                services = services,
                settings = settings
            )
        }
    }
    val summary = summariesByPeriod[selectedPeriod] ?: ElectricCalculator.calculatePeriod(
        period = selectedPeriod,
        users = users,
        receipt = receipt,
        readings = readings,
        services = services,
        settings = settings
    )
    val paymentBalances = remember(summariesByPeriod, payments) {
        PaymentLedger.calculate(summariesByPeriod, payments)
    }
    val userOptions = remember(summary.results) {
        listOf(UserOption(ALL_USERS_OPTION, "Todos los usuarios")) +
            summary.results.map { result ->
                UserOption(
                    id = result.userId,
                    label = "${result.userId} - ${result.userName.ifBlank { "Sin nombre" }}"
                )
            }
    }
    val selectedUser = if (userOptions.any { it.id == selectedUserId }) {
        selectedUserId
    } else {
        ALL_USERS_OPTION
    }
    val visibleResults = if (selectedUser == ALL_USERS_OPTION) {
        summary.results
    } else {
        summary.results.filter { it.userId == selectedUser }
    }
    val isUserSummary = selectedUser != ALL_USERS_OPTION
    val selectedResult = visibleResults.firstOrNull()
    val selectedPaymentBalance = if (isUserSummary) selectedResult?.let {
        paymentBalances[selectedPeriod to it.userId]
    } else null
    val generalPaymentTotal = remember(selectedPeriod, summary, paymentBalances) {
        PaymentLedger.outstandingTotalForPeriod(
            period = selectedPeriod,
            summary = summary,
            balances = paymentBalances
        )
    }
    val selectedUserLabel = userOptions.firstOrNull { it.id == selectedUser }?.label ?: "Todos los usuarios"
    val activeServices = remember(selectedPeriod, services) {
        services.filter { it.period == selectedPeriod && it.isActive && it.amount > 0.0 }
    }
    val previousPeriod = periodOptions
        .sortedDescending()
        .dropWhile { it != selectedPeriod }
        .drop(1)
        .firstOrNull()
    val previousSummary = previousPeriod?.let { summariesByPeriod[it] }
    val validationWarnings = remember(selectedPeriod, receipt, users, readings, services, summary) {
        buildValidationWarnings(
            period = selectedPeriod,
            users = users,
            receipt = receipt,
            readings = readings,
            services = services,
            summary = summary
        )
    }
    val selectedServiceTotal = if (isUserSummary) {
        activeServices.sumOf { serviceDisplayAmount(it, selectedUser) }
    } else {
        summary.serviceExpensesTotal
    }
    val chartPoints = remember(selectedUser, periodOptions, users, receipts, readings, services, settings) {
        buildConsumptionPoints(
            periods = periodOptions,
            selectedUserId = selectedUser,
            users = users,
            receipts = receipts,
            readings = readings,
            services = services,
            settings = settings
        )
    }

    pendingPaymentUserId?.let { userId ->
        val result = summary.results.firstOrNull { it.userId == userId }
        val balance = paymentBalances[selectedPeriod to userId]
        if (result != null && balance != null) {
            PaymentRegistrationDialog(
                result = result,
                balance = balance,
                existingPayment = payments.firstOrNull {
                    it.period == selectedPeriod && it.userId == userId
                },
                onDismiss = { pendingPaymentUserId = null },
                onSave = { payment ->
                    task {
                        repository.write {
                            savePayment(payment)
                        }
                        pendingPaymentUserId = null
                    }
                },
                onClear = {
                    task {
                        repository.write {
                            deletePayment(selectedPeriod, userId)
                        }
                        pendingPaymentUserId = null
                    }
                }
            )
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (preparingPdf) item { LinearProgressIndicator(); Text("Generando PDF…") }
        if (showQuickStart) {
            item {
                QuickStartCard(
                    hasReceipt = receipts.isNotEmpty(),
                    hasReading = readings.isNotEmpty(),
                    hasUsers = users.isNotEmpty(),
                    syncConfigured = syncConfigured,
                    onOpenReceipt = onOpenReceipt,
                    onOpenReadings = onOpenReadings,
                    onOpenUsers = onOpenUsers,
                    onOpenSync = onOpenSync,
                    onDismiss = {
                        showQuickStart = false
                        uiPrefs.edit().putBoolean(KEY_QUICK_START_DISMISSED, true).apply()
                    }
                )
            }
        }

        item {
            SummaryDashboardCard(
                periodOptions = periodOptions,
                selectedPeriod = selectedPeriod,
                onPeriodSelected = { period = it },
                userOptions = userOptions,
                selectedUser = selectedUser,
                onUserSelected = { selectedUserId = it },
                summary = summary,
                selectedResult = selectedResult,
                selectedPaymentBalance = selectedPaymentBalance,
                generalPaymentTotal = generalPaymentTotal,
                activeServices = activeServices,
                selectedServiceTotal = selectedServiceTotal,
                isUserSummary = isUserSummary,
                canDownloadPdf = visibleResults.isNotEmpty(),
                onShareImage = {
                    val result = selectedResult
                    if (result != null) {
                        runCatching {
                            shareUserSummaryImage(
                                context = context,
                                period = selectedPeriod,
                                result = result,
                                balance = selectedPaymentBalance,
                                activeServices = activeServices
                            )
                        }.onFailure { error ->
                            Toast.makeText(
                                context,
                                "No se pudo compartir la imagen: ${error.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                onDownloadPdf = {
                    task {
                        preparingPdf = true
                        try {
                            pendingPdf = withContext(Dispatchers.Default) { buildSummaryPdfBytes(
                                period = selectedPeriod,
                                userLabel = selectedUserLabel,
                                summary = summary,
                                results = visibleResults,
                                activeServices = activeServices,
                                chartPoints = chartPoints,
                                selectedUserId = selectedUser,
                                paymentBalances = paymentBalances
                            ) }
                            pdfLauncher.launch("resumen_${selectedPeriod}_${selectedUserLabel.fileNameSafe()}.pdf")
                        } finally { preparingPdf = false }
                    }
                }
            )
        }

        if (!isUserSummary && receipt != null) item { PeriodControl(repository, selectedPeriod,
            com.gerar.controlelectrico.domain.Reconciliation.from(receipt, summary)) }
        if (validationWarnings.isNotEmpty()) {
            item {
                ValidationWarningsCard(validationWarnings)
            }
        }

        item {
            HistoryInsightsCard(
                summary = summary,
                previousSummary = previousSummary,
                activeServices = activeServices
            )
        }

        item {
            FormCard(title = "Consumo electrico") {
                ConsumptionChart(chartPoints)
            }
        }

        item { SectionTitle("Pagos por usuario") }

        if (summary.results.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.List,
                    title = "Resumen pendiente",
                    message = "Guarda un recibo y al menos una lectura para calcular los pagos."
                )
            }
        }

        items(visibleResults, key = { it.userId }) { result ->
            PaymentCard(
                result = result,
                activeServices = activeServices,
                userSummary = isUserSummary,
                paymentBalance = paymentBalances[selectedPeriod to result.userId],
                onManagePayment = { pendingPaymentUserId = result.userId }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickStartCard(
    hasReceipt: Boolean,
    hasReading: Boolean,
    hasUsers: Boolean,
    syncConfigured: Boolean,
    onOpenReceipt: () -> Unit,
    onOpenReadings: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenSync: () -> Unit,
    onDismiss: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Inicio rápido", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "Completa estos pasos para obtener tu primer resumen.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            QuickStartStepRow(
                icon = Icons.Default.Person,
                title = "Usuarios",
                message = "Revisa usuarios activos y define si uno es residual.",
                completed = hasUsers
            )
            QuickStartStepRow(
                icon = Icons.Default.Speed,
                title = "Recibo",
                message = "Carga el PDF o registra el recibo del mes.",
                completed = hasReceipt
            )
            QuickStartStepRow(
                icon = Icons.Default.Edit,
                title = "Lecturas",
                message = "Ingresa las lecturas internas del periodo.",
                completed = hasReading
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onOpenReceipt, shape = RoundedCornerShape(22.dp)) {
                    Icon(Icons.Default.Speed, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Recibo")
                }
                OutlinedButton(onClick = onOpenReadings, shape = RoundedCornerShape(22.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Lecturas")
                }
                OutlinedButton(onClick = onOpenUsers, shape = RoundedCornerShape(22.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Usuarios")
                }
                OutlinedButton(onClick = onOpenSync, shape = RoundedCornerShape(22.dp)) {
                    Icon(if (syncConfigured) Icons.Default.CloudUpload else Icons.Default.CloudOff, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (syncConfigured) "Cuenta" else "Sincronizar")
                }
            }

            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("No volver a mostrar")
            }
        }
    }
}

@Composable
private fun QuickStartStepRow(
    icon: ImageVector,
    title: String,
    message: String,
    completed: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (completed) Icons.Default.CheckCircle else icon,
            contentDescription = null,
            tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Text(
            text = if (completed) "Listo" else "Pendiente",
            color = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun ValidationWarningsCard(warnings: List<String>) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Alertas de revision", fontWeight = FontWeight.SemiBold)
            }
            warnings.forEach { warning ->
                Text("- $warning", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HistoryInsightsCard(
    summary: PeriodSummary,
    previousSummary: PeriodSummary?,
    activeServices: List<ServiceExpense>
) {
    FormCard(title = "Historial y comparacion") {
        val topConsumer = summary.results.maxByOrNull { it.consumptionKwh }
        if (previousSummary == null || previousSummary.results.isEmpty()) {
            Text(
                text = "Aun no hay un periodo anterior comparable.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val consumptionDelta = summary.results.sumOf { it.consumptionKwh } -
                previousSummary.results.sumOf { it.consumptionKwh }
            val paymentDelta = summary.totalAssignedWithServices - previousSummary.totalAssignedWithServices
            MetricRow("Consumo vs periodo anterior", consumptionDelta.kwhSigned())
            MetricRow("Pago vs periodo anterior", paymentDelta.moneySigned())
        }
        MetricRow("Mayor consumo", topConsumer?.let { "${it.userName.ifBlank { it.userId }} - ${it.consumptionKwh.kwh()}" } ?: "Sin datos")
        MetricRow("Servicios activos", activeServices.size.toString())
        MetricRow("Total servicios", activeServices.sumOf { it.amount }.money())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryDashboardCard(
    periodOptions: List<String>,
    selectedPeriod: String,
    onPeriodSelected: (String) -> Unit,
    userOptions: List<UserOption>,
    selectedUser: String,
    onUserSelected: (String) -> Unit,
    summary: PeriodSummary,
    selectedResult: PaymentResult?,
    selectedPaymentBalance: PaymentBalance?,
    generalPaymentTotal: Double,
    activeServices: List<ServiceExpense>,
    selectedServiceTotal: Double,
    isUserSummary: Boolean,
    canDownloadPdf: Boolean,
    onShareImage: () -> Unit,
    onDownloadPdf: () -> Unit
) {
    val dashboardTotal = if (isUserSummary && selectedResult != null) {
        selectedPaymentBalance?.outstandingAmount()
            ?: (selectedResult.finalTotal + selectedServiceTotal)
    } else {
        generalPaymentTotal
    }
    val dashboardLabel = if (isUserSummary) "Total a pagar" else "Total general del periodo"
    val userServices = if (selectedResult != null) {
        activeServices
            .map { service -> service to serviceShareForUser(service, selectedResult.userId) }
            .filter { (_, amount) -> amount > 0.0 }
    } else {
        emptyList()
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(dashboardLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = dashboardTotal.money(),
                style = MaterialTheme.typography.titleLarge,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardMetricChip(
                    icon = Icons.Default.Speed,
                    label = if (isUserSummary) "Consumo" else "Usuarios",
                    value = if (isUserSummary) {
                        selectedResult?.consumptionKwh?.kwh() ?: "0.00 kWh"
                    } else {
                        summary.participants.toString()
                    }
                )
                DashboardMetricChip(
                    icon = Icons.Default.AttachMoney,
                    label = if (isUserSummary) "Electricidad" else "Recibo asignado",
                    value = if (isUserSummary) {
                        selectedResult?.finalTotal?.money() ?: "S/ 0.00"
                    } else {
                        summary.totalAssigned.money()
                    }
                )
                DashboardMetricChip(
                    icon = Icons.Default.List,
                    label = "Servicios",
                    value = if (isUserSummary) selectedServiceTotal.money() else summary.serviceExpensesTotal.money()
                )
            }

            if (periodOptions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.DateRange,
                    title = "Sin periodo disponible",
                    message = "Registra un recibo y al menos una lectura para habilitar el resumen."
                )
            } else {
                PeriodDropdown(
                    label = "Periodo",
                    selected = selectedPeriod,
                    options = periodOptions,
                    onSelected = onPeriodSelected
                )
            }

            if (userOptions.size > 1) {
                UserDropdown(
                    label = "Usuario",
                    selected = selectedUser,
                    options = userOptions,
                    onSelected = onUserSelected
                )
            }

            if (isUserSummary && selectedResult != null) {
                MetricRow("Consumo en kWh", selectedResult.consumptionKwh.kwh())
                MetricRow("Total a pagar por consumo eléctrico", selectedResult.finalTotal.money())
                if (userServices.isNotEmpty()) {
                    Divider()
                    Text("Servicios incluidos", fontWeight = FontWeight.SemiBold)
                    userServices.forEach { (service, amount) ->
                        ServiceAmountRow(service, amount)
                    }
                }
                selectedPaymentBalance?.let { balance ->
                    if (balance.previousBalance > 0.0) {
                        Divider()
                        Text("Deudas de pagos anteriores", fontWeight = FontWeight.SemiBold)
                        balance.previousDebtItems.forEach { item ->
                            DebtPeriodRow(item)
                        }
                        MetricRow("Total de deuda anterior", balance.previousBalance.money())
                    }
                    MetricRow("Estado de pago", balance.status.displayName())
                    if (balance.status != null) {
                        MetricRow("Monto pagado", balance.amountPaid.money())
                    }
                }
                Divider()
                MetricRow("Total a pagar", dashboardTotal.money(), important = true)
            } else {
                MetricRow("Estado residual", summary.residualStatus)
                if (summary.thresholdKwhPerUser > 0.0) {
                    MetricRow("Umbral individual", summary.thresholdKwhPerUser.kwh())
                }
                MetricRow("Cargos fijos por usuario", summary.fixedChargesPerUser.money())
                MetricRow("Electrificación Rural (Ley N° 28749) por usuario", summary.ruralElectrificationPerUser.money())
                if (activeServices.isNotEmpty()) {
                    Divider()
                    Text("Servicios adicionales", fontWeight = FontWeight.SemiBold)
                    activeServices.forEach { service ->
                        ServiceAmountRow(service, service.amount)
                    }
                }
                Divider()
                MetricRow("Diferencia recibo - total", summary.receiptDifference.money())
            }

            if (isUserSummary && selectedResult != null) {
                OutlinedButton(
                    onClick = onShareImage,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Compartir resumen como imagen")
                }
            }

            Button(
                enabled = canDownloadPdf,
                onClick = onDownloadPdf,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Descargar PDF")
            }
        }
    }
}

@Composable
private fun DashboardMetricChip(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ServiceAmountRow(service: ServiceExpense, amount: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ServiceAvatar(service.name)
        Column(modifier = Modifier.weight(1f)) {
            Text(service.summaryServiceName(), fontWeight = FontWeight.Medium)
            Text(
                text = if (service.splitCost) "Servicio dividido" else "Servicio completo",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        Text(amount.money(), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DebtPeriodRow(item: DebtItem) {
    val paid = (item.originalAmount - item.remainingAmount).coerceAtLeast(0.0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Periodo ${item.period}", fontWeight = FontWeight.Medium)
            Text(
                if (paid > 0.005) {
                    "Original ${item.originalAmount.money()} - abonado ${paid.money()}"
                } else {
                    "Original ${item.originalAmount.money()} - sin abonos"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        Text(item.remainingAmount.money(), fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaymentCard(
    result: PaymentResult,
    activeServices: List<ServiceExpense>,
    userSummary: Boolean,
    paymentBalance: PaymentBalance?,
    onManagePayment: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${result.userId} - ${result.userName.ifBlank { "Sin nombre" }}",
                fontWeight = FontWeight.SemiBold
            )
            if (userSummary) {
                val userServices = activeServices
                    .map { service -> service to serviceShareForUser(service, result.userId) }
                    .filter { (_, amount) -> amount > 0.0 }
                MetricRow("Consumo en kWh", result.consumptionKwh.kwh())
                MetricRow("Total a pagar por consumo eléctrico", result.finalTotal.money())
                userServices.forEach { (service, amount) ->
                    MetricRow(service.summaryServiceName(), amount.money())
                }
                Divider()
                MetricRow(
                    "Total del periodo",
                    paymentBalance?.currentPeriodAmount?.money()
                        ?: (result.finalTotal + userServices.sumOf { (_, amount) -> amount }).money(),
                    important = true
                )
            } else {
                Text(if (result.isResidual) "Pago residual" else "Pago por lectura interna")
                MetricRow("Consumo", result.consumptionKwh.kwh())
                MetricRow("Importe consumo", result.energyAmount.money())
                MetricRow("Subtotal", result.subtotal.money())
                MetricRow("IGV 18%", result.igv.money())
                MetricRow("Total final", result.finalTotal.money(), important = true)
                if (result.serviceShare > 0.0) {
                    MetricRow("Otros gastos", result.serviceShare.money())
                    MetricRow("Total con servicios", result.finalTotalWithServices.money(), important = true)
                }
            }
            paymentBalance?.let { balance ->
                Divider()
                if (balance.previousBalance > 0.0) {
                    Text("Deudas de pagos anteriores", fontWeight = FontWeight.SemiBold)
                    balance.previousDebtItems.forEach { item ->
                        DebtPeriodRow(item)
                    }
                    MetricRow("Total de deuda anterior", balance.previousBalance.money())
                }
                MetricRow("Estado de pago", balance.status.displayName())
                if (balance.status != null) {
                    MetricRow("Monto pagado", balance.amountPaid.money())
                }
                MetricRow("Saldo por pagar", balance.outstandingAmount().money(), important = true)
            }
            if (!userSummary && result.notes.isNotBlank()) {
                Text(result.notes, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onManagePayment,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Default.AttachMoney, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (paymentBalance?.status == null) "Registrar pago" else "Editar pago")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentRegistrationDialog(
    result: PaymentResult,
    balance: PaymentBalance,
    existingPayment: UserPayment?,
    onDismiss: () -> Unit,
    onSave: (UserPayment) -> Unit,
    onClear: () -> Unit
) {
    var selectedStatus by remember(existingPayment) {
        mutableStateOf(existingPayment?.status)
    }
    var partialAmount by remember(existingPayment) {
        mutableStateOf(existingPayment?.amountPaid?.input().orEmpty())
    }
    var paymentDate by remember(existingPayment) {
        mutableStateOf(existingPayment?.paymentDate.orEmpty().ifBlank { LocalDate.now().toString() })
    }
    var notes by remember(existingPayment) {
        mutableStateOf(existingPayment?.notes.orEmpty())
    }
    var confirmVoid by remember { mutableStateOf(false) }
    if (confirmVoid) {
        ConfirmActionDialog(title = "Anular pago", confirmText = "Anular",
            message = "El saldo se recalculará. El pago anterior quedará en el historial.",
            onDismiss = { confirmVoid = false }, onConfirm = { confirmVoid = false; onClear() })
        return
    }
    val partialValue = partialAmount.replace(',', '.').toDoubleOrNull() ?: 0.0
    val canSave = selectedStatus != null &&
        (selectedStatus != PaymentStatus.PARTIAL ||
            (partialValue > 0.0 && partialValue < balance.totalDue))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Pago de ${result.userName.ifBlank { result.userId }}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricRow("Periodo", balance.period)
                MetricRow("Consumo y servicios", balance.currentPeriodAmount.money())
                if (balance.previousBalance > 0.0) {
                    MetricRow("Saldo anterior", balance.previousBalance.money())
                }
                MetricRow("Total comprometido", balance.totalDue.money(), important = true)

                Text("Estado", fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        PaymentStatus.PAID,
                        PaymentStatus.PARTIAL,
                        PaymentStatus.UNPAID
                    ).forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status.displayName()) }
                        )
                    }
                }

                if (selectedStatus == PaymentStatus.PARTIAL) {
                    OutlinedTextField(
                        value = partialAmount,
                        onValueChange = { partialAmount = it },
                        label = { Text("Monto pagado parcialmente") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            Text("Debe ser mayor a S/ 0.00 y menor a ${balance.totalDue.money()}")
                        }
                    )
                }
                TextInput("Fecha de pago", paymentDate) { paymentDate = it }
                TextInput("Notas", notes) { notes = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val status = selectedStatus ?: return@TextButton
                    onSave(
                        UserPayment(
                            id = existingPayment?.id ?: "${balance.period}|${result.userId}",
                            period = balance.period,
                            userId = result.userId,
                            status = status,
                            amountPaid = when (status) {
                                PaymentStatus.PAID -> balance.totalDue
                                PaymentStatus.PARTIAL -> partialValue
                                PaymentStatus.UNPAID -> 0.0
                            },
                            paymentDate = paymentDate.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            Row {
                if (existingPayment != null) {
                    TextButton(onClick = { confirmVoid = true }) {
                        Text("Anular pago")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun ConsumptionChart(points: List<ConsumptionPoint>) {
    if (points.isEmpty()) {
        Text(
            text = "Aun no hay consumos suficientes para graficar.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val barColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    val maxKwh = (points.maxOfOrNull { it.kwh } ?: 0.0).coerceAtLeast(1.0)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(top = 6.dp)
    ) {
        val horizontalPadding = 8.dp.toPx()
        val gap = 7.dp.toPx()
        val chartTop = 8.dp.toPx()
        val chartBottom = size.height - 16.dp.toPx()
        val chartHeight = chartBottom - chartTop
        val availableWidth = size.width - (horizontalPadding * 2)
        val totalGaps = gap * (points.size - 1).coerceAtLeast(0)
        val barWidth = ((availableWidth - totalGaps) / points.size.coerceAtLeast(1)).coerceAtLeast(6.dp.toPx())

        drawLine(
            color = axisColor,
            start = Offset(horizontalPadding, chartBottom),
            end = Offset(size.width - horizontalPadding, chartBottom),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = axisColor,
            start = Offset(horizontalPadding, chartTop),
            end = Offset(horizontalPadding, chartBottom),
            strokeWidth = 1.dp.toPx()
        )

        points.forEachIndexed { index, point ->
            val ratio = (point.kwh / maxKwh).coerceIn(0.0, 1.0).toFloat()
            val barHeight = chartHeight * ratio
            val left = horizontalPadding + index * (barWidth + gap)
            drawRect(
                color = barColor,
                topLeft = Offset(left, chartBottom - barHeight),
                size = Size(barWidth, barHeight)
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(points.first().period, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(points.last().period, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    MetricRow("Mayor consumo", maxKwh.kwh())
    MetricRow("Ultimo consumo", points.last().kwh.kwh())
}
