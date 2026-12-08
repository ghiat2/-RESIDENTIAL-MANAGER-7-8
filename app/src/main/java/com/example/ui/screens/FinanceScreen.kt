package com.example.ui.screens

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
import androidx.compose.ui.unit.dp
import com.example.data.local.ContributionEntity
import com.example.ui.AppUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.ShareExportUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FinanceScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val isAdmin = state.prefs.isAdminUnlocked

    var activeTab by remember { mutableStateOf(0) } // 0: List, 1: Reports, 2: Defaulters
    var statusFilter by remember { mutableStateOf("all") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ContributionEntity?>(null) }

    val visibleContributions = remember(state.contributions, isAdmin, state.prefs.activeResidentId, statusFilter) {
        val base = if (isAdmin) state.contributions
        else state.contributions.filter { it.residentId == state.prefs.activeResidentId }
        if (statusFilter == "all") base else base.filter { it.status == statusFilter }
    }

    val totalDue = visibleContributions.sumOf { it.amountDue }
    val totalPaid = visibleContributions.sumOf { it.amountPaid }
    val totalRemaining = (totalDue - totalPaid).coerceAtLeast(0.0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Summary Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = NavyDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(strings.totalContributions, color = PureWhite.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                        Text("${String.format(Locale.US, "%.0f", totalDue)} ${strings.currency}", color = PureWhite, style = MaterialTheme.typography.titleLarge)
                    }
                    Column {
                        Text(strings.collectedAmount, color = PureWhite.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                        Text("${String.format(Locale.US, "%.0f", totalPaid)} ${strings.currency}", color = SuccessGreen, style = MaterialTheme.typography.titleLarge)
                    }
                    Column {
                        Text(strings.remainingAmount, color = PureWhite.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                        Text("${String.format(Locale.US, "%.0f", totalRemaining)} ${strings.currency}", color = CrimsonRed, style = MaterialTheme.typography.titleLarge)
                    }
                }

                if (isAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_contribution_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تسجيل مساهمة")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = buildCsv(state)
                                ShareExportUtils.shareFileContent(context, "contributions.csv", "text/csv", csv)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportCsv)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val html = buildHtmlReport(state, totalDue, totalPaid, totalRemaining)
                            ShareExportUtils.printHtmlAsPdf(context, "ResidentialManager_Report", html)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printPdf)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isAdmin) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text(strings.finance) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text(strings.reports) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text(strings.defaulters) })
            }
            Spacer(Modifier.height(10.dp))
        }

        when (if (isAdmin) activeTab else 0) {
            0 -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        "all" to strings.all,
                        "paid" to strings.paid,
                        "partial" to strings.partial,
                        "remaining" to strings.remaining,
                        "overdue" to strings.overdue
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (visibleContributions.isEmpty()) {
                    EmptyStateBox(if (isAdmin) strings.emptyListTip else strings.privacyNotice)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(visibleContributions, key = { it.id }) { c ->
                            val res = state.residents.firstOrNull { it.id == c.residentId }
                            val apt = state.apartments.firstOrNull { it.id == res?.apartmentId }
                            val floor = state.floors.firstOrNull { it.id == apt?.floorId }
                            val bld = state.buildings.firstOrNull { it.id == floor?.buildingId }
                            val statusColor = when (c.status) {
                                "paid" -> SuccessGreen
                                "partial" -> WarningAmber
                                "overdue" -> CrimsonRed
                                else -> NeutralSlate
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(res?.fullName ?: "-", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${bld?.name ?: "-"} • ${floor?.name ?: "-"} • ${strings.apartments} ${apt?.number ?: "-"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${c.amountPaid} / ${c.amountDue} ${strings.currency} • ${c.paymentDate}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = statusColor
                                        )
                                        if (c.note.isNotBlank()) {
                                            Text(c.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (isAdmin) {
                                        Row {
                                            IconButton(onClick = { editingItem = c }) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                                            }
                                            IconButton(onClick = { viewModel.deleteContribution(c) }) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Reports by Group, Building, Floor, and Resident
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Text(strings.groupsCount, style = MaterialTheme.typography.titleMedium, color = PrimaryBlue)
                    }
                    items(state.groups.filter { it.code == "7" || it.code == "8" }, key = { it.id }) { grp ->
                        val grpBuildings = state.buildings.filter { it.groupId == grp.id }.map { it.id }.toSet()
                        val grpFloors = state.floors.filter { it.buildingId in grpBuildings }.map { it.id }.toSet()
                        val grpApts = state.apartments.filter { it.floorId in grpFloors }.map { it.id }.toSet()
                        val grpResidents = state.residents.filter { it.apartmentId in grpApts }.map { it.id }.toSet()
                        val grpContribs = state.contributions.filter { it.residentId in grpResidents }
                        val due = grpContribs.sumOf { it.amountDue }
                        val paid = grpContribs.sumOf { it.amountPaid }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(grp.nameAr, style = MaterialTheme.typography.titleMedium)
                                Text("${strings.collectedAmount}: $paid / $due ${strings.currency}", color = PrimaryBlue)
                            }
                        }
                    }

                    item {
                        Text(strings.buildings, style = MaterialTheme.typography.titleMedium, color = PrimaryBlue)
                    }
                    items(state.buildings, key = { "b_${it.id}" }) { b ->
                        val bFloors = state.floors.filter { it.buildingId == b.id }.map { it.id }.toSet()
                        val bApts = state.apartments.filter { it.floorId in bFloors }.map { it.id }.toSet()
                        val bRes = state.residents.filter { it.apartmentId in bApts }.map { it.id }.toSet()
                        val bContribs = state.contributions.filter { it.residentId in bRes }
                        val due = bContribs.sumOf { it.amountDue }
                        val paid = bContribs.sumOf { it.amountPaid }

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium)
                                Text("$paid / $due ${strings.currency}")
                            }
                        }
                    }

                    item {
                        Text(strings.floors, style = MaterialTheme.typography.titleMedium, color = PrimaryBlue)
                    }
                    items(state.floors, key = { "f_${it.id}" }) { f ->
                        val bName = state.buildings.firstOrNull { it.id == f.buildingId }?.name ?: ""
                        val fApts = state.apartments.filter { it.floorId == f.id }.map { it.id }.toSet()
                        val fRes = state.residents.filter { it.apartmentId in fApts }.map { it.id }.toSet()
                        val fContribs = state.contributions.filter { it.residentId in fRes }
                        val due = fContribs.sumOf { it.amountDue }
                        val paid = fContribs.sumOf { it.amountPaid }

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text("$bName • ${f.name}", style = MaterialTheme.typography.bodyLarge)
                                Text("$paid / $due ${strings.currency}")
                            }
                        }
                    }

                    item {
                        Text(strings.residentsCount, style = MaterialTheme.typography.titleMedium, color = PrimaryBlue)
                    }
                    items(state.residents, key = { "r_${it.id}" }) { r ->
                        val rContribs = state.contributions.filter { it.residentId == r.id }
                        val due = rContribs.sumOf { it.amountDue }
                        val paid = rContribs.sumOf { it.amountPaid }

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(r.fullName, style = MaterialTheme.typography.bodyLarge)
                                Text("$paid / $due ${strings.currency}")
                            }
                        }
                    }
                }
            }

            2 -> {
                // Defaulters List
                val defaulters = state.residents.mapNotNull { r ->
                    val rem = state.contributions.filter { it.residentId == r.id }
                        .sumOf { (it.amountDue - it.amountPaid).coerceAtLeast(0.0) }
                    if (rem > 0.0) r to rem else null
                }.sortedByDescending { it.second }

                if (defaulters.isEmpty()) {
                    EmptyStateBox(strings.emptyListTip)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(defaulters, key = { it.first.id }) { (res, rem) ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, CrimsonRed.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Column {
                                        Text(res.fullName, style = MaterialTheme.typography.titleMedium)
                                        Text(res.phone, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(
                                        text = "$rem ${strings.currency}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrimsonRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingItem != null) {
        ContributionFormDialog(
            state = state,
            initial = editingItem,
            onDismiss = { showAddDialog = false; editingItem = null },
            onConfirm = { resId, due, paid, date, status, note ->
                viewModel.upsertContribution(editingItem?.id, resId, due, paid, date, status, note)
                showAddDialog = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun ContributionFormDialog(
    state: AppUiState,
    initial: ContributionEntity?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Double, Double, String, String, String) -> Unit
) {
    val strings = LocalStrings.current
    var selectedResidentId by remember { mutableStateOf(initial?.residentId ?: state.residents.firstOrNull()?.id ?: 0L) }
    var dueStr by remember { mutableStateOf(initial?.amountDue?.toString() ?: "") }
    var paidStr by remember { mutableStateOf(initial?.amountPaid?.toString() ?: "0") }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var date by remember { mutableStateOf(initial?.paymentDate ?: today) }
    var status by remember { mutableStateOf(initial?.status ?: "paid") }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "تسجيل مساهمة" else strings.edit) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.residents.isEmpty()) {
                    Text("أضف ساكناً أولاً من قسم المجموعات", color = CrimsonRed)
                } else {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.residents.forEach { r ->
                            FilterChip(
                                selected = selectedResidentId == r.id,
                                onClick = { selectedResidentId = r.id },
                                label = { Text(r.fullName) }
                            )
                        }
                    }
                    OutlinedTextField(value = dueStr, onValueChange = { dueStr = it }, label = { Text("المبلغ المطلوب") }, singleLine = true)
                    OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("المبلغ المؤدى") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("التاريخ YYYY-MM-DD") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("paid", "partial", "remaining", "overdue").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة") })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedResidentId > 0L && (dueStr.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    onConfirm(
                        selectedResidentId,
                        dueStr.toDoubleOrNull() ?: 0.0,
                        paidStr.toDoubleOrNull() ?: 0.0,
                        date,
                        status,
                        note
                    )
                }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

private fun buildCsv(state: AppUiState): String {
    val sb = StringBuilder("Resident,Phone,Building,Floor,Apartment,Due,Paid,Status,Date,Note\n")
    state.contributions.forEach { c ->
        val r = state.residents.firstOrNull { it.id == c.residentId }
        val apt = state.apartments.firstOrNull { it.id == r?.apartmentId }
        val fl = state.floors.firstOrNull { it.id == apt?.floorId }
        val bld = state.buildings.firstOrNull { it.id == fl?.buildingId }
        sb.append("\"${r?.fullName ?: ""}\",\"${r?.phone ?: ""}\",\"${bld?.name ?: ""}\",\"${fl?.name ?: ""}\",\"${apt?.number ?: ""}\",${c.amountDue},${c.amountPaid},${c.status},${c.paymentDate},\"${c.note.replace("\"", "\"\"")}\"\n")
    }
    return sb.toString()
}

private fun buildHtmlReport(state: AppUiState, totalDue: Double, totalPaid: Double, totalRemaining: Double): String {
    val rows = state.contributions.joinToString("") { c ->
        val r = state.residents.firstOrNull { it.id == c.residentId }
        "<tr><td>${r?.fullName ?: "-"}</td><td>${c.amountDue}</td><td>${c.amountPaid}</td><td>${c.status}</td><td>${c.paymentDate}</td></tr>"
    }
    return """
        <html dir="rtl"><head><meta charset="utf-8"><style>
        body{font-family:sans-serif;padding:24px;} table{width:100%;border-collapse:collapse;}
        th,td{border:1px solid #cbd5e1;padding:8px;text-align:right;} th{background:#102D49;color:#fff;}
        </style></head><body>
        <h2>RESIDENTIAL MANAGER 7 & 8 - التقرير المالي</h2>
        <p>الإجمالي: $totalDue | المحصل: $totalPaid | المتبقي: $totalRemaining</p>
        <table><tr><th>الساكن</th><th>المطلوب</th><th>المؤدى</th><th>الحالة</th><th>التاريخ</th></tr>$rows</table>
        </body></html>
    """.trimIndent()
}
