package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.ui.AppUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.ShareExportUtils

@Composable
fun HierarchyScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    onNavigateFinanceForResident: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val isAdmin = state.prefs.isAdminUnlocked
    val isAr = state.prefs.language == "ar"

    val selectedGroup = state.groups.firstOrNull { it.id == state.selectedGroupId }
    val selectedBuilding = state.buildings.firstOrNull { it.id == state.selectedBuildingId }
    val selectedFloor = state.floors.firstOrNull { it.id == state.selectedFloorId }
    val selectedApartment = state.apartments.firstOrNull { it.id == state.selectedApartmentId }
    val selectedResident = state.residents.firstOrNull { it.id == state.selectedResidentId }
        ?: state.residents.firstOrNull { it.apartmentId == selectedApartment?.id }

    BackHandler(enabled = selectedGroup != null) {
        viewModel.stepBackHierarchy()
    }

    var searchQuery by remember { mutableStateOf("") }
    var showAddBuildingDialog by remember { mutableStateOf(false) }
    var editingBuilding by remember { mutableStateOf<BuildingEntity?>(null) }
    var showAddFloorDialog by remember { mutableStateOf(false) }
    var editingFloor by remember { mutableStateOf<FloorEntity?>(null) }
    var showAddApartmentDialog by remember { mutableStateOf(false) }
    var showResidentFormDialog by remember { mutableStateOf(false) }
    var showShareChoiceDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Breadcrumb Navigation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = strings.hierarchy,
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryBlue,
                    modifier = Modifier
                        .clickable { viewModel.selectGroup(null) }
                        .padding(horizontal = 4.dp)
                )
                if (selectedGroup != null) {
                    Text(" > ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (isAr) selectedGroup.nameAr else selectedGroup.nameEn,
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clickable { viewModel.selectGroup(selectedGroup.id) }
                            .padding(horizontal = 4.dp)
                    )
                }
                if (selectedBuilding != null) {
                    Text(" > ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = selectedBuilding.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clickable { viewModel.selectBuilding(selectedBuilding.id) }
                            .padding(horizontal = 4.dp)
                    )
                }
                if (selectedFloor != null) {
                    Text(" > ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = selectedFloor.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clickable { viewModel.selectFloor(selectedFloor.id) }
                            .padding(horizontal = 4.dp)
                    )
                }
                if (selectedApartment != null) {
                    Text(" > ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${strings.apartments} ${selectedApartment.number}",
                        style = MaterialTheme.typography.labelLarge,
                        color = NavyDark
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            // Level 0: Choose Group
            selectedGroup == null -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.groups, key = { it.id }) { grp ->
                        val bCount = if (grp.code == "7+8") state.buildings.size
                        else state.buildings.count { it.groupId == grp.id }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectGroup(grp.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Column {
                                    Text(
                                        text = if (isAr) grp.nameAr else grp.nameEn,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "$bCount ${strings.buildings}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            }
                        }
                    }
                }
            }

            // Level 1: Buildings inside selected Group (or combined 7+8)
            selectedBuilding == null -> {
                val filteredBuildings = state.buildings
                    .filter { selectedGroup.code == "7+8" || it.groupId == selectedGroup.id }
                    .filter {
                        searchQuery.isBlank() ||
                            it.name.contains(searchQuery, ignoreCase = true) ||
                            it.number.toString().contains(searchQuery)
                    }
                    .sortedWith(compareBy({ it.groupId }, { it.number }))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchHint) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAdmin && selectedGroup.code != "7+8") {
                        Button(
                            onClick = { showAddBuildingDialog = true },
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("add_building_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addBuilding)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (filteredBuildings.isEmpty()) {
                    EmptyStateBox(strings.emptyListTip)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredBuildings, key = { it.id }) { b ->
                            val floorsCount = state.floors.count { it.buildingId == b.id }
                            val groupLabel = state.groups.firstOrNull { it.id == b.groupId }
                                ?.let { if (isAr) it.nameAr else it.nameEn } ?: ""
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectBuilding(b.id) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (b.groupId == 2L) CrimsonRed else PrimaryBlue,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = b.number.toString(),
                                                    color = PureWhite,
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                            }
                                        }
                                        Column {
                                            Text(b.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "$groupLabel • $floorsCount ${strings.floors}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isAdmin) {
                                        Row {
                                            IconButton(onClick = { editingBuilding = b }) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                                            }
                                            IconButton(onClick = { viewModel.deleteBuilding(b) }) {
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

            // Level 2: Floors inside selected Building (strictly scoped)
            selectedFloor == null -> {
                val buildingFloors = state.floors
                    .filter { it.buildingId == selectedBuilding.id }
                    .sortedBy { it.number }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedBuilding.name} — ${strings.floors}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (isAdmin) {
                        Button(
                            onClick = { showAddFloorDialog = true },
                            modifier = Modifier.testTag("add_floor_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addFloor)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (buildingFloors.isEmpty()) {
                    EmptyStateBox(strings.emptyListTip)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(buildingFloors, key = { it.id }) { f ->
                            val aptCount = state.apartments.count { it.floorId == f.id }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectFloor(f.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(f.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "$aptCount ${strings.apartments} • ${f.repairStatus}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isAdmin) {
                                            IconButton(onClick = { editingFloor = f }) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                                            }
                                        }
                                    }
                                    if (f.issuesNote.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = f.issuesNote,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = WarningAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Level 3: Apartments ONLY for selected Floor
            selectedApartment == null -> {
                val floorApartments = state.apartments
                    .filter { it.floorId == selectedFloor.id }
                    .sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedFloor.name} (${floorApartments.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (isAdmin) {
                        Button(
                            onClick = { showAddApartmentDialog = true },
                            modifier = Modifier.testTag("add_apartment_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addApartment)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (floorApartments.isEmpty()) {
                    EmptyStateBox(strings.emptyListTip)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(floorApartments, key = { it.id }) { apt ->
                            val res = state.residents.firstOrNull { it.apartmentId == apt.id }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectApartment(apt.id) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${strings.apartments} ${apt.number}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = res?.fullName ?: apt.status,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (res != null) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { viewModel.deleteApartment(apt, selectedFloor) }) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Level 4: Resident / Owner Card
            else -> {
                val res = selectedResident
                val canViewSensitive = isAdmin || (res != null && state.prefs.activeResidentId == res.id)
                val resContributions = if (res != null && canViewSensitive) {
                    state.contributions.filter { it.residentId == res.id }
                } else emptyList()
                val lastContrib = resContributions.maxByOrNull { it.paymentDate }
                val totalRemaining = resContributions.sumOf { (it.amountDue - it.amountPaid).coerceAtLeast(0.0) }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (res?.photoUri != null) {
                                        AsyncImage(
                                            model = Uri.parse(res.photoUri),
                                            contentDescription = res.fullName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryBlue.copy(alpha = 0.14f))
                                        ) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                tint = PrimaryBlue,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = res?.fullName ?: "${strings.apartments} ${selectedApartment.number}",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "${if (isAr) selectedGroup.nameAr else selectedGroup.nameEn} • ${selectedBuilding.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${selectedFloor.name} • ${strings.apartments} ${selectedApartment.number}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PrimaryBlue
                                        )
                                    }
                                }

                                if (res == null) {
                                    Text(strings.emptyListTip, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (isAdmin) {
                                        Button(
                                            onClick = { showResidentFormDialog = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("assign_resident_button")
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.addResident)
                                        }
                                    }
                                } else {
                                    if (canViewSensitive || res.allowCardShare) {
                                        Text(
                                            text = res.phone,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = strings.privacyNotice,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (canViewSensitive) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "${strings.remainingAmount}: $totalRemaining ${strings.currency}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (totalRemaining > 0) CrimsonRed else SuccessGreen
                                                )
                                                if (lastContrib != null) {
                                                    Text(
                                                        text = "${lastContrib.paymentDate} (${lastContrib.status})",
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Action Buttons
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (canViewSensitive || res.allowCardShare) {
                                            Button(
                                                onClick = { ShareExportUtils.dialPhone(context, res.phone) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.call)
                                            }
                                            Button(
                                                onClick = { ShareExportUtils.openWhatsApp(context, res.phone) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.whatsapp)
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (res.allowCardShare || canViewSensitive) {
                                            OutlinedButton(
                                                onClick = { showShareChoiceDialog = true },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("share_resident_card_button")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.shareCard)
                                            }
                                        }
                                        if (canViewSensitive) {
                                            OutlinedButton(
                                                onClick = onNavigateFinanceForResident,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.financialHistory)
                                            }
                                        }
                                    }

                                    if (isAdmin) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = { showResidentFormDialog = true },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.edit)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.deleteResident(res) },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonRed),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.delete)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showAddBuildingDialog && selectedGroup != null) {
        BuildingFormDialog(
            initial = null,
            onDismiss = { showAddBuildingDialog = false },
            onConfirm = { number, name, floorsCount ->
                val targetGroupId = if (selectedGroup.code == "7+8") 1L else selectedGroup.id
                viewModel.addBuilding(targetGroupId, number, name, floorsCount)
                showAddBuildingDialog = false
            }
        )
    }

    editingBuilding?.let { b ->
        BuildingFormDialog(
            initial = b,
            onDismiss = { editingBuilding = null },
            onConfirm = { number, name, floorsCount ->
                viewModel.updateBuilding(b.copy(number = number ?: b.number, name = name, floorsCount = floorsCount))
                editingBuilding = null
            }
        )
    }

    if (showAddFloorDialog && selectedBuilding != null) {
        FloorFormDialog(
            initial = null,
            onDismiss = { showAddFloorDialog = false },
            onConfirm = { num, name, aptsCount, issues, contrib, repair ->
                viewModel.addFloor(selectedBuilding.id, num, name, aptsCount, issues, contrib, repair)
                showAddFloorDialog = false
            }
        )
    }

    editingFloor?.let { f ->
        FloorFormDialog(
            initial = f,
            onDismiss = { editingFloor = null },
            onConfirm = { _, name, _, issues, contrib, repair ->
                viewModel.updateFloor(
                    f.copy(
                        name = name,
                        issuesNote = issues,
                        contributionTarget = contrib,
                        repairStatus = repair,
                        editLog = "${f.editLog}\nتم التحديث"
                    )
                )
                editingFloor = null
            }
        )
    }

    if (showAddApartmentDialog && selectedFloor != null) {
        ApartmentFormDialog(
            onDismiss = { showAddApartmentDialog = false },
            onConfirm = { number, status ->
                viewModel.addApartment(selectedFloor, number, status)
                showAddApartmentDialog = false
            }
        )
    }

    if (showResidentFormDialog && selectedApartment != null) {
        ResidentFormDialog(
            initial = selectedResident,
            onDismiss = { showResidentFormDialog = false },
            onConfirm = { fullName, phone, photoUri, allowShare ->
                viewModel.upsertResident(
                    existingId = selectedResident?.id,
                    apartmentId = selectedApartment.id,
                    fullName = fullName,
                    phone = phone,
                    photoUri = photoUri,
                    allowCardShare = allowShare
                )
                showResidentFormDialog = false
            }
        )
    }

    if (showShareChoiceDialog && selectedResident != null && selectedGroup != null && selectedBuilding != null && selectedFloor != null && selectedApartment != null) {
        val groupLabel = if (isAr) selectedGroup.nameAr else selectedGroup.nameEn
        AlertDialog(
            onDismissRequest = { showShareChoiceDialog = false },
            title = { Text(strings.shareCard) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showShareChoiceDialog = false
                            ShareExportUtils.shareResidentCardImage(
                                context = context,
                                fullName = selectedResident.fullName,
                                phone = selectedResident.phone,
                                groupLabel = groupLabel,
                                buildingLabel = selectedBuilding.name,
                                floorLabel = selectedFloor.name,
                                apartmentLabel = "${strings.apartments} ${selectedApartment.number}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.shareAsImage)
                    }
                    OutlinedButton(
                        onClick = {
                            showShareChoiceDialog = false
                            ShareExportUtils.shareText(
                                context = context,
                                title = selectedResident.fullName,
                                text = "${selectedResident.fullName}\n${selectedResident.phone}\n$groupLabel - ${selectedBuilding.name} - ${selectedFloor.name} - ${strings.apartments} ${selectedApartment.number}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.shareAsText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareChoiceDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun EmptyStateBox(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Icon(Icons.Default.Apartment, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BuildingFormDialog(
    initial: BuildingEntity?,
    onDismiss: () -> Unit,
    onConfirm: (Int?, String, Int) -> Unit
) {
    val strings = LocalStrings.current
    var numberStr by remember { mutableStateOf(initial?.number?.toString() ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var floorsCountStr by remember { mutableStateOf(initial?.floorsCount?.toString() ?: "4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addBuilding else strings.edit) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = numberStr,
                    onValueChange = { numberStr = it.filter(Char::isDigit) },
                    label = { Text("رقم العمارة (تلقائي إذا ترك فارغاً)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم العمارة") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = floorsCountStr,
                    onValueChange = { floorsCountStr = it.filter(Char::isDigit) },
                    label = { Text("عدد الطوابق (يشمل الأرضي 0)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(numberStr.toIntOrNull(), name.trim(), floorsCountStr.toIntOrNull() ?: 4)
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun FloorFormDialog(
    initial: FloorEntity?,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, Int, String, Double, String) -> Unit
) {
    val strings = LocalStrings.current
    var numberStr by remember { mutableStateOf(initial?.number?.toString() ?: "0") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var aptsCountStr by remember { mutableStateOf(initial?.apartmentsCount?.toString() ?: "4") }
    var issues by remember { mutableStateOf(initial?.issuesNote ?: "") }
    var contribStr by remember { mutableStateOf(initial?.contributionTarget?.toString() ?: "0") }
    var repairStatus by remember { mutableStateOf(initial?.repairStatus ?: "none") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addFloor else strings.edit) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    OutlinedTextField(
                        value = numberStr,
                        onValueChange = { numberStr = it.filter(Char::isDigit) },
                        label = { Text("رقم الطابق (0 للأرضي)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = aptsCountStr,
                        onValueChange = { aptsCountStr = it.filter(Char::isDigit) },
                        label = { Text("عدد الشقق المبدئي") },
                        singleLine = true
                    )
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الطابق") }, singleLine = true)
                OutlinedTextField(value = issues, onValueChange = { issues = it }, label = { Text("ملاحظات المشاكل") })
                OutlinedTextField(
                    value = contribStr,
                    onValueChange = { contribStr = it },
                    label = { Text("مساهمة الطابق") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("none", "pending", "in_progress", "completed").forEach { st ->
                        FilterChip(
                            selected = repairStatus == st,
                            onClick = { repairStatus = st },
                            label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(
                    numberStr.toIntOrNull() ?: 0,
                    name.trim(),
                    aptsCountStr.toIntOrNull() ?: 0,
                    issues.trim(),
                    contribStr.toDoubleOrNull() ?: 0.0,
                    repairStatus
                )
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun ApartmentFormDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val strings = LocalStrings.current
    var number by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("vacant") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addApartment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("رقم الشقة") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("vacant", "occupied", "owner_occupied", "rented").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = number.isNotBlank(), onClick = { onConfirm(number.trim(), status) }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun ResidentFormDialog(
    initial: ResidentEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri) }
    var allowShare by remember { mutableStateOf(initial?.allowCardShare ?: true) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.residentCard) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("الاسم الكامل") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true)
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri == null) "اختيار صورة شخصية" else "تم اختيار الصورة")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowShare, onCheckedChange = { allowShare = it })
                    Text("السماح بمشاركة البطاقة في جهات الاتصال")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = fullName.isNotBlank() && phone.isNotBlank(),
                onClick = { onConfirm(fullName.trim(), phone.trim(), photoUri, allowShare) }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
