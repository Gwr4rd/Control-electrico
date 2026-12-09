package com.gerar.controlelectrico

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gerar.controlelectrico.data.ElectricRepository
import com.gerar.controlelectrico.data.PdfReceiptReader
import com.gerar.controlelectrico.domain.MonthlyReceipt
import com.gerar.controlelectrico.domain.ReceiptPdfData
import kotlinx.coroutines.launch

private const val TARIFF_SINGLE = "Precio único por kWh"

private const val TARIFF_TWO_BLOCKS = "Dos bloques kWh"

private const val TARIFF_ESTIMATED = "Estimar si no hay precio"

private val tariffModeOptions = listOf(
    TARIFF_SINGLE,
    TARIFF_TWO_BLOCKS,
    TARIFF_ESTIMATED
)

@Composable
private fun PdfImportReviewDialog(
    data: ReceiptPdfData,
    preview: Bitmap?,
    uncertain: Set<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Revisar PDF importado") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Estos campos se cargaron al formulario. Los pendientes necesitan revision manual.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                preview?.let { Image(it.asImageBitmap(), "Primera página del recibo", modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp)) }
                data.reviewFields().forEach { field ->
                    PdfFieldStatusRow(field.first, field.second, field.first in uncertain)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Seguir editando")
            }
        }
    )
}

@Composable
private fun PdfFieldStatusRow(label: String, value: String?, uncertain: Boolean) {
    val detected = !value.isNullOrBlank() && !uncertain
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (detected) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (detected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(
                text = when { value.isNullOrBlank() -> "No detectado"; uncertain -> "$value · Verificar con el original"; else -> value },
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ReceiptScreen(repository: ElectricRepository, modifier: Modifier = Modifier) {
    val task = rememberTask()
    val context = LocalContext.current
    var editingOriginalPeriod by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(currentPeriod()) }
    var externalDate by rememberSaveable { mutableStateOf("") }
    var supplyNumber by rememberSaveable { mutableStateOf("") }
    var externalKwh by rememberSaveable { mutableStateOf("") }
    var monthlyBill by rememberSaveable { mutableStateOf("") }
    var singleKwhPrice by rememberSaveable { mutableStateOf("") }
    var priceUpTo30 by rememberSaveable { mutableStateOf("") }
    var priceOver30 by rememberSaveable { mutableStateOf("") }
    var fixedCharge by rememberSaveable { mutableStateOf("") }
    var maintenance by rememberSaveable { mutableStateOf("") }
    var maintenanceOnly by rememberSaveable { mutableStateOf("") }
    var replacementOnly by rememberSaveable { mutableStateOf("") }
    var publicLighting by rememberSaveable { mutableStateOf("") }
    var ruralElectrification by rememberSaveable { mutableStateOf("") }
    var tariffMode by rememberSaveable { mutableStateOf(TARIFF_TWO_BLOCKS) }
    var includeRuralLaw by rememberSaveable { mutableStateOf(true) }
    var splitMaintenanceReplacement by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf("") }
    var importStatus by rememberSaveable { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var sourcePdf by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var uncertain by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var pendingDeleteReceipt by remember { mutableStateOf<MonthlyReceipt?>(null) }
    var pendingPdfReview by remember { mutableStateOf<ReceiptPdfData?>(null) }
    val energy = when (tariffMode) {
        TARIFF_SINGLE -> externalKwh.toDoubleValue() * singleKwhPrice.toDoubleValue()
        TARIFF_TWO_BLOCKS -> minOf(externalKwh.toDoubleValue(), 30.0) * priceUpTo30.toDoubleValue() +
            (externalKwh.toDoubleValue() - 30.0).coerceAtLeast(0.0) * priceOver30.toDoubleValue()
        else -> null
    }
    val reconstructed = energy?.let { (it + fixedCharge.toDoubleValue() + publicLighting.toDoubleValue() +
        (if (splitMaintenanceReplacement) maintenanceOnly.toDoubleValue() + replacementOnly.toDoubleValue() else maintenance.toDoubleValue())) *
        (1 + repository.settings.value.igvRate) + if (includeRuralLaw) ruralElectrification.toDoubleValue() else 0.0 }
    val questionable = sourcePdf.isNotBlank() && (reconstructed == null || kotlin.math.abs(reconstructed - monthlyBill.toDoubleValue()) > 0.02 ||
        uncertain.isNotEmpty() || fixedCharge.isBlank() || publicLighting.isBlank() || externalDate.isBlank() || (!splitMaintenanceReplacement && maintenance.isBlank()))
    var verified by remember(sourcePdf, reconstructed, monthlyBill, questionable) { mutableStateOf(false) }
    val receiptWarnings = listOfNotNull(
        if (questionable) "Comprueba el PDF: total reconstruido ${reconstructed?.money() ?: "no verificable"}, TOTAL DEL MES ${monthlyBill.toDoubleValue().money()}. Puede haber descuentos u otros conceptos." else null,
        "El total del recibo esta en cero".takeIf { monthlyBill.isNotBlank() && monthlyBill.toDoubleValue() <= 0.0 },
        "El kWh exterior esta en cero".takeIf { externalKwh.isNotBlank() && externalKwh.toDoubleValue() <= 0.0 },
        "Revisa el precio único por kWh".takeIf {
            tariffMode == TARIFF_SINGLE && singleKwhPrice.toDoubleValue() <= 0.0
        },
        "Revisa las tarifas kWh por bloques".takeIf {
            tariffMode == TARIFF_TWO_BLOCKS && (
                priceUpTo30.toDoubleValue() <= 0.0 ||
                priceOver30.toDoubleValue() <= 0.0
            )
        }
    )
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        importStatus = "Leyendo PDF..."
        task {
            try {
                val scan = PdfReceiptReader.readReceipt(context, uri)
                val data = scan.data
                verified = false
                sourcePdf = uri.toString()
                preview = scan.preview
                uncertain = ArrayList(scan.uncertain)
                period = data.period.orEmpty()
                externalDate = data.externalReadingDate.orEmpty()
                supplyNumber = data.supplyNumber.orEmpty()
                externalKwh = data.externalKwh?.input().orEmpty()
                monthlyBill = data.monthlyBill?.input().orEmpty()
                tariffMode = when { data.priceKwhUpTo30 == null -> TARIFF_ESTIMATED
                    data.priceKwhRateCount > 1 -> TARIFF_TWO_BLOCKS
                    else -> TARIFF_SINGLE }
                singleKwhPrice = data.priceKwhUpTo30?.input().orEmpty()
                priceUpTo30 = singleKwhPrice
                priceOver30 = data.priceKwhOver30?.input().orEmpty()
                fixedCharge = data.fixedCharge?.input().orEmpty()
                maintenance = data.maintenance?.input().orEmpty()
                maintenanceOnly = data.maintenanceOnly?.input().orEmpty()
                replacementOnly = data.replacementOnly?.input().orEmpty()
                splitMaintenanceReplacement = (data.maintenanceOnly != null || data.replacementOnly != null) && data.maintenance == null ||
                    (data.maintenanceOnly != null && data.replacementOnly != null)
                publicLighting = data.publicLighting?.input().orEmpty()
                includeRuralLaw = data.ruralElectrification != null
                ruralElectrification = data.ruralElectrification?.input().orEmpty()
                importStatus = data.importMessage()
                pendingPdfReview = data
            } catch (e: Exception) { importStatus = e.localizedMessage ?: "No se pudo leer el recibo." }
            finally { isImporting = false }
        }
    }

    pendingPdfReview?.let { data ->
        PdfImportReviewDialog(
            data = data,
            preview = preview,
            uncertain = uncertain.toSet(),
            onDismiss = { pendingPdfReview = null }
        )
    }

    pendingDeleteReceipt?.let { receipt ->
        ConfirmActionDialog(
            title = "Anular recibo",
            confirmText = "Anular",
            message = "Se retirará el recibo de ${receipt.period} del cálculo. El importe original quedará en el historial.",
            onDismiss = { pendingDeleteReceipt = null },
            onConfirm = {
                task {
                    repository.write {
                        deleteReceipt(receipt)
                    }
                    if (editingOriginalPeriod == receipt.period) {
                        editingOriginalPeriod = ""
                    }
                    pendingDeleteReceipt = null
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FormCard(title = "Recibo mensual") {
                Button(
                    enabled = !isImporting,
                    onClick = { pdfLauncher.launch("application/pdf") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isImporting) "Leyendo PDF..." else "Importar PDF")
                }
                if (isImporting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (importStatus.isNotBlank()) {
                    Text(importStatus, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FormSectionLabel("Datos principales")
                TextInput("Periodo (YYYY-MM)", period) { period = it }
                TextInput("Fecha lectura exterior", externalDate) { externalDate = it }
                TextInput("Nro suministro", supplyNumber) { supplyNumber = it }
                FormSectionLabel("Consumo y tarifas")
                DecimalInput("kWh medidor exterior", externalKwh) { externalKwh = it }
                DecimalInput("Recibo del mes S/", monthlyBill) { monthlyBill = it }
                PeriodDropdown(
                    label = "Modo de tarifa kWh",
                    selected = tariffMode,
                    options = tariffModeOptions,
                    onSelected = { tariffMode = it }
                )
                if (tariffMode == TARIFF_SINGLE) {
                    DecimalInput("Precio por kWh", singleKwhPrice) {
                        singleKwhPrice = it
                        priceUpTo30 = it
                        priceOver30 = it
                    }
                } else if (tariffMode == TARIFF_TWO_BLOCKS) {
                    DecimalInput("Precio kWh hasta 30", priceUpTo30) { priceUpTo30 = it }
                    DecimalInput("Precio kWh mayor a 30", priceOver30) { priceOver30 = it }
                } else {
                    Text(
                        text = "Usa esta opcion solo si el recibo no muestra ningun precio kWh; se estimara un precio promedio desde el TOTAL DEL MES.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FormSectionLabel("Cargos del recibo")
                DecimalInput("Cargo fijo", fixedCharge) { fixedCharge = it }
                ToggleRow("Mantenimiento y reposicion separados", splitMaintenanceReplacement) {
                    splitMaintenanceReplacement = it
                }
                if (splitMaintenanceReplacement) {
                    DecimalInput("Mantenimiento", maintenanceOnly) { maintenanceOnly = it }
                    DecimalInput("Reposicion de conexion", replacementOnly) { replacementOnly = it }
                } else {
                    DecimalInput("Mantenimiento y reposicion", maintenance) { maintenance = it }
                }
                DecimalInput("Alumbrado publico", publicLighting) { publicLighting = it }
                ToggleRow("Incluir Electrificación Rural (Ley N° 28749)", includeRuralLaw) {
                    includeRuralLaw = it
                }
                if (includeRuralLaw) {
                    DecimalInput("Electrificación Rural (Ley N° 28749)", ruralElectrification) { ruralElectrification = it }
                }
                TextInput("Observaciones", notes, singleLine = false) { notes = it }
                if (receiptWarnings.isNotEmpty()) {
                    ValidationWarningsCard(receiptWarnings)
                }
                if (sourcePdf.isNotBlank()) {
                    TextButton(onClick = { task {
                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(sourcePdf), "application/pdf")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    } }) { Text("Abrir recibo original") }
                    if (questionable) ToggleRow("He contrastado estos importes con el PDF", verified) { verified = it }
                }
                SaveButton(
                    enabled = !isImporting && period.isNotBlank() && (sourcePdf.isBlank() ||
                        (monthlyBill.toDoubleValue() > 0 && externalKwh.toNullableDoubleValue() != null && (!questionable || verified))),
                    text = if (editingOriginalPeriod.isBlank()) "Guardar recibo" else "Actualizar recibo"
                ) {
                    task {
                        repository.write {
                            saveReceipt(
                                receipt = MonthlyReceipt(
                                    period = period.trim(),
                                    externalReadingDate = externalDate.trim(),
                                    supplyNumber = supplyNumber.trim(),
                                    externalKwh = externalKwh.toDoubleValue(),
                                    monthlyBill = monthlyBill.toDoubleValue(),
                                    priceKwhUpTo30 = when (tariffMode) {
                                        TARIFF_SINGLE -> singleKwhPrice.toDoubleValue()
                                        TARIFF_TWO_BLOCKS -> priceUpTo30.toDoubleValue()
                                        else -> 0.0
                                    },
                                    priceKwhOver30 = when (tariffMode) {
                                        TARIFF_SINGLE -> singleKwhPrice.toDoubleValue()
                                        TARIFF_TWO_BLOCKS -> priceOver30.toDoubleValue()
                                        else -> 0.0
                                    },
                                    fixedCharge = fixedCharge.toDoubleValue(),
                                    maintenance = if (splitMaintenanceReplacement) {
                                        maintenanceOnly.toDoubleValue() + replacementOnly.toDoubleValue()
                                    } else {
                                        maintenance.toDoubleValue()
                                    },
                                    publicLighting = publicLighting.toDoubleValue(),
                                    ruralElectrification = if (includeRuralLaw) ruralElectrification.toDoubleValue() else 0.0,
                                    notes = notes.trim()
                                ),
                                originalPeriod = editingOriginalPeriod.ifBlank { null }
                            )
                        }
                        editingOriginalPeriod = ""
                    }
                }
            }
        }

        item { SectionTitle("Recibos registrados") }

        if (repository.receipts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.DateRange,
                    title = "Sin recibos guardados",
                    message = "Importa un PDF o registra manualmente el primer recibo mensual."
                )
            }
        }

        items(repository.receipts, key = { it.period }) { receipt ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(receipt.period, fontWeight = FontWeight.SemiBold)
                        Text("Recibo: ${receipt.monthlyBill.money()} - kWh: ${receipt.externalKwh.kwh()}")
                        Text(
                            if (receipt.priceKwhUpTo30 > 0.0 && receipt.priceKwhOver30 > 0.0) {
                                if (receipt.priceKwhUpTo30 == receipt.priceKwhOver30) {
                                    "Tarifa única: ${receipt.priceKwhUpTo30.decimal()}"
                                } else {
                                    "Tarifas: ${receipt.priceKwhUpTo30.decimal()} / ${receipt.priceKwhOver30.decimal()}"
                                }
                            } else {
                                "Tarifas: precio promedio estimado"
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            sourcePdf = ""
                            editingOriginalPeriod = receipt.period
                            period = receipt.period
                            externalDate = receipt.externalReadingDate
                            supplyNumber = receipt.supplyNumber
                            externalKwh = receipt.externalKwh.input()
                            monthlyBill = receipt.monthlyBill.input()
                            singleKwhPrice = if (receipt.priceKwhUpTo30 == receipt.priceKwhOver30) receipt.priceKwhUpTo30.input() else ""
                            priceUpTo30 = receipt.priceKwhUpTo30.input()
                            priceOver30 = receipt.priceKwhOver30.input()
                            fixedCharge = receipt.fixedCharge.input()
                            maintenance = receipt.maintenance.input()
                            maintenanceOnly = ""
                            replacementOnly = ""
                            splitMaintenanceReplacement = false
                            publicLighting = receipt.publicLighting.input()
                            ruralElectrification = receipt.ruralElectrification.input()
                            tariffMode = when {
                                receipt.priceKwhUpTo30 <= 0.0 && receipt.priceKwhOver30 <= 0.0 -> TARIFF_ESTIMATED
                                receipt.priceKwhUpTo30 == receipt.priceKwhOver30 -> TARIFF_SINGLE
                                else -> TARIFF_TWO_BLOCKS
                            }
                            includeRuralLaw = receipt.ruralElectrification > 0.0
                            notes = receipt.notes
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar recibo")
                    }
                    IconButton(
                        onClick = { pendingDeleteReceipt = receipt }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar recibo")
                    }
                }
            }
        }
    }
}

private fun ReceiptPdfData.importMessage(): String {
    val fields = listOf(
        period,
        externalReadingDate,
        supplyNumber,
        externalKwh,
        monthlyBill,
        priceKwhUpTo30,
        priceKwhOver30,
        fixedCharge,
        maintenance,
        maintenanceOnly,
        replacementOnly,
        publicLighting,
        ruralElectrification
    )
    val detected = fields.count { it != null }
    return "PDF leido: $detected de ${fields.size} campos detectados. Revisa los datos antes de guardar."
}

private fun ReceiptPdfData.reviewFields(): List<Pair<String, String?>> {
    return listOf(
        "Periodo" to period,
        "Fecha lectura exterior" to externalReadingDate,
        "Nro suministro" to supplyNumber,
        "kWh exterior" to externalKwh?.kwh(),
        "Recibo del mes" to monthlyBill?.money(),
        if (priceKwhRateCount <= 1) {
            "Precio por kWh" to priceKwhUpTo30?.decimal()
        } else {
            "Precio kWh hasta 30" to priceKwhUpTo30?.decimal()
        },
        if (priceKwhRateCount <= 1) {
            "Modo tarifa" to "Precio único por kWh".takeIf { priceKwhUpTo30 != null }
        } else {
            "Precio kWh mayor a 30" to priceKwhOver30?.decimal()
        },
        "Cargo fijo" to fixedCharge?.money(),
        "Mantenimiento y reposicion" to maintenance?.money(),
        "Mantenimiento" to maintenanceOnly?.money(),
        "Reposicion de conexion" to replacementOnly?.money(),
        "Alumbrado publico" to publicLighting?.money(),
        "Electrificación Rural (Ley N° 28749)" to ruralElectrification?.money()
    )
}
