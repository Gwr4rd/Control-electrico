package com.gerar.controlelectrico

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.gerar.controlelectrico.data.ElectricRepository
import com.gerar.controlelectrico.data.GoogleSheetsAuthorization
import com.gerar.controlelectrico.data.GoogleSheetsBackupManager
import com.gerar.controlelectrico.data.SupabaseConfig
import com.gerar.controlelectrico.data.SupabaseSyncManager
import com.gerar.controlelectrico.data.SupabaseSyncPhase
import com.gerar.controlelectrico.domain.AppSettings
import com.gerar.controlelectrico.domain.ElectricCalculator
import com.gerar.controlelectrico.domain.ElectricUser
import com.gerar.controlelectrico.domain.MeterReading
import com.gerar.controlelectrico.domain.MonthlyReceipt
import com.gerar.controlelectrico.domain.PaymentBalance
import com.gerar.controlelectrico.domain.PaymentStatus
import com.gerar.controlelectrico.domain.PeriodSummary
import com.gerar.controlelectrico.domain.ServiceExpense
import com.gerar.controlelectrico.domain.UserPeriodState
import com.gerar.controlelectrico.domain.UserPayment
import com.gerar.controlelectrico.domain.isActiveInPeriod
import com.gerar.controlelectrico.domain.isResidualInPeriod
import com.gerar.controlelectrico.ui.theme.ControlElectricoTheme
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cleanupInstalledUpdateIfNeeded(applicationContext)
        setContent {
            var repository by remember { mutableStateOf<ElectricRepository?>(null) }
            var failure by remember { mutableStateOf("") }
            var attempt by remember { mutableStateOf(0) }
            LaunchedEffect(attempt) {
                failure = ""
                try { repository = ElectricRepository.open(applicationContext) }
                catch (e: Exception) { failure = e.localizedMessage ?: "No se pudo abrir la base de datos" }
            }
            val ready = repository
            ControlElectricoTheme(amoled = ready?.isAmoled?.value ?: false) {
                if (ready == null) {
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                        if (failure.isBlank()) { LinearProgressIndicator(); Text("Abriendo registros…") }
                        else { Text(failure); TextButton(onClick = { attempt++ }) { Text("Reintentar") } }
                    }
                } else {
                    val syncManager = remember(ready) { SupabaseSyncManager.get(applicationContext, ready) }
                    Box { ControlElectricoApp(ready, syncManager)
                        if (ready.writing.value) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                    }
                }
            }
        }
    }
}

internal data class AppTab(
    val title: String,
    val icon: ImageVector
)

internal data class UserOption(
    val id: String,
    val label: String
)

internal data class ConsumptionPoint(
    val period: String,
    val kwh: Double
)

private data class BackupData(
    val users: List<ElectricUser>,
    val receipts: List<MonthlyReceipt>,
    val readings: List<MeterReading>,
    val services: List<ServiceExpense>,
    val payments: List<UserPayment> = emptyList()
)

private data class PendingImport(
    val backup: BackupData,
    val sourceLabel: String
)

private enum class GoogleSheetsAction {
    EXPORT,
    IMPORT
}

private data class LocalBackupInfo(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long
)

private data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val body: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val publishedAt: String
)

internal const val ALL_USERS_OPTION = "__all_users__"
internal const val OTHER_SERVICE_OPTION = "Otro servicio"
private const val USERS_MANAGEMENT_TAB = 4
private const val SERVICES_MANAGEMENT_TAB = 5
private const val BACKUP_CENTER_TAB = 6
private const val SETTINGS_TAB = 7
private const val ACCOUNT_SYNC_TAB = 8
private const val DIAGNOSTICS_TAB = 9
private const val PRIVACY_TAB = 10
private const val ABOUT_TAB = 11
internal const val KEY_QUICK_START_DISMISSED = "quick_start_dismissed"
private const val APP_CREATOR_WEBSITE = "https://github.com/Gwr4rd/Control-electrico"

internal val serviceOptions = listOf(
    "Netflix",
    "HBO Max",
    "Disney",
    "Otros streaming",
    "Servicio de Internet",
    "Agua y alcantarillado (Sedapal)",
    OTHER_SERVICE_OPTION
)


internal val appTabs = listOf(
    AppTab("Recibo", Icons.Outlined.Speed),
    AppTab("Lecturas", Icons.Outlined.ElectricMeter),
    AppTab("Servicios", Icons.Outlined.Widgets),
    AppTab("Resumen", Icons.Outlined.BarChart)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ControlElectricoApp(
    repository: ElectricRepository,
    syncManager: SupabaseSyncManager
) {
    val task = rememberTask()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableStateOf(3) }
    var lastMainTab by rememberSaveable { mutableStateOf(3) }
    var menuExpanded by remember { mutableStateOf(false) }
    var pendingCsv by remember { mutableStateOf("") }
    var pendingJson by remember { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<PendingImport?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var startupUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var startupUpdateMessage by rememberSaveable { mutableStateOf("") }
    var startupUpdateDownloading by rememberSaveable { mutableStateOf(false) }
    var startupUpdateProgress by rememberSaveable { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val logo = if (repository.isAmoled.value) R.drawable.medidor_amoled else R.drawable.medidor_original
    val isManagementScreen = selectedTab == USERS_MANAGEMENT_TAB ||
        selectedTab == SERVICES_MANAGEMENT_TAB ||
        selectedTab == BACKUP_CENTER_TAB ||
        selectedTab == SETTINGS_TAB ||
        selectedTab == ACCOUNT_SYNC_TAB ||
        selectedTab == DIAGNOSTICS_TAB ||
        selectedTab == PRIVACY_TAB ||
        selectedTab == ABOUT_TAB
    val title = when (selectedTab) {
        0 -> "Recibo"
        1 -> "Lecturas"
        2 -> "Servicios"
        3 -> "Control Eléctrico"
        USERS_MANAGEMENT_TAB -> "Usuarios"
        SERVICES_MANAGEMENT_TAB -> "Servicios"
        BACKUP_CENTER_TAB -> "Respaldo"
        SETTINGS_TAB -> "Configuración"
        ACCOUNT_SYNC_TAB -> "Cuenta y sincronización"
        DIAGNOSTICS_TAB -> "Diagnóstico"
        PRIVACY_TAB -> "Privacidad"
        ABOUT_TAB -> "Acerca de"
        else -> "Control Eléctrico"
    }

    BackHandler(enabled = isManagementScreen) {
        selectedTab = lastMainTab
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val bytes = pendingCsv.takeIf { it.isNotBlank() }?.toByteArray(Charsets.UTF_8)
        pendingCsv = ""
        if (uri != null) scope.launch { writeExport(context, uri, bytes) }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bytes = pendingJson.takeIf { it.isNotBlank() }?.toByteArray(Charsets.UTF_8)
        pendingJson = ""
        if (uri != null) scope.launch { writeExport(context, uri, bytes) }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        task {
            val parsed = withContext(Dispatchers.IO) {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("No se pudo abrir el respaldo.")
                parseBackupContent(raw, backupPassword)
            }
            pendingImport = PendingImport(parsed, "archivo seleccionado")
        }
    }
    val startupInstallPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        Toast.makeText(
            context,
            "Si activaste el permiso, vuelve a tocar Descargar e instalar.",
            Toast.LENGTH_LONG
        ).show()
    }

    LaunchedEffect(repository.settings.value.updateRepositoryUrl) {
        val repositoryUrl = repository.settings.value.updateRepositoryUrl
        if (repositoryUrl.isBlank() || !shouldCheckGithubUpdate(context)) return@LaunchedEffect
        runCatching {
            checkForGithubUpdate(context, repositoryUrl)
        }.onSuccess { update ->
            markGithubUpdateChecked(context)
            if (update != null) {
                startupUpdate = update
                startupUpdateMessage = ""
            }
        }.onFailure {
            markGithubUpdateChecked(context)
        }
    }

    pendingImport?.let { pending ->
        ImportPreviewDialog(
            backup = pending.backup,
            currentBackup = repository.snapshotBackupData(),
            sourceLabel = pending.sourceLabel,
            onDismiss = { pendingImport = null },
            onConfirm = { replaceAll ->
                task {
                    val autoBackup = withContext(Dispatchers.IO) { saveAutomaticBackupBeforeImport(context, repository) } ?: error("No se pudo guardar la copia previa. No se importaron datos.")
                    repository.write("Importación: ${pending.sourceLabel}") {
                        if (replaceAll) {
                            replaceAllData(
                                importedUsers = pending.backup.users,
                                importedReceipts = pending.backup.receipts,
                                importedReadings = pending.backup.readings,
                                importedServices = pending.backup.services,
                                importedPayments = pending.backup.payments
                            )
                        } else {
                            mergeAllData(
                                importedUsers = pending.backup.users,
                                importedReceipts = pending.backup.receipts,
                                importedReadings = pending.backup.readings,
                                importedServices = pending.backup.services,
                                importedPayments = pending.backup.payments
                            )
                        }
                    }
                    pendingImport = null
                    val mode = if (replaceAll) "reemplazados" else "fusionados"
                    val backupMessage = autoBackup?.let { " Copia previa: ${it.name}" }.orEmpty()
                    Toast.makeText(context, "Datos $mode correctamente.$backupMessage", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    startupUpdate?.let { update ->
        UpdateAvailableDialog(
            update = update,
            message = startupUpdateMessage,
            downloading = startupUpdateDownloading,
            progress = startupUpdateProgress,
            onDismiss = {
                startupUpdate = null
                startupUpdateMessage = ""
            },
            onInstall = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    startupUpdateMessage = "Activa Permitir desde esta fuente para instalar el APK descargado."
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                    startupInstallPermissionLauncher.launch(intent)
                    return@UpdateAvailableDialog
                }

                startupUpdateDownloading = true
                startupUpdateProgress = 0
                startupUpdateMessage = "Descargando APK..."
                scope.launch {
                    runCatching {
                        downloadAndInstallUpdate(context, update) { progress ->
                            startupUpdateProgress = progress
                        }
                    }.onSuccess {
                        startupUpdateMessage = "APK descargado. Confirma la instalacion en Android."
                    }.onFailure { error ->
                        startupUpdateMessage = "No se pudo instalar: ${error.message ?: "error desconocido"}"
                    }
                    startupUpdateDownloading = false
                }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (repository.isAmoled.value) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    titleContentColor = if (repository.isAmoled.value) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    navigationIconContentColor = if (repository.isAmoled.value) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    actionIconContentColor = if (repository.isAmoled.value) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                ),
                navigationIcon = {
                    if (isManagementScreen) {
                        IconButton(onClick = { selectedTab = lastMainTab }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
                        }
                    } else {
                        Image(
                            painter = painterResource(id = logo),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(51.dp)
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
                    )
                },
                actions = {
                    if (!isManagementScreen) {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Abrir menú")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = RoundedCornerShape(24.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            shadowElevation = 10.dp
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.ManageAccounts, contentDescription = null) },
                                text = { Text("Administrar usuarios") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = USERS_MANAGEMENT_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                                text = { Text("Centro de respaldo") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = BACKUP_CENTER_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        if (syncManager.isSignedIn()) Icons.Default.CloudUpload else Icons.Default.CloudOff,
                                        contentDescription = null
                                    )
                                },
                                text = { Text("Cuenta y sincronización") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = ACCOUNT_SYNC_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                text = { Text("Configuración") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = SETTINGS_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.ErrorOutline, contentDescription = null) },
                                text = { Text("Diagnóstico") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = DIAGNOSTICS_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                                text = { Text("Privacidad") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = PRIVACY_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                text = { Text("Acerca de") },
                                onClick = {
                                    lastMainTab = selectedTab
                                    selectedTab = ABOUT_TAB
                                    menuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        if (repository.isAmoled.value) Icons.Default.LightMode else Icons.Default.NightsStay,
                                        contentDescription = null
                                    )
                                },
                                text = { Text(if (repository.isAmoled.value) "Modo diurno" else "Modo nocturno") },
                                onClick = {
                                    repository.setAmoled(!repository.isAmoled.value)
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isManagementScreen) {
                LiquidBottomBar(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it }
                )
            }
        }
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (selectedTab) {
            0 -> ReceiptScreen(repository, modifier)
            1 -> ReadingsScreen(repository, modifier)
            2 -> ServicesScreen(repository, modifier)
            3 -> SummaryScreen(
                repository = repository,
                modifier = modifier,
                onOpenReceipt = { selectedTab = 0 },
                onOpenReadings = { selectedTab = 1 },
                onOpenUsers = {
                    lastMainTab = selectedTab
                    selectedTab = USERS_MANAGEMENT_TAB
                },
                onOpenSync = {
                    lastMainTab = selectedTab
                    selectedTab = ACCOUNT_SYNC_TAB
                },
                syncConfigured = syncManager.isConfigured()
            )
            USERS_MANAGEMENT_TAB -> UsersScreen(repository, modifier)
            SERVICES_MANAGEMENT_TAB -> ServicesScreen(repository, modifier)
            BACKUP_CENTER_TAB -> BackupCenterScreen(
                repository = repository,
                modifier = modifier,
                onExportCsvDocument = {
                    task {
                        pendingCsv = withContext(Dispatchers.Default) { buildBackupCsv(repository) }
                        csvLauncher.launch("${backupFileStem()}.csv")
                    }
                },
                onExportJsonDocument = {
                    task {
                        pendingJson = withContext(Dispatchers.Default) { buildBackupJsonForExport(repository, backupPassword) }
                        jsonLauncher.launch("${backupFileStem()}.json")
                    }
                },
                onImportDocument = {
                    backupImportLauncher.launch("*/*")
                },
                onPreviewImport = { backup, source ->
                    pendingImport = PendingImport(backup, source)
                },
                backupPassword = backupPassword,
                onBackupPasswordChange = { backupPassword = it }
            )
            SETTINGS_TAB -> SettingsScreen(repository, modifier)
            ACCOUNT_SYNC_TAB -> AccountSyncScreen(syncManager, modifier)
            DIAGNOSTICS_TAB -> DiagnosticsScreen(repository, syncManager, modifier)
            PRIVACY_TAB -> PrivacyScreen(modifier)
            ABOUT_TAB -> AboutScreen(modifier)
        }
    }
}

@Composable
private fun AccountSyncScreen(
    syncManager: SupabaseSyncManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentConfig = syncManager.config.value
    val currentSession = syncManager.session.value
    val syncState = syncManager.state.value
    var projectUrl by rememberSaveable(currentConfig.url) { mutableStateOf(currentConfig.url) }
    var publicKey by rememberSaveable(currentConfig.anonKey) { mutableStateOf(currentConfig.anonKey) }
    var email by rememberSaveable(currentSession?.email) { mutableStateOf(currentSession?.email.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var createAccount by rememberSaveable { mutableStateOf(false) }
    var showSetupGuide by rememberSaveable { mutableStateOf(false) }
    val busy = syncState.phase == SupabaseSyncPhase.SYNCING

    if (showSetupGuide) {
        SupabaseSetupGuide(
            modifier = modifier,
            onBack = { showSetupGuide = false }
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = when (syncState.phase) {
                                SupabaseSyncPhase.ERROR,
                                SupabaseSyncPhase.UNCONFIGURED,
                                SupabaseSyncPhase.SIGNED_OUT -> Icons.Default.CloudOff
                                else -> Icons.Default.CloudUpload
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = syncStatusTitle(syncManager),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = syncState.message,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        if (busy) {
                            Text(
                                text = "${syncState.progress}%",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (busy) {
                        LinearProgressIndicator(
                            progress = { syncState.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(100.dp))
                        )
                    }
                }
            }
        }

        if (!syncManager.isConfigured()) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Conectar proyecto Supabase", fontWeight = FontWeight.Bold)
                        Text(
                            "Estos datos se solicitan una sola vez. Se encuentran en la configuración API del proyecto.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = projectUrl,
                            onValueChange = { projectUrl = it },
                            label = { Text("URL del proyecto") },
                            placeholder = { Text("https://xxxxx.supabase.co") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = publicKey,
                            onValueChange = { publicKey = it },
                            label = { Text("Clave pública (publishable o anon)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                syncManager.saveConfig(SupabaseConfig(projectUrl, publicKey))
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Guardar conexión")
                        }
                        OutlinedButton(
                            onClick = { showSetupGuide = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.List, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Cómo crear y configurar Supabase")
                        }
                        Text(
                            "Usa solamente la clave pública. Nunca ingreses la clave service_role.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        } else if (!syncManager.isSignedIn()) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !createAccount,
                                onClick = { createAccount = false },
                                label = { Text("Iniciar sesión") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = createAccount,
                                onClick = { createAccount = true },
                                label = { Text("Crear cuenta") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Correo") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Contraseña") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (email.isBlank() || password.length < 6) {
                                    Toast.makeText(
                                        context,
                                        "Escribe un correo y una contraseña de al menos 6 caracteres",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    scope.launch {
                                        runCatching {
                                            if (createAccount) {
                                                val confirmationRequired = syncManager.signUp(email, password)
                                                if (confirmationRequired) {
                                                    Toast.makeText(
                                                        context,
                                                        "Revisa tu correo para confirmar la cuenta",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            } else {
                                                syncManager.signIn(email, password)
                                            }
                                            password = ""
                                        }
                                    }
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (createAccount) "Crear cuenta propia" else "Entrar y sincronizar")
                        }
                        TextButton(
                            onClick = {
                                syncManager.saveConfig(SupabaseConfig())
                                projectUrl = ""
                                publicKey = ""
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Cambiar conexión de Supabase")
                        }
                    }
                }
            }
        } else {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            currentSession?.email.orEmpty().ifBlank { "Cuenta conectada" },
                            fontWeight = FontWeight.Bold
                        )
                        Divider()
                        MetricRow(
                            "Última sincronización",
                            syncManager.lastSyncedAt.value
                                .takeIf { it.isNotBlank() }
                                ?.take(19)
                                ?.replace("T", " ")
                                ?: "Aún no realizada"
                        )
                        MetricRow(
                            "Revisión en la nube",
                            syncManager.revision.value.takeIf { it > 0 }?.toString() ?: "Sin respaldo"
                        )
                        MetricRow(
                            "Cambios locales",
                            if (syncManager.hasPendingChanges()) "Pendientes de subir" else "Ninguno"
                        )
                    }
                }
            }

            if (syncState.phase == SupabaseSyncPhase.CONFLICT) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Cambios en dos dispositivos",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Fusionar conserva ambos respaldos y da prioridad a este dispositivo cuando un registro coincide.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        syncManager.resolveConflict(SupabaseSyncManager.CONFLICT_CLOUD)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Usar datos de la nube")
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        syncManager.resolveConflict(SupabaseSyncManager.CONFLICT_MERGE)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Fusionar respaldos")
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        syncManager.resolveConflict(SupabaseSyncManager.CONFLICT_DEVICE)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Usar este dispositivo")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = { scope.launch { syncManager.signOut() } },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cerrar sesión")
                    }
                    Button(
                        onClick = { scope.launch { syncManager.syncNow() } },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Sincronizar")
                    }
                }
            }
        }

        if (syncState.error.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        syncState.error,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SupabaseSetupGuide(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Volver a la conexión")
            }
        }
        item {
            Text(
                "Configurar Supabase",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Sigue estos pasos una sola vez para dejar lista la sincronización segura por cuenta.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            SetupGuideStep(
                number = "1",
                title = "Crear el proyecto",
                text = "Abre Supabase, crea un proyecto llamado ControlElectrico, guarda la contraseña de base de datos y elige la región más cercana."
            )
        }
        item {
            Button(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://database.new/"))
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Public, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Abrir Supabase")
            }
        }
        item {
            SetupGuideStep(
                number = "2",
                title = "Crear la tabla segura",
                text = "En SQL Editor pulsa New query, pega el script de configuración y selecciona Run."
            )
        }
        item {
            OutlinedButton(
                onClick = {
                    val sql = context.resources.openRawResource(R.raw.supabase_setup)
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Supabase Control Electrico", sql))
                    Toast.makeText(context, "Script SQL copiado", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Copiar script SQL")
            }
        }
        item {
            SetupGuideStep(
                number = "3",
                title = "Habilitar correo y contraseña",
                text = "En Authentication > Providers abre Email y activa Email provider. Para una primera prueba puedes desactivar Confirm email."
            )
        }
        item {
            SetupGuideStep(
                number = "4",
                title = "Copiar la conexión",
                text = "En Settings > API Keys copia Project URL y Publishable key. Nunca copies Secret key ni service_role."
            )
        }
        item {
            SetupGuideStep(
                number = "5",
                title = "Conectar tus dispositivos",
                text = "Regresa a esta pantalla, guarda la URL y la clave pública. Crea la cuenta en el primer dispositivo e inicia sesión con la misma cuenta en los demás."
            )
        }
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Text(
                        "La configuración es correcta cuando Authentication > Users muestra tu correo y la tabla control_electrico_sync contiene una fila.",
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupGuideStep(
    number: String,
    title: String,
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

private fun syncStatusTitle(syncManager: SupabaseSyncManager): String {
    return when (syncManager.state.value.phase) {
        SupabaseSyncPhase.UNCONFIGURED -> "Supabase no configurado"
        SupabaseSyncPhase.SIGNED_OUT -> "Sin cuenta conectada"
        SupabaseSyncPhase.SYNCING -> "Sincronizando"
        SupabaseSyncPhase.SYNCED -> if (syncManager.hasPendingChanges()) {
            "Cambios pendientes"
        } else {
            "Sincronizado"
        }
        SupabaseSyncPhase.CONFLICT -> "Requiere revisión"
        SupabaseSyncPhase.ERROR -> "Error de sincronización"
    }
}

@Composable
private fun ImportPreviewDialog(
    backup: BackupData,
    currentBackup: BackupData,
    sourceLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    var replaceAll by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Importar respaldo") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Origen: $sourceLabel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ImportDataSummary(title = "Datos actuales", backup = currentBackup)
                ImportDataSummary(title = "Datos del respaldo", backup = backup)
                Divider()
                ToggleRow("Reemplazar todo", replaceAll) { replaceAll = it }
                Text(
                    text = if (replaceAll) {
                        "Se creara una copia automatica local y luego se reemplazaran usuarios, recibos, lecturas, servicios y pagos actuales."
                    } else {
                        "Se creara una copia automatica local y luego se fusionaran registros. Si una clave coincide, el respaldo importado tendra prioridad."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Revisa las cantidades antes de continuar. Esta accion puede cambiar el resumen de periodos anteriores.",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(replaceAll) }) {
                Text(if (replaceAll) "Reemplazar datos" else "Fusionar datos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ImportDataSummary(title: String, backup: BackupData) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            MetricRow("Usuarios", backup.users.size.toString())
            MetricRow("Recibos", backup.receipts.size.toString())
            MetricRow("Lecturas", backup.readings.size.toString())
            MetricRow("Servicios", backup.services.size.toString())
            MetricRow("Pagos", backup.payments.size.toString())
            MetricRow("Ultimo periodo", backup.latestPeriod().ifBlank { "Sin periodo" })
        }
    }
}

@Composable
private fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    message: String,
    downloading: Boolean,
    progress: Int,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        icon = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
        title = { Text("Actualizacion disponible") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hay una nueva version de Control Electrico.")
                MetricRow("Version", update.versionName)
                MetricRow("Archivo", update.apkAssetName)
                MetricRow("Tamaño", update.apkSizeBytes.fileSize())
                if (update.releaseName.isNotBlank()) {
                    MetricRow("Release", update.releaseName)
                }
                if (message.isNotBlank()) {
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (downloading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("$progress%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = "Android pedira confirmar la instalacion manualmente.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                onClick = onInstall,
                shape = RoundedCornerShape(22.dp)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Descargar e instalar")
            }
        },
        dismissButton = {
            TextButton(enabled = !downloading, onClick = onDismiss) {
                Text("Mas tarde")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
internal fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String = "Eliminar",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}


@Composable
private fun BackupCenterScreen(
    repository: ElectricRepository,
    modifier: Modifier = Modifier,
    onExportCsvDocument: () -> Unit,
    onExportJsonDocument: () -> Unit,
    onImportDocument: () -> Unit,
    onPreviewImport: (BackupData, String) -> Unit,
    backupPassword: String,
    onBackupPasswordChange: (String) -> Unit
) {
    val task = rememberTask()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val googleSheetsManager = remember { GoogleSheetsBackupManager(context.applicationContext) }
    var refreshKey by rememberSaveable { mutableStateOf(0) }
    var localBackups by remember { mutableStateOf(emptyList<LocalBackupInfo>()) }
    LaunchedEffect(refreshKey) { localBackups = withContext(Dispatchers.IO) { listLocalBackups(context) } }
    var googleSheetInput by rememberSaveable { mutableStateOf(repository.settings.value.googleSheetId) }
    var googleSheetsBusy by rememberSaveable { mutableStateOf(false) }
    var googleSheetsMessage by rememberSaveable { mutableStateOf("") }
    var pendingGoogleAction by remember { mutableStateOf<GoogleSheetsAction?>(null) }

    fun runGoogleSheetsAction(action: GoogleSheetsAction, accessToken: String) {
        scope.launch {
            googleSheetsBusy = true
            googleSheetsMessage = if (action == GoogleSheetsAction.EXPORT) {
                "Subiendo respaldo a Google Sheets..."
            } else {
                "Leyendo respaldo desde Google Sheets..."
            }
            runCatching {
                when (action) {
                    GoogleSheetsAction.EXPORT -> {
                        val targetSheetId = GoogleSheetsBackupManager.extractSheetId(googleSheetInput)
                            .ifBlank { repository.settings.value.googleSheetId }
                        val result = googleSheetsManager.exportBackup(
                            accessToken = accessToken,
                            backupJson = withContext(Dispatchers.Default) { buildBackupJson(repository) },
                            existingSpreadsheetId = targetSheetId
                        )
                        googleSheetInput = result.spreadsheetId
                        repository.write {
                            saveSettings(
                                repository.settings.value.copy(
                                    googleSheetId = result.spreadsheetId,
                                    googleSheetName = "Control Electrico",
                                    googleSheetUpdatedAt = result.updatedAt
                                )
                            )
                        }
                        googleSheetsMessage = "Respaldo guardado en Google Sheets."
                        Toast.makeText(context, "Respaldo guardado en Google Sheets", Toast.LENGTH_LONG).show()
                    }
                    GoogleSheetsAction.IMPORT -> {
                        val targetSheetId = GoogleSheetsBackupManager.extractSheetId(googleSheetInput)
                            .ifBlank { repository.settings.value.googleSheetId }
                        if (targetSheetId.isBlank()) error("Pega el enlace o ID de una hoja de Google Sheets.")
                        val raw = googleSheetsManager.importBackup(accessToken, targetSheetId)
                        googleSheetInput = targetSheetId
                        repository.write {
                            saveSettings(
                                repository.settings.value.copy(
                                    googleSheetId = targetSheetId,
                                    googleSheetName = "Control Electrico",
                                    googleSheetUpdatedAt = LocalDateTime.now().toString()
                                )
                            )
                        }
                        onPreviewImport(withContext(Dispatchers.Default) { parseBackupContent(raw, backupPassword) }, "Google Sheets")
                        googleSheetsMessage = "Respaldo de Google Sheets listo para revisar."
                    }
                }
            }.onFailure { error ->
                googleSheetsMessage = "Google Sheets: ${error.message}"
                Toast.makeText(context, googleSheetsMessage, Toast.LENGTH_LONG).show()
            }
            googleSheetsBusy = false
        }
    }

    val googleSheetsAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingGoogleAction ?: return@rememberLauncherForActivityResult
        pendingGoogleAction = null
        if (result.resultCode != Activity.RESULT_OK) {
            googleSheetsMessage = "Permiso de Google Sheets cancelado."
            Toast.makeText(context, googleSheetsMessage, Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        runCatching {
            googleSheetsManager.authorizationFromIntent(result.data)
        }.onSuccess { authorization ->
            runGoogleSheetsAction(action, authorization.accessToken)
        }.onFailure { error ->
            googleSheetsMessage = "Google Sheets: ${error.message}"
            Toast.makeText(context, googleSheetsMessage, Toast.LENGTH_LONG).show()
        }
    }

    fun requestGoogleSheets(action: GoogleSheetsAction) {
        val activity = context as? Activity
        if (activity == null) {
            googleSheetsMessage = "Google Sheets requiere abrir la app desde Android."
            Toast.makeText(context, googleSheetsMessage, Toast.LENGTH_LONG).show()
            return
        }
        pendingGoogleAction = action
        googleSheetsBusy = true
        googleSheetsMessage = "Solicitando permiso de Google Sheets..."
        scope.launch {
            runCatching {
                googleSheetsManager.authorize(activity)
            }.onSuccess { authorization ->
                when (authorization) {
                    is GoogleSheetsAuthorization.Ready -> {
                        runGoogleSheetsAction(action, authorization.accessToken)
                    }
                    is GoogleSheetsAuthorization.NeedsResolution -> {
                        googleSheetsBusy = false
                        googleSheetsMessage = "Autoriza Google Sheets para continuar."
                        googleSheetsAuthLauncher.launch(
                            IntentSenderRequest.Builder(authorization.pendingIntent.intentSender).build()
                        )
                    }
                }
            }.onFailure { error ->
                googleSheetsBusy = false
                googleSheetsMessage = "Google Sheets: ${error.message}"
                Toast.makeText(context, googleSheetsMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SummaryBackupCard(repository)
        }

        item {
            FormCard(title = "Proteccion opcional") {
                Text(
                    text = "Si colocas una clave, los respaldos JSON se guardaran cifrados. Para importar un respaldo cifrado debes escribir la misma clave antes de seleccionarlo.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextInput("Clave para respaldo protegido", backupPassword) {
                    onBackupPasswordChange(it)
                }
            }
        }

        item {
            FormCard(title = "Guardar respaldo local") {
                Text(
                    text = "Se guarda dentro del almacenamiento de la app y queda disponible en el historial local.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        task {
                            val file = withContext(Dispatchers.IO) {
                                saveLocalBackup(
                                    context,
                                    "${backupFileStem()}.json",
                                    buildBackupJsonForExport(repository, backupPassword)
                                )
                            }
                            refreshKey++
                            val mode = if (backupPassword.isBlank()) "JSON local" else "JSON protegido local"
                            Toast.makeText(context, "Respaldo $mode: ${file.name}", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar JSON local")
                }
                Button(
                    onClick = {
                        task {
                            val file = withContext(Dispatchers.IO) {
                                saveLocalBackup(context, "${backupFileStem()}.csv", buildBackupCsv(repository))
                            }
                            refreshKey++
                            Toast.makeText(context, "Respaldo CSV local: ${file.name}", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar CSV local")
                }
            }
        }

        item {
            FormCard(title = "Archivo o Google Drive") {
                Text(
                    text = "Elige Google Drive en el selector de Android para guardar o importar desde la nube.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        Toast.makeText(context, "Elige Google Drive o una carpeta del telefono", Toast.LENGTH_SHORT).show()
                        onExportJsonDocument()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar JSON en archivo/Drive")
                }
                Button(
                    onClick = {
                        Toast.makeText(context, "Elige Google Drive o una carpeta del telefono", Toast.LENGTH_SHORT).show()
                        onExportCsvDocument()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar CSV en archivo/Drive")
                }
                Button(
                    onClick = {
                        Toast.makeText(context, "Selecciona un respaldo CSV o JSON", Toast.LENGTH_SHORT).show()
                        onImportDocument()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Importar desde archivo/Drive")
                }
            }
        }

        item {
            FormCard(title = "Google Sheets") {
                Text(
                    text = "Crea o actualiza una hoja de calculo en tu Google Drive. La hoja guarda un respaldo completo y pestañas legibles para revisar usuarios, recibos, lecturas, servicios y pagos.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextInput("ID o enlace de la hoja", googleSheetInput) {
                    googleSheetInput = it
                }
                Button(
                    enabled = !googleSheetsBusy,
                    onClick = { requestGoogleSheets(GoogleSheetsAction.EXPORT) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Subir respaldo a Google Sheets")
                }
                Button(
                    enabled = !googleSheetsBusy,
                    onClick = { requestGoogleSheets(GoogleSheetsAction.IMPORT) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Importar desde Google Sheets")
                }
                if (googleSheetsBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (googleSheetsMessage.isNotBlank()) {
                    Text(googleSheetsMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (repository.settings.value.googleSheetId.isNotBlank()) {
                    MetricRow("Hoja vinculada", repository.settings.value.googleSheetId)
                    MetricRow(
                        "Ultima actualizacion",
                        repository.settings.value.googleSheetUpdatedAt.ifBlank { "Pendiente" }
                    )
                }
            }
        }

        item { SectionTitle("Historial local") }

        if (localBackups.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Save,
                    title = "Sin respaldos locales",
                    message = "Guarda un respaldo local o importa datos para crear copias automaticas."
                )
            }
        }

        items(localBackups, key = { it.path }) { backup ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (backup.name.endsWith(".json", ignoreCase = true)) Icons.Default.Save else Icons.Default.FileDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(backup.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${backup.sizeBytes.fileSize()} - ${backup.lastModifiedMillis.fileDateTime()}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = {
                            task {
                                val data = withContext(Dispatchers.IO) { parseBackupContent(File(backup.path).readText(Charsets.UTF_8), backupPassword) }
                                onPreviewImport(data, "historial local: ${backup.name}")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurar este respaldo")
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryBackupCard(repository: ElectricRepository) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Datos actuales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            MetricRow("Usuarios", repository.users.size.toString())
            MetricRow("Recibos", repository.receipts.size.toString())
            MetricRow("Lecturas", repository.readings.size.toString())
            MetricRow("Servicios", repository.serviceExpenses.count { it.amount > 0.0 }.toString())
        }
    }
}

@Composable
private fun SettingsScreen(repository: ElectricRepository, modifier: Modifier = Modifier) {
    val task = rememberTask()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = repository.settings.value
    var igvPercent by rememberSaveable { mutableStateOf((current.igvRate * 100.0).input()) }
    var roundUp by rememberSaveable { mutableStateOf(current.roundUpToTenth) }
    var supplyAlias by rememberSaveable { mutableStateOf(current.supplyAlias) }
    var accountHolder by rememberSaveable { mutableStateOf(current.accountHolder) }
    var reminderEnabled by rememberSaveable { mutableStateOf(current.monthlyReminderEnabled) }
    var reminderDay by rememberSaveable { mutableStateOf(current.reminderDay.toString()) }
    var updateRepositoryUrl by rememberSaveable { mutableStateOf(current.updateRepositoryUrl) }
    var checkingUpdate by rememberSaveable { mutableStateOf(false) }
    var downloadingUpdate by rememberSaveable { mutableStateOf(false) }
    var updateMessage by rememberSaveable { mutableStateOf("") }
    var updateProgress by rememberSaveable { mutableStateOf(0) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "Sin permiso de notificaciones no se mostrara el recordatorio.", Toast.LENGTH_LONG).show()
        }
    }
    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        Toast.makeText(
            context,
            "Si activaste el permiso, vuelve a tocar Descargar e instalar.",
            Toast.LENGTH_LONG
        ).show()
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FormCard(title = "Calculo electrico") {
                DecimalInput("IGV (%)", igvPercent) { igvPercent = it }
                ToggleRow("Redondear hacia arriba a decimos", roundUp) { roundUp = it }
            }
        }
        item {
            FormCard(title = "Datos del suministro") {
                TextInput("Nombre del suministro", supplyAlias) { supplyAlias = it }
                TextInput("Titular o referencia", accountHolder) { accountHolder = it }
            }
        }
        item {
            FormCard(title = "Recordatorio mensual") {
                ToggleRow("Activar recordatorio", reminderEnabled) { reminderEnabled = it }
                DecimalInput("Dia del mes (1-28)", reminderDay) { reminderDay = it }
                SaveButton(enabled = true, text = "Guardar configuracion") {
                    val next = AppSettings(
                        igvRate = (igvPercent.toDoubleValue() / 100.0).coerceAtLeast(0.0),
                        roundUpToTenth = roundUp,
                        supplyAlias = supplyAlias.trim(),
                        accountHolder = accountHolder.trim(),
                        monthlyReminderEnabled = reminderEnabled,
                        reminderDay = reminderDay.toIntValue().coerceIn(1, 28),
                        googleSheetId = repository.settings.value.googleSheetId,
                        googleSheetName = repository.settings.value.googleSheetName,
                        googleSheetUpdatedAt = repository.settings.value.googleSheetUpdatedAt,
                        updateRepositoryUrl = normalizeGithubRepositoryUrl(updateRepositoryUrl.trim())
                    )
                    updateRepositoryUrl = next.updateRepositoryUrl
                    task {
                        repository.write {
                            saveSettings(next)
                        }
                        if (next.monthlyReminderEnabled) {
                            if (Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            scheduleMonthlyReminder(context, next.reminderDay)
                        } else {
                            cancelMonthlyReminder(context)
                        }
                        Toast.makeText(context, "Configuración guardada", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        item {
            FormCard(title = "Actualizaciones por GitHub") {
                TextInput("Repositorio GitHub", updateRepositoryUrl) { updateRepositoryUrl = it }
                Text(
                    text = "Ejemplo: https://github.com/tu_usuario/control-electrico. La app revisara el ultimo Release y buscara un APK.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    enabled = !checkingUpdate && !downloadingUpdate && updateRepositoryUrl.isNotBlank(),
                    onClick = {
                        val normalized = normalizeGithubRepositoryUrl(updateRepositoryUrl.trim())
                        updateRepositoryUrl = normalized
                        task {
                            repository.write {
                                saveSettings(repository.settings.value.copy(updateRepositoryUrl = normalized))
                            }
                            availableUpdate = null
                            updateMessage = "Consultando GitHub..."
                            checkingUpdate = true
                            scope.launch {
                                runCatching {
                                    checkForGithubUpdate(context, normalized)
                                }.onSuccess { update ->
                                    availableUpdate = update
                                    updateMessage = update?.let {
                                        "Nueva version disponible: ${it.versionName} (${it.apkAssetName})"
                                    } ?: "La app ya esta actualizada."
                                }.onFailure { error ->
                                    updateMessage = "No se pudo verificar: ${error.message ?: "error desconocido"}"
                                }
                                checkingUpdate = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (checkingUpdate) "Buscando..." else "Buscar actualizacion")
                }

                if (updateMessage.isNotBlank()) {
                    Text(updateMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                availableUpdate?.let { update ->
                    MetricRow("Version encontrada", update.versionName)
                    MetricRow("Tamaño APK", update.apkSizeBytes.fileSize())
                    if (update.releaseName.isNotBlank()) {
                        MetricRow("Release", update.releaseName)
                    }
                    Button(
                        enabled = !downloadingUpdate,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                !context.packageManager.canRequestPackageInstalls()
                            ) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                                installPermissionLauncher.launch(intent)
                                updateMessage = "Activa Permitir desde esta fuente para instalar el APK descargado."
                                return@Button
                            }

                            downloadingUpdate = true
                            updateProgress = 0
                            updateMessage = "Descargando APK..."
                            scope.launch {
                                runCatching {
                                    downloadAndInstallUpdate(context, update) { progress ->
                                        updateProgress = progress
                                    }
                                }.onSuccess {
                                    updateMessage = "APK descargado. Confirma la instalacion en Android."
                                }.onFailure { error ->
                                    updateMessage = "No se pudo instalar: ${error.message ?: "error desconocido"}"
                                }
                                downloadingUpdate = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (downloadingUpdate) "Descargando $updateProgress%" else "Descargar e instalar")
                    }
                    if (downloadingUpdate) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(
    repository: ElectricRepository,
    syncManager: SupabaseSyncManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var backups by remember { mutableStateOf(emptyList<LocalBackupInfo>()) }
    LaunchedEffect(Unit) { backups = withContext(Dispatchers.IO) { listLocalBackups(context) } }
    val latestBackup = backups.maxByOrNull { it.lastModifiedMillis }
    val syncState = syncManager.state.value
    val versionName = remember { appVersionName(context) }
    var auditMonths by remember { mutableStateOf(emptyList<String>()) }
    var auditPeriod by rememberSaveable { mutableStateOf("") }
    var showAudit by remember { mutableStateOf(false) }
    LaunchedEffect(repository.revision.value) {
        auditMonths = repository.historyPeriods().filter { it.isNotBlank() } + "General"
        if (auditPeriod !in auditMonths) auditPeriod = auditMonths.first()
    }
    if (showAudit) AuditDialog(repository, if (auditPeriod == "General") "" else auditPeriod) { showAudit = false }
    val diagnosticsText = buildDiagnosticsText(repository, syncManager, latestBackup, versionName)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FormCard(title = "Historial de cambios") {
                PeriodDropdown("Periodo", auditPeriod, auditMonths) { auditPeriod = it }
                TextButton(onClick = { showAudit = true }) { Text("Ver movimientos y anulaciones") }
            }
        }
        item {
            FormCard(title = "Estado general") {
                MetricRow("Version Android", versionName)
                MetricRow("Usuarios", repository.users.size.toString())
                MetricRow("Recibos", repository.receipts.size.toString())
                MetricRow("Lecturas", repository.readings.size.toString())
                MetricRow("Servicios con monto", repository.serviceExpenses.count { it.amount > 0.0 }.toString())
                MetricRow("Pagos registrados", repository.payments.size.toString())
            }
        }

        item {
            FormCard(title = "Respaldo") {
                MetricRow("Respaldos locales", backups.size.toString())
                MetricRow(
                    "Ultimo respaldo",
                    latestBackup?.let { "${it.name} - ${it.lastModifiedMillis.fileDateTime()}" } ?: "Sin respaldos"
                )
                Text(
                    text = "Antes de importar datos, la app crea una copia automatica local para poder revisar el estado anterior.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FormCard(title = "Sincronización") {
                MetricRow("Estado", syncStatusTitle(syncManager))
                MetricRow("Mensaje", syncState.message.ifBlank { "Sin mensaje" })
                MetricRow("Progreso", "${syncState.progress}%")
                MetricRow("Revision nube", syncManager.revision.value.toString())
                MetricRow(
                    "Ultima sincronización",
                    syncManager.lastSyncedAt.value.takeIf { it.isNotBlank() } ?: "Aun no realizada"
                )
                MetricRow("Cambios pendientes", if (syncManager.hasPendingChanges()) "Si" else "No")
                if (syncState.error.isNotBlank()) {
                    Text(syncState.error, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        item {
            FormCard(title = "Acciones de soporte") {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Diagnostico Control Electrico", diagnosticsText))
                        Toast.makeText(context, "Diagnostico copiado", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Copiar diagnostico")
                }
                Text(
                    text = "No copia contrasenas ni claves de Supabase. Solo incluye conteos, version y estado visible.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PrivacyScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FormCard(title = "Resumen de privacidad") {
                PrivacyBullet("Los datos principales se guardan en el telefono usando almacenamiento local de la app.")
                PrivacyBullet("La sincronización con Supabase es opcional y solo funciona si el usuario configura una cuenta.")
                PrivacyBullet("Los respaldos manuales se guardan donde el usuario elija: telefono, carpeta local o selector de Android.")
                PrivacyBullet("La app no debe recibir ni guardar claves secretas como service_role.")
            }
        }
        item {
            FormCard(title = "Datos que puede guardar") {
                PrivacyBullet("Usuarios, recibos, lecturas internas, servicios, pagos y configuracion.")
                PrivacyBullet("Archivos PDF seleccionados para lectura de recibo; los valores detectados se muestran para revision.")
                PrivacyBullet("Estado de sincronización, revision y fecha de ultimo respaldo en la pantalla de diagnostico.")
            }
        }
        item {
            FormCard(title = "Buenas practicas") {
                PrivacyBullet("Protege los respaldos JSON con clave si los vas a guardar fuera del telefono.")
                PrivacyBullet("No compartas la clave publica junto con contrasenas ni datos personales.")
                PrivacyBullet("Antes de reemplazar datos, revisa el conteo de usuarios, recibos, lecturas y pagos.")
            }
        }
    }
}

@Composable
private fun AboutScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.medidor_original),
                        contentDescription = null,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Text(
                        "Control Eléctrico",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Versión ${appVersionName(context)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APP_CREATOR_WEBSITE)))
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Web del creador")
                    }
                }
            }
        }
        item {
            FormCard(title = "Qué hace la app") {
                PrivacyBullet("Controla recibos, lecturas internas, usuario residual, servicios compartidos y pagos pendientes.")
                PrivacyBullet("Permite respaldos JSON, CSV y JSON protegido con clave.")
                PrivacyBullet("Puede sincronizar datos con Supabase si el usuario configura su propia cuenta.")
            }
        }
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


internal fun nextUserId(nextNumber: Int): String {
    return "U" + nextNumber.toString().padStart(2, '0')
}

internal fun currentPeriod(): String = YearMonth.now().toString()

private fun appVersionName(context: Context): String {
    return runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("desconocida")
}

private suspend fun checkForGithubUpdate(context: Context, repositoryUrl: String): AppUpdateInfo? {
    val repo = githubRepoPath(repositoryUrl)
        ?: error("Ingresa una URL valida de GitHub, por ejemplo https://github.com/usuario/repositorio")
    val currentVersion = appVersionName(context)
    val release = withContext(Dispatchers.IO) {
        val connection = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Control-Electrico-Android")
        }
        try {
            val response = if (connection.responseCode in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                error("GitHub respondio ${connection.responseCode}: ${githubErrorMessage(errorBody)}")
            }
            JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    val tag = release.optString("tag_name")
    val latestVersion = tag.trim().removePrefix("v").removePrefix("V")
    if (compareVersions(latestVersion, currentVersion) <= 0) return null
    val assets = release.optJSONArray("assets").jsonObjects()
    val apkAsset = assets
        .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
        .sortedWith(
            compareByDescending<JSONObject> { it.optString("name").contains("android", ignoreCase = true) }
                .thenByDescending { it.optString("name").contains(latestVersion, ignoreCase = true) }
        )
        .firstOrNull()
        ?: error("El ultimo Release no tiene un archivo APK adjunto.")

    return AppUpdateInfo(
        tagName = tag,
        versionName = latestVersion.ifBlank { tag },
        releaseName = release.optString("name"),
        body = release.optString("body"),
        apkAssetName = apkAsset.optString("name"),
        apkDownloadUrl = apkAsset.optString("browser_download_url"),
        apkSizeBytes = apkAsset.optLong("size", 0L),
        publishedAt = release.optString("published_at")
    )
}

private suspend fun downloadAndInstallUpdate(
    context: Context,
    update: AppUpdateInfo,
    onProgress: suspend (Int) -> Unit
) {
    val apkFile = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "github_updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { file ->
            if (file.extension.equals("apk", ignoreCase = true)) file.delete()
        }
        val safeApkName = update.apkAssetName
            .removeSuffix(".apk")
            .fileNameSafe()
            .ifBlank { "control_electrico_${update.versionName.fileNameSafe()}" } + ".apk"
        val target = File(updatesDir, safeApkName)
        val connection = (URL(update.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 60000
            setRequestProperty("User-Agent", "Control-Electrico-Android")
        }
        try {
            if (connection.responseCode !in 200..299) {
                error("Descarga rechazada por GitHub (${connection.responseCode}).")
            }
            val total = connection.contentLengthLong.coerceAtLeast(update.apkSizeBytes)
            var downloaded = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            withContext(Dispatchers.Main) {
                                onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            target
        } finally {
            connection.disconnect()
        }
    }

    rememberPendingUpdateApk(context, apkFile, update.versionName)
    val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        throw IllegalStateException("No se encontro instalador de paquetes en este dispositivo.", error)
    }
}

private fun githubRepoPath(rawUrl: String): String? {
    val cleaned = rawUrl.trim()
        .removeSuffix("/")
        .removeSuffix(".git")
        .removeSuffix("/releases")
        .removeSuffix("/releases/latest")
    val match = Regex("""github\.com[:/]+([^/\s]+)/([^/\s]+)""", RegexOption.IGNORE_CASE)
        .find(cleaned)
        ?: return null
    return "${match.groupValues[1]}/${match.groupValues[2].removeSuffix(".git")}"
}

private fun normalizeGithubRepositoryUrl(rawUrl: String): String {
    if (rawUrl.isBlank()) return ""
    return githubRepoPath(rawUrl)?.let { "https://github.com/$it" } ?: rawUrl.trim()
}

private fun compareVersions(left: String, right: String): Int {
    val leftParts = versionParts(left)
    val rightParts = versionParts(right)
    val maxSize = maxOf(leftParts.size, rightParts.size, 1)
    repeat(maxSize) { index ->
        val comparison = (leftParts.getOrElse(index) { 0 }).compareTo(rightParts.getOrElse(index) { 0 })
        if (comparison != 0) return comparison
    }
    return 0
}

private fun versionParts(version: String): List<Int> {
    return Regex("""\d+""")
        .findAll(version)
        .map { it.value.toIntOrNull() ?: 0 }
        .toList()
}

private fun githubErrorMessage(raw: String): String {
    return runCatching { JSONObject(raw).optString("message") }
        .getOrDefault("")
        .ifBlank { "no se pudo leer el ultimo Release" }
}

private fun rememberPendingUpdateApk(context: Context, apkFile: File, targetVersion: String) {
    context.getSharedPreferences("control_electrico_updates", Context.MODE_PRIVATE)
        .edit()
        .putString("pending_apk_path", apkFile.absolutePath)
        .putString("pending_target_version", targetVersion)
        .apply()
}

private fun shouldCheckGithubUpdate(context: Context): Boolean {
    val prefs = context.getSharedPreferences("control_electrico_updates", Context.MODE_PRIVATE)
    val lastChecked = prefs.getLong("last_github_check_millis", 0L)
    val oneDayMillis = 24L * 60L * 60L * 1000L
    return System.currentTimeMillis() - lastChecked > oneDayMillis
}

private fun markGithubUpdateChecked(context: Context) {
    context.getSharedPreferences("control_electrico_updates", Context.MODE_PRIVATE)
        .edit()
        .putLong("last_github_check_millis", System.currentTimeMillis())
        .apply()
}

private fun cleanupInstalledUpdateIfNeeded(context: Context) {
    val prefs = context.getSharedPreferences("control_electrico_updates", Context.MODE_PRIVATE)
    val path = prefs.getString("pending_apk_path", "").orEmpty()
    val targetVersion = prefs.getString("pending_target_version", "").orEmpty()
    val updatesDir = File(context.cacheDir, "github_updates")
    if (path.isBlank() || targetVersion.isBlank()) {
        updatesDir.listFiles()?.forEach { file ->
            if (file.extension.equals("apk", ignoreCase = true) && file.lastModified() < System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L) {
                file.delete()
            }
        }
        return
    }

    if (compareVersions(appVersionName(context), targetVersion) >= 0) {
        File(path).delete()
        updatesDir.listFiles()?.forEach { file ->
            if (file.extension.equals("apk", ignoreCase = true)) file.delete()
        }
        prefs.edit().clear().apply()
    }
}

internal suspend fun writeExport(context: Context, uri: Uri, bytes: ByteArray?) {
    val message = if (bytes == null) {
        "La exportación se interrumpió. Vuelve a elegir Guardar."
    } else {
        try {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw java.io.IOException("No se pudo abrir el destino")
                stream.use { it.write(bytes) }
            }
            "Archivo guardado."
        } catch (error: java.io.IOException) {
            "No se pudo guardar el archivo: ${error.localizedMessage}"
        } catch (error: SecurityException) {
            "Sin permiso para guardar en este destino."
        }
    }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private fun String.toLocalDateOrNull(): LocalDate? {
    return runCatching { LocalDate.parse(this.trim()) }.getOrNull()
}

internal fun String.toDateMillisOrNull(): Long? {
    return toLocalDateOrNull()?.toDateMillis()
}

internal fun LocalDate.toDateMillis(): Long {
    return atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

internal fun Long.toIsoDate(): String {
    return Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate().toString()
}

internal fun String.toDoubleValue(): Double {
    return replace(",", ".").toDoubleOrNull() ?: 0.0
}

internal fun String.toNullableDoubleValue(): Double? {
    return replace(",", ".").toDoubleOrNull()
}

internal fun String.toIntValue(): Int {
    return replace(",", ".").toDoubleOrNull()?.toInt()?.coerceAtLeast(1) ?: 1
}

internal fun safeServiceShare(service: ServiceExpense): Double {
    return if (service.splitCost) {
        service.amount / service.serviceParticipantCount()
    } else {
        service.amount
    }
}

internal fun serviceShareForUser(service: ServiceExpense, userId: String): Double {
    val participantIds = service.participantUserIds.filter { it.isNotBlank() }
    if (participantIds.isEmpty()) return safeServiceShare(service)
    if (userId !in participantIds) return 0.0
    return if (service.splitCost) {
        service.amount / participantIds.size.coerceAtLeast(1)
    } else {
        service.amount
    }
}

internal fun ServiceExpense.serviceParticipantCount(): Int {
    return participantUserIds.size.takeIf { it > 0 } ?: participantCount.coerceAtLeast(1)
}

internal fun String.toParticipantIds(): List<String> {
    return split("|")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
}

internal fun selectedServiceName(selectedService: String, customServiceName: String): String {
    return if (selectedService == OTHER_SERVICE_OPTION) {
        customServiceName.trim()
    } else {
        selectedService.trim()
    }
}

internal fun matchingServiceOption(serviceName: String): String {
    return serviceOptions.firstOrNull { it.equals(serviceName, ignoreCase = true) } ?: OTHER_SERVICE_OPTION
}

internal fun serviceDisplayAmount(service: ServiceExpense, selectedUserId: String): Double {
    return if (selectedUserId == ALL_USERS_OPTION) service.amount else serviceShareForUser(service, selectedUserId)
}

internal fun ServiceExpense.summaryServiceName(): String {
    val normalized = name.lowercase(Locale.US)
    return when {
        "agua" in normalized || "sedapal" in normalized -> "Agua y alcantarillado"
        "netflix" in normalized -> "Netflix"
        "internet" in normalized -> "Internet"
        "hbo" in normalized -> "HBO Max"
        "disney" in normalized -> "Disney"
        "streaming" in normalized -> name.ifBlank { "Streaming" }
        "otro" in normalized -> "Otros"
        else -> name.ifBlank { "Otros" }
    }
}

internal fun buildConsumptionPoints(
    periods: List<String>,
    selectedUserId: String,
    users: List<ElectricUser>,
    receipts: List<MonthlyReceipt>,
    readings: List<MeterReading>,
    services: List<ServiceExpense>,
    settings: AppSettings
): List<ConsumptionPoint> {
    return periods
        .sorted()
        .mapNotNull { period ->
            val receipt = receipts.firstOrNull { it.period == period } ?: return@mapNotNull null
            val summary = ElectricCalculator.calculatePeriod(
                period = period,
                users = users,
                receipt = receipt,
                readings = readings,
                services = services,
                settings = settings
            )
            val kwh = if (selectedUserId == ALL_USERS_OPTION) {
                summary.results.sumOf { it.consumptionKwh }
            } else {
                summary.results.firstOrNull { it.userId == selectedUserId }?.consumptionKwh
                    ?: return@mapNotNull null
            }
            ConsumptionPoint(period = period, kwh = kwh)
        }
        .takeLast(12)
}

internal fun buildValidationWarnings(
    period: String,
    users: List<ElectricUser>,
    receipt: MonthlyReceipt?,
    readings: List<MeterReading>,
    services: List<ServiceExpense>,
    summary: PeriodSummary
): List<String> {
    val warnings = mutableListOf<String>()
    if (period.isBlank()) return warnings
    if (receipt == null) {
        warnings.add("Falta registrar el recibo del periodo.")
    } else {
        if (receipt.monthlyBill <= 0.0) warnings.add("El recibo del mes esta en cero.")
        if (receipt.externalKwh <= 0.0) warnings.add("El consumo exterior esta en cero.")
        val hasAnyKwhRate = receipt.priceKwhUpTo30 > 0.0 || receipt.priceKwhOver30 > 0.0
        val hasBothKwhRates = receipt.priceKwhUpTo30 > 0.0 && receipt.priceKwhOver30 > 0.0
        if (hasAnyKwhRate && !hasBothKwhRates) {
            warnings.add("Revisa las tarifas kWh: solo una tarifa tiene valor.")
        } else if (!hasAnyKwhRate) {
            warnings.add("Sin tarifas kWh por bloque: se usara precio promedio estimado.")
        }
    }

    val readingsByUser = readings.filter { it.period == period }.associateBy { it.userId }
    users.filter { it.isActiveInPeriod(period) && !it.isResidualInPeriod(period) }.forEach { user ->
        val reading = readingsByUser[user.userId]
        if (reading == null) {
            warnings.add("${user.userId} - ${user.name.ifBlank { "usuario" }} no tiene lectura en este periodo.")
        } else if (reading.previousReading != null && reading.currentReading != null && reading.currentReading < reading.previousReading) {
            warnings.add("${user.userId} tiene lectura actual menor que la anterior.")
        }
    }

    services.filter { it.period == period && it.isActive && it.amount > 0.0 }.forEach { service ->
        if (service.splitCost && service.participantUserIds.isEmpty()) {
            warnings.add("${service.name} se divide solo por cantidad; puedes elegir participantes especificos.")
        }
    }

    if (kotlin.math.abs(summary.receiptDifference) > 1.0 && summary.results.isNotEmpty()) {
        warnings.add("La diferencia entre recibo y total asignado supera S/ 1.00.")
    }
    if (summary.residualStatus.startsWith("Error")) {
        warnings.add(summary.residualStatus)
    }
    return warnings.distinct()
}


private fun buildBackupCsv(repository: ElectricRepository): String {
    return buildString {
        appendCsvRow(listOf("seccion", "campo_1", "campo_2", "campo_3", "campo_4", "campo_5", "campo_6", "campo_7", "campo_8", "campo_9", "campo_10", "campo_11", "campo_12"))
        repository.users.forEach { user ->
            appendCsvRow(
                listOf(
                    "usuario",
                    user.userId,
                    user.name,
                    user.internalMeter,
                    user.isActive,
                    user.isResidual,
                    user.periodStates.joinToString("|") { "${it.period}:${it.isActive}:${it.isResidual}" },
                    user.notes
                )
            )
        }
        repository.receipts.forEach { receipt ->
            appendCsvRow(
                listOf(
                    "recibo",
                    receipt.period,
                    receipt.externalReadingDate,
                    receipt.supplyNumber,
                    receipt.externalKwh,
                    receipt.monthlyBill,
                    receipt.priceKwhUpTo30,
                    receipt.priceKwhOver30,
                    receipt.fixedCharge,
                    receipt.maintenance,
                    receipt.publicLighting,
                    receipt.ruralElectrification,
                    receipt.notes
                )
            )
        }
        repository.readings.forEach { reading ->
            appendCsvRow(
                listOf(
                    "lectura",
                    reading.id,
                    reading.period,
                    reading.userId,
                    reading.isResidual,
                    reading.internalReadingDate,
                    reading.previousReading,
                    reading.currentReading,
                    reading.notes
                )
            )
        }
        repository.serviceExpenses.filter { it.amount > 0.0 }.forEach { service ->
            appendCsvRow(
                listOf(
                    "servicio",
                    service.id,
                    service.period,
                    service.name,
                    service.amount,
                    service.isActive,
                    service.splitCost,
                    service.participantCount,
                    service.participantUserIds.joinToString("|"),
                    service.notes
                )
            )
        }
        repository.payments.forEach { payment ->
            appendCsvRow(
                listOf(
                    "pago",
                    payment.id,
                    payment.period,
                    payment.userId,
                    payment.status.name,
                    payment.amountPaid,
                    payment.paymentDate,
                    payment.notes
                )
            )
        }
    }
}

private fun buildBackupJson(repository: ElectricRepository): String {
    return JSONObject()
        .put("format", "control_electrico_backup")
        .put("version", 3)
        .put("createdAt", LocalDateTime.now().toString())
        .put("users", JSONArray(repository.users.map { it.toBackupJson() }))
        .put("receipts", JSONArray(repository.receipts.map { it.toBackupJson() }))
        .put("readings", JSONArray(repository.readings.map { it.toBackupJson() }))
        .put("services", JSONArray(repository.serviceExpenses.filter { it.amount > 0.0 }.map { it.toBackupJson() }))
        .put("payments", JSONArray(repository.payments.map { it.toBackupJson() }))
        .put("settings", repository.settings.value.toBackupJson())
        .toString(2)
}

private fun buildBackupJsonForExport(repository: ElectricRepository, password: String): String {
    val plainJson = buildBackupJson(repository)
    return if (password.isBlank()) plainJson else encryptBackupJson(plainJson, password)
}

private fun ElectricRepository.snapshotBackupData(): BackupData {
    return BackupData(
        users = users.toList(),
        receipts = receipts.toList(),
        readings = readings.toList(),
        services = serviceExpenses.filter { it.amount > 0.0 },
        payments = payments.toList()
    )
}

private fun AppSettings.toBackupJson(): JSONObject = JSONObject()
    .put("igvRate", igvRate)
    .put("roundUpToTenth", roundUpToTenth)
    .put("supplyAlias", supplyAlias)
    .put("accountHolder", accountHolder)
    .put("monthlyReminderEnabled", monthlyReminderEnabled)
    .put("reminderDay", reminderDay)
    .put("googleSheetId", googleSheetId)
    .put("googleSheetName", googleSheetName)
    .put("googleSheetUpdatedAt", googleSheetUpdatedAt)
    .put("updateRepositoryUrl", updateRepositoryUrl)

private fun buildDiagnosticsText(
    repository: ElectricRepository,
    syncManager: SupabaseSyncManager,
    latestBackup: LocalBackupInfo?,
    versionName: String
): String {
    val syncState = syncManager.state.value
    return buildString {
        appendLine("Control Electrico - Diagnostico")
        appendLine("Version Android: $versionName")
        appendLine("Usuarios: ${repository.users.size}")
        appendLine("Recibos: ${repository.receipts.size}")
        appendLine("Lecturas: ${repository.readings.size}")
        appendLine("Servicios con monto: ${repository.serviceExpenses.count { it.amount > 0.0 }}")
        appendLine("Pagos: ${repository.payments.size}")
        appendLine("Ultimo periodo con recibo: ${repository.receipts.firstOrNull()?.period ?: "Sin recibos"}")
        appendLine("Ultimo respaldo local: ${latestBackup?.let { "${it.name} - ${it.lastModifiedMillis.fileDateTime()}" } ?: "Sin respaldos"}")
        appendLine("Supabase configurado: ${if (syncManager.isConfigured()) "Si" else "No"}")
        appendLine("Cuenta conectada: ${if (syncManager.isSignedIn()) "Si" else "No"}")
        appendLine("Estado sincronizacion: ${syncStatusTitle(syncManager)}")
        appendLine("Mensaje sincronizacion: ${syncState.message}")
        appendLine("Progreso: ${syncState.progress}%")
        appendLine("Revision nube: ${syncManager.revision.value}")
        appendLine("Ultima sincronizacion: ${syncManager.lastSyncedAt.value.ifBlank { "Aun no realizada" }}")
        appendLine("Cambios pendientes: ${if (syncManager.hasPendingChanges()) "Si" else "No"}")
        if (syncState.error.isNotBlank()) appendLine("Error: ${syncState.error}")
    }
}

private fun parseBackupContent(raw: String, password: String = ""): BackupData {
    val trimmed = raw.trimStart()
    if (!trimmed.startsWith("{")) return parseBackupCsv(raw)
    val root = JSONObject(trimmed)
    return if (root.optString("format") == "control_electrico_encrypted_backup") {
        if (password.isBlank()) error("respaldo protegido: escribe la clave antes de importar")
        parseBackupJson(decryptBackupJson(root, password))
    } else {
        parseBackupJson(trimmed)
    }
}

private fun encryptBackupJson(plainJson: String, password: String): String {
    val salt = ByteArray(16)
    val iv = ByteArray(12)
    SecureRandom().nextBytes(salt)
    SecureRandom().nextBytes(iv)
    val secretKey = backupSecretKey(password, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
    return JSONObject()
        .put("format", "control_electrico_encrypted_backup")
        .put("version", 1)
        .put("createdAt", LocalDateTime.now().toString())
        .put("salt", salt.base64())
        .put("iv", iv.base64())
        .put("payload", encrypted.base64())
        .toString(2)
}

private fun decryptBackupJson(root: JSONObject, password: String): String {
    val salt = root.optString("salt").fromBase64()
    val iv = root.optString("iv").fromBase64()
    val payload = root.optString("payload").fromBase64()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, backupSecretKey(password, salt), GCMParameterSpec(128, iv))
    return cipher.doFinal(payload).toString(Charsets.UTF_8)
}

private fun backupSecretKey(password: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
    val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(spec)
        .encoded
    return SecretKeySpec(keyBytes, "AES")
}

private fun ByteArray.base64(): String = Base64.encodeToString(this, Base64.NO_WRAP)

private fun String.fromBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

private fun parseBackupJson(raw: String): BackupData {
    val root = JSONObject(raw)
    val users = root.optJSONArray("users").jsonObjects().map { item ->
        ElectricUser(
            userId = item.optString("userId"),
            name = item.optString("name"),
            internalMeter = item.optString("internalMeter"),
            isActive = item.optBoolean("isActive", true),
            isResidual = item.optBoolean("isResidual", false),
            periodStates = item.optJSONArray("periodStates").jsonObjects().map { state ->
                UserPeriodState(
                    period = state.optString("period"),
                    isActive = state.optBoolean("isActive", true),
                    isResidual = state.optBoolean("isResidual", false)
                )
            },
            notes = item.optString("notes")
        )
    }
    val receipts = root.optJSONArray("receipts").jsonObjects().map { item ->
        MonthlyReceipt(
            period = item.optString("period"),
            externalReadingDate = item.optString("externalReadingDate"),
            supplyNumber = item.optString("supplyNumber"),
            externalKwh = item.optDouble("externalKwh", 0.0),
            monthlyBill = item.optDouble("monthlyBill", 0.0),
            priceKwhUpTo30 = item.optDouble("priceKwhUpTo30", 0.0),
            priceKwhOver30 = item.optDouble("priceKwhOver30", 0.0),
            fixedCharge = item.optDouble("fixedCharge", 0.0),
            maintenance = item.optDouble("maintenance", 0.0),
            publicLighting = item.optDouble("publicLighting", 0.0),
            ruralElectrification = item.optDouble("ruralElectrification", 0.0),
            notes = item.optString("notes")
        )
    }
    val readings = root.optJSONArray("readings").jsonObjects().map { item ->
        MeterReading(
            id = item.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            period = item.optString("period"),
            userId = item.optString("userId"),
            isResidual = item.optBoolean("isResidual", false),
            internalReadingDate = item.optString("internalReadingDate"),
            previousReading = item.optionalDouble("previousReading"),
            currentReading = item.optionalDouble("currentReading"),
            notes = item.optString("notes")
        )
    }
    val services = root.optJSONArray("services").jsonObjects().map { item ->
        ServiceExpense(
            id = item.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            period = item.optString("period"),
            name = item.optString("name"),
            amount = item.optDouble("amount", 0.0),
            isActive = item.optBoolean("isActive", true),
            splitCost = item.optBoolean("splitCost", true),
            participantCount = item.optInt("participantCount", 1).coerceAtLeast(1),
            participantUserIds = item.optJSONArray("participantUserIds").jsonStrings(),
            notes = item.optString("notes")
        )
    }
    val payments = root.optJSONArray("payments").jsonObjects().mapNotNull { item ->
        val period = item.optString("period")
        val userId = item.optString("userId")
        if (period.isBlank() || userId.isBlank()) return@mapNotNull null
        UserPayment(
            id = item.optString("id").ifBlank { "$period|$userId" },
            period = period,
            userId = userId,
            status = item.optString("status").toPaymentStatus(),
            amountPaid = item.optDouble("amountPaid", 0.0).coerceAtLeast(0.0),
            paymentDate = item.optString("paymentDate"),
            notes = item.optString("notes")
        )
    }

    if (
        users.isEmpty() &&
        receipts.isEmpty() &&
        readings.isEmpty() &&
        services.isEmpty() &&
        payments.isEmpty()
    ) {
        error("archivo JSON sin datos reconocibles")
    }
    return BackupData(users, receipts, readings, services, payments)
}

private fun ElectricUser.toBackupJson(): JSONObject = JSONObject()
    .put("userId", userId)
    .put("name", name)
    .put("internalMeter", internalMeter)
    .put("isActive", isActive)
    .put("isResidual", isResidual)
    .put("periodStates", JSONArray(periodStates.map { it.toBackupJson() }))
    .put("notes", notes)

private fun UserPeriodState.toBackupJson(): JSONObject = JSONObject()
    .put("period", period)
    .put("isActive", isActive)
    .put("isResidual", isResidual)

private fun MonthlyReceipt.toBackupJson(): JSONObject = JSONObject()
    .put("period", period)
    .put("externalReadingDate", externalReadingDate)
    .put("supplyNumber", supplyNumber)
    .put("externalKwh", externalKwh)
    .put("monthlyBill", monthlyBill)
    .put("priceKwhUpTo30", priceKwhUpTo30)
    .put("priceKwhOver30", priceKwhOver30)
    .put("fixedCharge", fixedCharge)
    .put("maintenance", maintenance)
    .put("publicLighting", publicLighting)
    .put("ruralElectrification", ruralElectrification)
    .put("notes", notes)

private fun MeterReading.toBackupJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("period", period)
    .put("userId", userId)
    .put("isResidual", isResidual)
    .put("internalReadingDate", internalReadingDate)
    .put("previousReading", previousReading ?: JSONObject.NULL)
    .put("currentReading", currentReading ?: JSONObject.NULL)
    .put("notes", notes)

private fun ServiceExpense.toBackupJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("period", period)
    .put("name", name)
    .put("amount", amount)
    .put("isActive", isActive)
    .put("splitCost", splitCost)
    .put("participantCount", participantCount)
    .put("participantUserIds", JSONArray(participantUserIds))
    .put("notes", notes)

private fun UserPayment.toBackupJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("period", period)
    .put("userId", userId)
    .put("status", status.name)
    .put("amountPaid", amountPaid)
    .put("paymentDate", paymentDate)
    .put("notes", notes)

private fun saveAutomaticBackupBeforeImport(context: Context, repository: ElectricRepository): File? {
    return runCatching {
        saveLocalBackup(
            context = context,
            fileName = "auto_antes_importar_${backupTimestamp()}.json",
            content = buildBackupJson(repository)
        )
    }.getOrNull()
}

private fun saveLocalBackup(context: Context, fileName: String, content: String): File {
    val directory = backupDirectory(context)
    val file = File(directory, fileName)
    file.writeText(content, Charsets.UTF_8)
    return file
}

private fun listLocalBackups(context: Context): List<LocalBackupInfo> {
    return backupDirectory(context)
        .listFiles()
        .orEmpty()
        .filter { it.isFile && (it.extension.equals("json", true) || it.extension.equals("csv", true)) }
        .sortedByDescending { it.lastModified() }
        .map {
            LocalBackupInfo(
                name = it.name,
                path = it.absolutePath,
                sizeBytes = it.length(),
                lastModifiedMillis = it.lastModified()
            )
        }
}

private fun backupDirectory(context: Context): File {
    val directory = context.getExternalFilesDir("backups") ?: File(context.filesDir, "backups")
    if (!directory.exists()) directory.mkdirs()
    return directory
}

private fun backupFileStem(): String = "ControlElectrico_${backupTimestamp()}"

private fun backupTimestamp(): String {
    return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.US))
}

private fun JSONArray?.jsonObjects(): List<JSONObject> {
    if (this == null) return emptyList()
    return List(length()) { index -> optJSONObject(index) }
        .filterNotNull()
}

private fun JSONArray?.jsonStrings(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { index -> optString(index) }
        .filter { it.isNotBlank() }
}

private fun JSONObject.optionalDouble(key: String): Double? {
    return if (!has(key) || isNull(key)) null else optDouble(key)
}

private fun BackupData.latestPeriod(): String {
    return (
        receipts.map { it.period } +
            readings.map { it.period } +
            services.map { it.period } +
            payments.map { it.period }
        )
        .filter { it.isNotBlank() }
        .maxOrNull()
        .orEmpty()
}

private fun Long.fileSize(): String {
    return when {
        this >= 1_048_576L -> "${String.format(Locale.US, "%.1f", this / 1_048_576.0)} MB"
        this >= 1024L -> "${String.format(Locale.US, "%.1f", this / 1024.0)} KB"
        else -> "$this B"
    }
}

private fun Long.fileDateTime(): String {
    return LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US))
}

private fun scheduleMonthlyReminder(context: Context, dayOfMonth: Int) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderReceiver::class.java)
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        801,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val calendar = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
        set(java.util.Calendar.HOUR_OF_DAY, 19)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) {
            add(java.util.Calendar.MONTH, 1)
        }
    }
    alarmManager.setInexactRepeating(
        AlarmManager.RTC_WAKEUP,
        calendar.timeInMillis,
        AlarmManager.INTERVAL_DAY * 30,
        pendingIntent
    )
}

private fun cancelMonthlyReminder(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        801,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    alarmManager.cancel(pendingIntent)
}

private fun parseBackupCsv(raw: String): BackupData {
    val users = mutableListOf<ElectricUser>()
    val receipts = mutableListOf<MonthlyReceipt>()
    val readings = mutableListOf<MeterReading>()
    val services = mutableListOf<ServiceExpense>()
    val payments = mutableListOf<UserPayment>()

    parseCsvRows(raw)
        .filter { row -> row.any { it.isNotBlank() } }
        .forEach { row ->
            when (row.valueAt(0).lowercase(Locale.US)) {
                "usuario" -> {
                    val userId = row.valueAt(1).trim()
                    if (userId.isNotBlank()) {
                        users.add(
                            ElectricUser(
                                userId = userId,
                                name = row.valueAt(2).trim(),
                                internalMeter = row.valueAt(3).trim(),
                                isActive = row.valueAt(4).toBooleanValue(true),
                                isResidual = row.valueAt(5).toBooleanValue(false),
                                periodStates = parseUserPeriodStates(row.valueAt(6)),
                                notes = row.valueAt(7).trim()
                            )
                        )
                    }
                }

                "recibo" -> {
                    val period = row.valueAt(1).trim()
                    if (period.isNotBlank()) {
                        receipts.add(
                            MonthlyReceipt(
                                period = period,
                                externalReadingDate = row.valueAt(2).trim(),
                                supplyNumber = row.valueAt(3).trim(),
                                externalKwh = row.valueAt(4).toDoubleValue(),
                                monthlyBill = row.valueAt(5).toDoubleValue(),
                                priceKwhUpTo30 = row.valueAt(6).toDoubleValue(),
                                priceKwhOver30 = row.valueAt(7).toDoubleValue(),
                                fixedCharge = row.valueAt(8).toDoubleValue(),
                                maintenance = row.valueAt(9).toDoubleValue(),
                                publicLighting = row.valueAt(10).toDoubleValue(),
                                ruralElectrification = row.valueAt(11).toDoubleValue(),
                                notes = row.valueAt(12).trim()
                            )
                        )
                    }
                }

                "lectura" -> {
                    val period = row.valueAt(2).trim()
                    val userId = row.valueAt(3).trim()
                    if (period.isNotBlank() && userId.isNotBlank()) {
                        readings.add(
                            MeterReading(
                                id = row.valueAt(1).ifBlank { java.util.UUID.randomUUID().toString() },
                                period = period,
                                userId = userId,
                                isResidual = row.valueAt(4).toBooleanValue(false),
                                internalReadingDate = row.valueAt(5).trim(),
                                previousReading = row.valueAt(6).toNullableDoubleValue(),
                                currentReading = row.valueAt(7).toNullableDoubleValue(),
                                notes = row.valueAt(8).trim()
                            )
                        )
                    }
                }

                "servicio" -> {
                    val period = row.valueAt(2).trim()
                    val name = row.valueAt(3).trim()
                    val amount = row.valueAt(4).toDoubleValue()
                    if (period.isNotBlank() && name.isNotBlank() && amount > 0.0) {
                        val hasParticipantColumn = row.size > 9
                        services.add(
                            ServiceExpense(
                                id = row.valueAt(1).ifBlank { java.util.UUID.randomUUID().toString() },
                                period = period,
                                name = name,
                                amount = amount,
                                isActive = row.valueAt(5).toBooleanValue(true),
                                splitCost = row.valueAt(6).toBooleanValue(true),
                                participantCount = row.valueAt(7).toIntValue(),
                                participantUserIds = if (hasParticipantColumn) row.valueAt(8).toParticipantIds() else emptyList(),
                                notes = row.valueAt(if (hasParticipantColumn) 9 else 8).trim()
                            )
                        )
                    }
                }

                "pago" -> {
                    val period = row.valueAt(2).trim()
                    val userId = row.valueAt(3).trim()
                    if (period.isNotBlank() && userId.isNotBlank()) {
                        payments.add(
                            UserPayment(
                                id = row.valueAt(1).ifBlank { "$period|$userId" },
                                period = period,
                                userId = userId,
                                status = row.valueAt(4).toPaymentStatus(),
                                amountPaid = row.valueAt(5).toDoubleValue().coerceAtLeast(0.0),
                                paymentDate = row.valueAt(6).trim(),
                                notes = row.valueAt(7).trim()
                            )
                        )
                    }
                }
            }
        }

    if (
        users.isEmpty() &&
        receipts.isEmpty() &&
        readings.isEmpty() &&
        services.isEmpty() &&
        payments.isEmpty()
    ) {
        error("archivo sin datos reconocibles")
    }
    return BackupData(users, receipts, readings, services, payments)
}

private fun parseCsvRows(raw: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentCell = StringBuilder()
    var inQuotes = false
    var index = 0

    fun finishCell() {
        currentRow.add(currentCell.toString())
        currentCell.clear()
    }

    fun finishRow() {
        finishCell()
        rows.add(currentRow.toList())
        currentRow.clear()
    }

    while (index < raw.length) {
        val char = raw[index]
        when {
            char == '"' && inQuotes && index + 1 < raw.length && raw[index + 1] == '"' -> {
                currentCell.append('"')
                index++
            }

            char == '"' -> inQuotes = !inQuotes
            char == ',' && !inQuotes -> finishCell()
            char == '\n' && !inQuotes -> finishRow()
            char == '\r' -> Unit
            else -> currentCell.append(char)
        }
        index++
    }

    if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
        finishRow()
    }
    return rows
}

private fun parseUserPeriodStates(raw: String): List<UserPeriodState> {
    return raw.split("|")
        .filter { it.isNotBlank() }
        .mapNotNull { token ->
            val parts = token.split(":")
            if (parts.size < 3) return@mapNotNull null
            UserPeriodState(
                period = parts[0],
                isActive = parts[1].toBooleanValue(true),
                isResidual = parts[2].toBooleanValue(false)
            )
        }
}

private fun List<String>.valueAt(index: Int): String {
    return getOrNull(index).orEmpty()
}

private fun String.toBooleanValue(default: Boolean): Boolean {
    return when (trim().lowercase(Locale.US)) {
        "true", "1", "si", "sí", "yes" -> true
        "false", "0", "no" -> false
        else -> default
    }
}

private fun String.toPaymentStatus(): PaymentStatus {
    return when (trim().uppercase(Locale.US)) {
        "PAID", "PAGADO", "PAGADO TOTAL" -> PaymentStatus.PAID
        "PARTIAL", "PARCIAL", "PAGO PARCIAL" -> PaymentStatus.PARTIAL
        else -> PaymentStatus.UNPAID
    }
}

private fun StringBuilder.appendCsvRow(values: List<Any?>) {
    appendLine(values.joinToString(",") { csvCell(it?.toString().orEmpty()) })
}

private fun csvCell(value: String): String {
    return "\"${value.replace("\"", "\"\"")}\""
}

internal fun String.fileNameSafe(): String {
    return lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_-]+"), "_")
        .trim('_')
        .ifBlank { "resumen" }
}

internal fun Double.money(): String = "S/ ${String.format(Locale.US, "%.2f", this)}"

internal fun PaymentBalance.outstandingAmount(): Double {
    return remainingBalance
}

internal fun PaymentStatus?.displayName(): String {
    return when (this) {
        PaymentStatus.PAID -> "Pagado total"
        PaymentStatus.PARTIAL -> "Pago parcial"
        PaymentStatus.UNPAID -> "No pagado"
        null -> "Sin registrar"
    }
}

internal fun Double.moneySigned(): String {
    val prefix = if (this >= 0.0) "+" else "-"
    return "$prefix S/ ${String.format(Locale.US, "%.2f", kotlin.math.abs(this))}"
}

internal fun Double.kwh(): String = "${String.format(Locale.US, "%.2f", this)} kWh"

internal fun Double.kwhSigned(): String {
    val prefix = if (this >= 0.0) "+" else "-"
    return "$prefix ${String.format(Locale.US, "%.2f", kotlin.math.abs(this))} kWh"
}

internal fun Double.decimal(): String = String.format(Locale.US, "%.4f", this)

internal fun Double.input(): String {
    return if (this % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", this)
    } else {
        String.format(Locale.US, "%.4f", this).trimEnd('0').trimEnd('.')
    }
}
