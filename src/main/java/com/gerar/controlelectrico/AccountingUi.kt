package com.gerar.controlelectrico

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.gerar.controlelectrico.domain.Reconciliation
import com.gerar.controlelectrico.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun rememberTask(): (suspend () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    if (busy) {
        var show by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(350); show = true }
        if (show) AlertDialog(onDismissRequest = {}, title = { Text("Procesando") }, text = {
            Column { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Espera a que termine la operación.") }
        }, confirmButton = {})
    }
    return { task ->
        if (!busy) {
            busy = true
            scope.launch {
                try { task() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { Toast.makeText(context, e.localizedMessage ?: "No se pudo completar la operación.", Toast.LENGTH_LONG).show() }
                finally { busy = false }
            }
        }
    }
}

@Composable
internal fun PeriodControl(repo: ElectricRepository, period: String, result: Reconciliation) {
    val closed = repo.closedPeriods[period] == true
    var editing by remember(period) { mutableStateOf(false) }
    var reason by rememberSaveable(period) { mutableStateOf("") }
    var history by remember(period) { mutableStateOf(false) }
    val task = rememberTask()
    val money: (Double) -> String = { String.format(Locale.US, "S/ %.2f", it) }
    val label = when { result.difference > 0 -> "Falta distribuir"; result.difference < 0 -> "Distribuido de más"; else -> "Diferencia" }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Conciliación · " + if (closed) "Cerrado" else "Abierto", style = MaterialTheme.typography.titleMedium)
        Text("Recibo: ${money(result.bill)} · Electricidad asignada: ${money(result.electricityAllocated)}")
        Text("Servicios: ${money(result.services)} · Servicios asignados: ${money(result.servicesAllocated)}")
        Text("Redondeo eléctrico incluido: ${money(result.rounding)}")
        Text("Por distribuir: ${money(result.expected)} · Distribuido: ${money(result.distributed)}")
        Text("$label: ${money(kotlin.math.abs(result.difference))}", style = MaterialTheme.typography.titleMedium)
        if (result.difference != 0.0) Text("Diferencia eléctrica: ${money(result.electricGap)}. Diferencia en servicios: ${money(result.serviceGap)}. Revisa tarifas, participantes y redondeo.")
        Text("Solo cargos del mes, sin pagos ni deudas anteriores.", style = MaterialTheme.typography.bodySmall)
        Row {
            TextButton(onClick = { reason = ""; editing = true }) { Text(if (closed) "Reabrir periodo" else "Cerrar periodo") }
            TextButton(onClick = { history = true }) { Text("Historial") }
        }
    }
    if (editing) AlertDialog(onDismissRequest = { editing = false }, title = { Text(if (closed) "Reabrir $period" else "Cerrar $period") },
        text = { Column {
            Text(if (closed) "Se habilitarán las correcciones." else "$label: ${money(kotlin.math.abs(result.difference))}. Se protegerán los importes de este mes en este dispositivo.")
            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(if (closed) "Motivo de reapertura" else "Explicación de la diferencia") })
        } }, confirmButton = { TextButton(enabled = !repo.writing.value && ((!closed && result.difference == 0.0) || reason.isNotBlank()), onClick = {
            task { repo.write { setPeriodClosed(period, !closed, reason, result) }; editing = false }
        }) { Text("Confirmar") } }, dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancelar") } })
    if (history) AuditDialog(repo, period) { history = false }
}

private fun describeChange(event: AccountEvent): String {
    fun obj(raw: String?) = raw?.takeIf { it.startsWith("{") }?.let { org.json.JSONObject(it) }
    val from = obj(event.beforeValue)
    val to = obj(event.afterValue)
    if (from == null && to == null) return "Antes: ${event.beforeValue ?: "Sin registro"} · Después: ${event.afterValue ?: "Anulado"}"
    val fields = (from?.keys()?.asSequence()?.toList().orEmpty() + to?.keys()?.asSequence()?.toList().orEmpty()).distinct()
    val names = mapOf("amountPaid" to "Abono", "monthlyBill" to "Recibo del mes", "amount" to "Importe", "period" to "Periodo",
        "currentReading" to "Lectura actual", "previousReading" to "Lectura anterior", "externalKwh" to "Consumo exterior",
        "status" to "Estado", "userId" to "Usuario", "notes" to "Notas", "name" to "Nombre")
    return fields.mapNotNull { key ->
        val old = from?.opt(key)?.toString()
        val new = to?.opt(key)?.toString()
        if (old == new) null else "${names[key] ?: key}: ${old ?: "Sin registro"} → ${new ?: "Anulado"}"
    }.joinToString("\n")
}

@Composable
internal fun AuditDialog(repo: ElectricRepository, period: String, dismiss: () -> Unit) {
    var limit by remember { mutableStateOf(30) }
    var events by remember { mutableStateOf(emptyList<AccountEvent>()) }
    LaunchedEffect(period, limit, repo.revision.value) { events = repo.history(period, limit) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Historial · $period") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (events.isEmpty()) Text("Sin movimientos registrados.")
            events.forEach {
                val action = when { it.afterValue == null -> "Anulación"; it.beforeValue == null -> "Alta"; else -> "Cambio" }
                val timestamp = Instant.ofEpochMilli(it.atMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                Text("$action · ${it.kind} ${it.recordKey}", style = MaterialTheme.typography.titleSmall)
                Text("$timestamp · ${it.origin}")
                Text(describeChange(it))
                if (it.reason.isNotBlank()) Text("Motivo: ${it.reason}")
                HorizontalDivider()
            }
            if (events.size == limit) TextButton(onClick = { limit += 30 }) { Text("Ver más") }
        }
    }, confirmButton = { TextButton(onClick = dismiss) { Text("Volver") } })
}
