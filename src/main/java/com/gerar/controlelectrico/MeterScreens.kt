package com.gerar.controlelectrico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import com.gerar.controlelectrico.domain.ReadingEntry
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gerar.controlelectrico.data.ElectricRepository
import com.gerar.controlelectrico.domain.ElectricUser
import com.gerar.controlelectrico.domain.MeterReading
import com.gerar.controlelectrico.domain.ServiceExpense
import com.gerar.controlelectrico.domain.isActiveInPeriod
import com.gerar.controlelectrico.domain.isResidualInPeriod
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun UsersScreen(repository: ElectricRepository, modifier: Modifier = Modifier) {
    val task = rememberTask()
    var userId by rememberSaveable { mutableStateOf(nextUserId(repository.users.size + 1)) }
    var name by rememberSaveable { mutableStateOf("") }
    var internalMeter by rememberSaveable { mutableStateOf("") }
    var isActive by rememberSaveable { mutableStateOf(true) }
    var isResidual by rememberSaveable { mutableStateOf(false) }
    var statePeriod by rememberSaveable { mutableStateOf(currentPeriod()) }
    var notes by rememberSaveable { mutableStateOf("") }
    var pendingDeleteUser by remember { mutableStateOf<ElectricUser?>(null) }
    val todayPeriod = currentPeriod()

    pendingDeleteUser?.let { user ->
        ConfirmActionDialog(
            title = "Eliminar usuario",
            message = "Se inactivara a ${user.name.ifBlank { user.userId }} desde el periodo actual sin borrar su historial.",
            onDismiss = { pendingDeleteUser = null },
            onConfirm = {
                task {
                    repository.write {
                        deleteUser(user)
                    }
                    pendingDeleteUser = null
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
            FormCard(title = "Usuario") {
                TextInput("ID usuario", userId) { userId = it.uppercase(Locale.US) }
                TextInput("Nombre", name) { name = it }
                TextInput("Medidor interno", internalMeter) { internalMeter = it }
                TextInput("Periodo del cambio (YYYY-MM)", statePeriod) { statePeriod = it }
                ToggleRow("Activo", isActive) { isActive = it }
                ToggleRow("Usuario residual", isResidual) { isResidual = it }
                TextInput("Notas", notes, singleLine = false) { notes = it }
                SaveButton(
                    enabled = userId.isNotBlank() && name.isNotBlank(),
                    text = "Guardar usuario"
                ) {
                    task {
                        repository.write {
                            saveUser(
                                user = ElectricUser(
                                    userId = userId.trim(),
                                    name = name.trim(),
                                    internalMeter = internalMeter.trim(),
                                    isActive = isActive,
                                    isResidual = isResidual,
                                    notes = notes.trim()
                                ),
                                statePeriod = statePeriod.trim()
                            )
                        }
                        userId = nextUserId(repository.users.size + 1)
                        name = ""
                        internalMeter = ""
                        isActive = true
                        isResidual = false
                        statePeriod = todayPeriod
                        notes = ""
                    }
                }
            }
        }

        item { SectionTitle("Usuarios registrados") }

        items(repository.users, key = { it.userId }) { user ->
            val activeNow = user.isActiveInPeriod(todayPeriod)
            val residualNow = user.isResidualInPeriod(todayPeriod)
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${user.userId} - ${user.name}", fontWeight = FontWeight.SemiBold)
                        Text(user.internalMeter.ifBlank { "Sin medidor interno" })
                        Text(
                            listOf(
                                if (activeNow) "Activo" else "Inactivo",
                                if (residualNow) "Residual" else ""
                            ).filter { it.isNotBlank() }.joinToString(" - ")
                        )
                        if (user.notes.isNotBlank()) Text(user.notes)
                    }
                    IconButton(
                        onClick = {
                            userId = user.userId
                            name = user.name
                            internalMeter = user.internalMeter
                            isActive = user.isActiveInPeriod(todayPeriod)
                            isResidual = user.isResidualInPeriod(todayPeriod)
                            statePeriod = todayPeriod
                            notes = user.notes
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar usuario")
                    }
                    IconButton(onClick = { pendingDeleteUser = user }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar usuario")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingsScreen(repository: ElectricRepository, modifier: Modifier = Modifier) {
    val task = rememberTask()
    var editingId by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(repository.receipts.firstOrNull()?.period ?: currentPeriod()) }
    var userId by rememberSaveable {
        mutableStateOf(
            repository.users.firstOrNull { it.isActiveInPeriod(period) && !it.isResidualInPeriod(period) }?.userId
                .orEmpty()
        )
    }
    var internalDate by rememberSaveable { mutableStateOf("") }
    var previousReading by rememberSaveable { mutableStateOf("") }
    var currentReading by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteReading by remember { mutableStateOf<MeterReading?>(null) }
    val eligible = repository.users.filter { it.isActiveInPeriod(period) && !it.isResidualInPeriod(period) }
    val readingWarnings = ReadingEntry.warnings(period, internalDate, previousReading.toNullableDoubleValue(), currentReading.toNullableDoubleValue()) +
        listOfNotNull(
            "Selecciona un usuario activo con medidor propio.".takeIf { eligible.none { it.userId == userId } },
            "Ya existe una lectura para este usuario y periodo. Edita la lectura registrada.".takeIf {
                repository.readings.any { it.userId == userId && it.period == period && it.id != editingId }
            }
        )

    fun applyPreviousReadingSuggestion(nextUserId: String = userId, nextDate: String = internalDate) {
        previousReading = ReadingEntry.previous(repository.readings, nextUserId, nextDate, editingId)?.input().orEmpty()
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = internalDate.toDateMillisOrNull() ?: LocalDate.now().toDateMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedMillis ->
                            val selectedDate = selectedMillis.toIsoDate()
                            if (internalDate != selectedDate) {
                                internalDate = selectedDate
                                applyPreviousReadingSuggestion(nextDate = selectedDate)
                            }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    pendingDeleteReading?.let { reading ->
        ConfirmActionDialog(
            title = "Eliminar lectura",
            message = "Se eliminara la lectura de ${reading.userId} del periodo ${reading.period}.",
            onDismiss = { pendingDeleteReading = null },
            onConfirm = {
                task {
                    repository.write {
                        deleteReading(reading)
                    }
                    pendingDeleteReading = null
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
            FormCard(title = "Lectura interna") {
                FormSectionLabel("Usuario y fecha")
                TextInput("Periodo (AAAA-MM)", period) { period = it }
                UserDropdown("Usuario", userId, eligible.map { UserOption(it.userId, "${it.name} (${it.userId})") }) { next ->
                    if (userId != next) {
                        userId = next
                        currentReading = ""
                        applyPreviousReadingSuggestion(nextUserId = next)
                    }
                }
                FormSectionLabel("Lectura")
                Button(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (internalDate.isBlank()) "Elegir fecha de lectura" else "Fecha de lectura: $internalDate")
                }
                DecimalInput("Lectura anterior", previousReading) { previousReading = it }
                DecimalInput("Lectura actual", currentReading) { currentReading = it }
                TextInput("Observaciones", notes, singleLine = false) { notes = it }
                if (readingWarnings.isNotEmpty() && (internalDate.isNotBlank() || currentReading.isNotBlank() || eligible.isEmpty())) {
                    ValidationWarningsCard(readingWarnings)
                }
                SaveButton(
                    enabled = readingWarnings.isEmpty(),
                    text = "Guardar lectura"
                ) {
                    task {
                        repository.write {
                            saveReading(
                                MeterReading(
                                    id = editingId,
                                    period = period.trim(),
                                    userId = userId.trim(),
                                    isResidual = false,
                                    internalReadingDate = internalDate.trim(),
                                    previousReading = previousReading.toNullableDoubleValue(),
                                    currentReading = currentReading.toNullableDoubleValue(),
                                    notes = notes.trim()
                                )
                            )
                        }
                        editingId = ""
                        previousReading = ""
                        currentReading = ""
                        notes = ""
                    }
                }
            }
        }

        item { SectionTitle("Lecturas registradas") }

        if (repository.readings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Edit,
                    title = "Sin lecturas internas",
                    message = "Registra una lectura por usuario para activar el resumen del periodo."
                )
            }
        }

        items(repository.readings, key = { it.id }) { reading ->
            val user = repository.users.firstOrNull { it.userId == reading.userId }
            val isResidualUserInReadingPeriod = user?.isResidualInPeriod(reading.period) == true
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${reading.period} - ${reading.userId}", fontWeight = FontWeight.SemiBold)
                        Text(user?.name.orEmpty().ifBlank { "Usuario no encontrado" })
                        Text(if (isResidualUserInReadingPeriod) "Usuario residual" else "Lectura directa")
                        Text("Anterior: ${reading.previousReading?.input().orEmpty()}  Actual: ${reading.currentReading?.input().orEmpty()}")
                    }
                    IconButton(
                        onClick = {
                            editingId = reading.id
                            period = reading.period
                            userId = reading.userId
                            internalDate = reading.internalReadingDate
                            previousReading = reading.previousReading?.input().orEmpty()
                            currentReading = reading.currentReading?.input().orEmpty()
                            notes = reading.notes
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar lectura")
                    }
                    IconButton(onClick = { pendingDeleteReading = reading }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar lectura")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParticipantChips(
    users: List<ElectricUser>,
    selectedIds: List<String>,
    onToggle: (ElectricUser, Boolean) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        users.forEach { user ->
            val selected = user.userId in selectedIds
            FilterChip(
                selected = selected,
                onClick = { onToggle(user, !selected) },
                label = { Text(user.name.ifBlank { user.userId }) },
                leadingIcon = {
                    Icon(
                        imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = RoundedCornerShape(18.dp)
            )
        }
    }
}

@Composable
internal fun ServiceAvatar(serviceName: String) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = serviceIcon(serviceName),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

private fun serviceIcon(serviceName: String): ImageVector {
    val normalized = serviceName.lowercase(Locale.US)
    return when {
        "agua" in normalized || "sedapal" in normalized -> Icons.Default.WaterDrop
        "internet" in normalized -> Icons.Default.Wifi
        "netflix" in normalized || "hbo" in normalized || "disney" in normalized || "streaming" in normalized -> Icons.Default.Movie
        "otro" in normalized -> Icons.Default.Public
        else -> Icons.Default.AttachMoney
    }
}

@Composable
internal fun ServicesScreen(repository: ElectricRepository, modifier: Modifier = Modifier) {
    val task = rememberTask()
    var editingId by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(repository.receipts.firstOrNull()?.period ?: currentPeriod()) }
    var selectedService by rememberSaveable { mutableStateOf(serviceOptions.first()) }
    var customServiceName by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var isActive by rememberSaveable { mutableStateOf(true) }
    var splitCost by rememberSaveable { mutableStateOf(true) }
    var participantCount by rememberSaveable {
        mutableStateOf(repository.users.count { it.isActiveInPeriod(period) }.coerceAtLeast(1).toString())
    }
    var participantUserIdsRaw by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var pendingDeleteService by remember { mutableStateOf<ServiceExpense?>(null) }
    val serviceName = selectedServiceName(selectedService, customServiceName)
    val visibleServices = repository.serviceExpenses.filter { it.amount > 0.0 }
    val selectedParticipantIds = participantUserIdsRaw.toParticipantIds()
    val activeUsersForService = repository.users.filter { it.isActiveInPeriod(period) }

    pendingDeleteService?.let { service ->
        ConfirmActionDialog(
            title = "Anular gasto de servicio",
            confirmText = "Anular",
            message = "Se retirará ${service.name} del periodo ${service.period}. El gasto original quedará en el historial.",
            onDismiss = { pendingDeleteService = null },
            onConfirm = {
                task {
                    repository.write {
                        deleteServiceExpense(service)
                    }
                    pendingDeleteService = null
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
            FormCard(title = "Servicios y otros gastos") {
                FormSectionLabel("Datos del servicio")
                TextInput("Periodo (YYYY-MM)", period) { period = it }
                PeriodDropdown(
                    label = "Servicio",
                    selected = selectedService,
                    options = serviceOptions,
                    onSelected = { selected ->
                        selectedService = selected
                        if (selected != OTHER_SERVICE_OPTION) customServiceName = ""
                    }
                )
                if (selectedService == OTHER_SERVICE_OPTION) {
                    TextInput("Nombre del servicio", customServiceName) { customServiceName = it }
                }
                DecimalInput("Monto total S/", amount) { amount = it }
                FormSectionLabel("Distribucion")
                ToggleRow("Activo", isActive) { isActive = it }
                ToggleRow("Dividir costo", splitCost) { splitCost = it }
                if (splitCost) {
                    DecimalInput("Usuarios que usan/pagan", participantCount) { participantCount = it }
                    if (activeUsersForService.isNotEmpty()) {
                        Text("Participantes especificos", style = MaterialTheme.typography.labelLarge)
                        ParticipantChips(
                            users = activeUsersForService,
                            selectedIds = selectedParticipantIds,
                            onToggle = { user, checked ->
                                participantUserIdsRaw = selectedParticipantIds
                                    .toMutableSet()
                                    .apply {
                                        if (checked) add(user.userId) else remove(user.userId)
                                    }
                                    .sorted()
                                    .joinToString("|")
                                val selectedCount = participantUserIdsRaw.toParticipantIds().size
                                if (selectedCount > 0) participantCount = selectedCount.toString()
                            }
                        )
                    }
                }
                TextInput("Notas", notes, singleLine = false) { notes = it }
                SaveButton(
                    enabled = period.isNotBlank() && serviceName.isNotBlank() && amount.toDoubleValue() > 0.0,
                    text = if (editingId.isBlank()) "Guardar servicio" else "Actualizar servicio"
                ) {
                    task {
                        repository.write {
                            saveServiceExpense(
                                ServiceExpense(
                                    id = editingId,
                                    period = period.trim(),
                                    name = serviceName,
                                    amount = amount.toDoubleValue(),
                                    isActive = isActive,
                                    splitCost = splitCost,
                                    participantCount = if (splitCost) selectedParticipantIds.size.takeIf { it > 0 } ?: participantCount.toIntValue() else 1,
                                    participantUserIds = if (splitCost) selectedParticipantIds else emptyList(),
                                    notes = notes.trim()
                                )
                            )
                        }
                        editingId = ""
                        selectedService = serviceOptions.first()
                        customServiceName = ""
                        amount = ""
                        isActive = true
                        splitCost = true
                        participantCount = repository.users.count { it.isActiveInPeriod(period) }.coerceAtLeast(1).toString()
                        participantUserIdsRaw = ""
                        notes = ""
                    }
                }
            }
        }

        item { SectionTitle("Servicios registrados") }

        if (visibleServices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AttachMoney,
                    title = "Sin servicios con monto",
                    message = "Agrega internet, agua, streaming u otro gasto para incluirlo en el resumen."
                )
            }
        }

        items(visibleServices, key = { it.id }) { service ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServiceAvatar(service.name)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${service.period} - ${service.name}", fontWeight = FontWeight.SemiBold)
                        Text("Monto: ${service.amount.money()}")
                        Text(
                            if (service.splitCost) {
                                "Divide entre ${service.serviceParticipantCount()} usuario(s): ${safeServiceShare(service).money()} c/u"
                            } else {
                                "No dividido"
                            }
                        )
                        if (service.participantUserIds.isNotEmpty()) {
                            Text("Participantes: ${service.participantUserIds.joinToString(", ")}")
                        }
                        Text(if (service.isActive) "Activo" else "Inactivo")
                        if (service.notes.isNotBlank()) Text(service.notes)
                    }
                    Switch(
                        checked = service.isActive,
                        onCheckedChange = { checked ->
                            task {
                                repository.write {
                                    saveServiceExpense(service.copy(isActive = checked))
                                }
                            }
                        }
                    )
                    IconButton(
                        onClick = {
                            editingId = service.id
                            period = service.period
                            val option = matchingServiceOption(service.name)
                            selectedService = option
                            customServiceName = if (option == OTHER_SERVICE_OPTION) service.name else ""
                            amount = service.amount.input()
                            isActive = service.isActive
                            splitCost = service.splitCost
                            participantCount = service.participantCount.toString()
                            participantUserIdsRaw = service.participantUserIds.joinToString("|")
                            notes = service.notes
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar servicio")
                    }
                    IconButton(onClick = { pendingDeleteService = service }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar servicio")
                    }
                }
            }
        }
    }
}
