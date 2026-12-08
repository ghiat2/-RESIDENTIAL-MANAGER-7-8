package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.CloudUiState
import com.example.ui.AppUiState
import com.example.ui.CloudViewModel
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.ShareExportUtils
import kotlinx.coroutines.launch

@Composable
fun SettingsAndAdminScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    cloudViewModel: CloudViewModel? = null,
    userDisplayName: String = "",
    userEmail: String = "",
    isCloudAdmin: Boolean = false,
    onOpenAdminCodeDialog: () -> Unit,
    onOpenRequestAdminDialog: () -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = state.prefs.isAdminUnlocked || isCloudAdmin

    val isSyncing by (cloudViewModel?.isSyncing?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val snapshotState by (cloudViewModel?.latestSnapshot?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<CloudUiState<com.example.data.remote.CloudBackupSnapshot?>>(CloudUiState.Success(null)) })
    val cloudRequestsState by (cloudViewModel?.cloudUpgradeRequests?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<CloudUiState<List<com.example.data.remote.CloudUpgradeRequest>>>(CloudUiState.Success(emptyList())) })

    var showChangeCodeDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (content != null) {
                    pendingRestoreJson = content
                }
            } catch (_: Exception) {
                statusNotice = "تعذر قراءة الملف"
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (statusNotice != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PrimaryBlue.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusNotice ?: "",
                        color = PrimaryBlue,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Google Account & Cloud Sync
        if (cloudViewModel != null) {
            item {
                SettingsCard(title = "الحساب والمزامنة السحابية") {
                    Text(
                        text = userDisplayName.ifBlank { "Google Account" },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isCloudAdmin) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SuccessGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "حساب مسؤول موثق سحابياً",
                                color = SuccessGreen,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = !isSyncing,
                            onClick = {
                                scope.launch {
                                    val json = viewModel.exportBackupJson()
                                    cloudViewModel.syncSnapshotToCloud(
                                        buildingsCount = state.metrics.buildingsCount,
                                        residentsCount = state.metrics.residentsCount,
                                        contributionsCount = state.contributions.size,
                                        payloadJson = json
                                    ) { ok ->
                                        if (ok) {
                                            viewModel.markSyncedLocally()
                                            statusNotice = "تمت مزامنة النسخة السحابية بنجاح"
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sync_cloud_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PureWhite, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("مزامنة الآن")
                        }

                        val cloudSnap = (snapshotState as? CloudUiState.Success)?.data
                        OutlinedButton(
                            enabled = cloudSnap != null,
                            onClick = {
                                if (cloudSnap != null) {
                                    pendingRestoreJson = cloudSnap.payloadJson
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_cloud_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("استعادة سحابية")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تسجيل الخروج • Sign Out")
                    }
                }
            }
        }

        // Language & Appearance
        item {
            SettingsCard(title = strings.language) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.prefs.language == "ar",
                        onClick = { viewModel.setLanguage("ar") },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier.testTag("lang_ar_chip")
                    )
                    FilterChip(
                        selected = state.prefs.language == "en",
                        onClick = { viewModel.setLanguage("en") },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(strings.themeMode, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("light" to strings.light, "dark" to strings.dark, "system" to strings.system).forEach { (key, label) ->
                        FilterChip(
                            selected = state.prefs.themeMode == key,
                            onClick = { viewModel.setThemeMode(key) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(strings.accentColor, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("blue" to "#1267D5", "navy" to "#102D49", "red" to "#E53945").forEach { (key, label) ->
                        FilterChip(
                            selected = state.prefs.accentPreset == key,
                            onClick = { viewModel.setAccentPreset(key) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Active Resident Profile & Notifications
        item {
            SettingsCard(title = strings.residentModeActive) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("تفعيل الإشعارات المحلية", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.prefs.notificationsEnabled,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                }
                if (state.residents.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("ربط الجهاز بحساب ساكن:", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = state.prefs.activeResidentId == null,
                            onClick = { viewModel.setActiveResidentId(null) },
                            label = { Text("غير محدد") }
                        )
                        state.residents.forEach { r ->
                            FilterChip(
                                selected = state.prefs.activeResidentId == r.id,
                                onClick = { viewModel.setActiveResidentId(r.id) },
                                label = { Text(r.fullName) }
                            )
                        }
                    }
                }
            }
        }

        // Admin Access Control (Completely Separate Buttons)
        item {
            SettingsCard(title = if (isAdmin) strings.adminModeActive else strings.residentModeActive) {
                if (state.prefs.isAdminUnlocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showChangeCodeDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("change_admin_code_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.changeAdminCode)
                        }
                        OutlinedButton(
                            onClick = { viewModel.lockAdminMode() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exitAdminBtn)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenAdminCodeDialog,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.adminUnlockBtn)
                        }
                        OutlinedButton(
                            onClick = onOpenRequestAdminDialog,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.residentRequestAdminBtn)
                        }
                    }
                }
            }
        }

        // Cloud & Local Admin Upgrade Requests Review (Admin only)
        if (isAdmin) {
            val cloudReqs = (cloudRequestsState as? CloudUiState.Success)?.data ?: emptyList()
            if (cloudReqs.isNotEmpty() && cloudViewModel != null) {
                item {
                    Text("${strings.upgradeRequests} (Cloud)", style = MaterialTheme.typography.titleLarge)
                }
                items(cloudReqs, key = { "cloud_${it.id}" }) { req ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${req.residentName} • ${req.phone}", style = MaterialTheme.typography.titleMedium)
                            Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                            Text("الحالة: ${req.status}", style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                            if (isCloudAdmin) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (req.status == "pending") {
                                        Button(onClick = { cloudViewModel.reviewCloudUpgradeRequest(req.id, req.userId, true) }) {
                                            Text(strings.approve)
                                        }
                                        OutlinedButton(onClick = { cloudViewModel.reviewCloudUpgradeRequest(req.id, req.userId, false) }) {
                                            Text(strings.reject)
                                        }
                                    } else if (req.status == "approved") {
                                        OutlinedButton(
                                            onClick = { cloudViewModel.revokeCloudUpgradeRequest(req.id, req.userId) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed)
                                        ) {
                                            Text(strings.revoke)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(strings.upgradeRequests, style = MaterialTheme.typography.titleLarge)
            }
            if (state.upgradeRequests.isEmpty()) {
                item { EmptyStateBox(strings.emptyListTip) }
            } else {
                items(state.upgradeRequests, key = { it.id }) { req ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${req.residentName} • ${req.phone}", style = MaterialTheme.typography.titleMedium)
                            Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                            Text("الحالة: ${req.status}", style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (req.status == "pending") {
                                    Button(onClick = { viewModel.reviewUpgradeRequest(req, true) }) {
                                        Text(strings.approve)
                                    }
                                    OutlinedButton(onClick = { viewModel.reviewUpgradeRequest(req, false) }) {
                                        Text(strings.reject)
                                    }
                                } else if (req.status == "approved") {
                                    OutlinedButton(
                                        onClick = { viewModel.revokeUpgradeRequest(req) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed)
                                    ) {
                                        Text(strings.revoke)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Backup & Restore + Sync Queue
        item {
            SettingsCard(title = "${strings.backupExport} & ${strings.backupRestore}") {
                Text(
                    text = "سجل المزامنة المعلقة محلياً: ${state.syncQueue.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            scope.launch {
                                val json = viewModel.exportBackupJson()
                                ShareExportUtils.shareFileContent(
                                    context,
                                    "residential_manager_backup.json",
                                    "application/json",
                                    json
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.backupExport)
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_backup_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.backupRestore)
                    }
                }
                if (isAdmin && state.residents.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val header = "FullName,Phone,Building,Floor,Apartment,ShareAllowed\n"
                            val rows = state.residents.joinToString("\n") { r ->
                                val apt = state.apartments.firstOrNull { it.id == r.apartmentId }
                                val fl = state.floors.firstOrNull { it.id == apt?.floorId }
                                val bld = state.buildings.firstOrNull { it.id == fl?.buildingId }
                                "\"${r.fullName}\",\"${r.phone}\",\"${bld?.name ?: ""}\",\"${fl?.name ?: ""}\",\"${apt?.number ?: ""}\",${r.allowCardShare}"
                            }
                            ShareExportUtils.shareFileContent(context, "residents.csv", "text/csv", header + rows)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_residents_button")
                    ) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصدير السكان (CSV)")
                    }
                }
            }
        }

        // App Info & Developer Credit
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NavyDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.appVersion, color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    Text("${strings.developerLabel}: ${strings.developerName}", color = PureWhite.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (showChangeCodeDialog) {
        ChangeAdminCodeDialog(
            onDismiss = { showChangeCodeDialog = false },
            onSubmit = { currentCode, newCode ->
                viewModel.changeAdminCode(currentCode, newCode) { ok ->
                    statusNotice = if (ok) "تم تغيير كود المسؤول بنجاح" else strings.wrongAdminCode
                    if (ok) showChangeCodeDialog = false
                }
            }
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text(strings.backupRestore) },
            text = { Text("سيتم استبدال البيانات الحالية ببيانات النسخة الاحتياطية بعد التحقق من سلامتها. هل أنت متأكد؟") },
            confirmButton = {
                Button(onClick = {
                    val json = pendingRestoreJson ?: return@Button
                    pendingRestoreJson = null
                    scope.launch {
                        val ok = viewModel.restoreBackupJson(json)
                        statusNotice = if (ok) "تمت استعادة البيانات بنجاح" else "ملف النسخة الاحتياطية غير صالح"
                    }
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreJson = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ChangeAdminCodeDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    val strings = LocalStrings.current
    var currentCode by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.changeAdminCode) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentCode,
                    onValueChange = { currentCode = it },
                    label = { Text("الكود الحالي") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newCode,
                    onValueChange = { newCode = it },
                    label = { Text("الكود الجديد (4 أحرف/أرقام على الأقل)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = currentCode.isNotBlank() && newCode.trim().length >= 4,
                onClick = { onSubmit(currentCode, newCode) }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
