package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.AppUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.ShareExportUtils

@Composable
fun ContactsScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    onOpenResidentCard: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val isAdmin = state.prefs.isAdminUnlocked
    val isAr = state.prefs.language == "ar"

    var query by remember { mutableStateOf("") }
    var selectedGroupId by remember { mutableStateOf<Long?>(null) }
    var selectedBuildingId by remember { mutableStateOf<Long?>(null) }

    val visibleContacts = remember(state.residents, state.apartments, state.floors, state.buildings, query, selectedGroupId, selectedBuildingId, isAdmin) {
        state.residents.filter { r ->
            val apt = state.apartments.firstOrNull { it.id == r.apartmentId }
            val floor = state.floors.firstOrNull { it.id == apt?.floorId }
            val bld = state.buildings.firstOrNull { it.id == floor?.buildingId }
            val allowedByPrivacy = isAdmin || r.allowCardShare || state.prefs.activeResidentId == r.id
            val matchesSearch = query.isBlank() ||
                r.fullName.contains(query, ignoreCase = true) ||
                r.phone.contains(query, ignoreCase = true)
            val matchesGroup = selectedGroupId == null || bld?.groupId == selectedGroupId
            val matchesBuilding = selectedBuildingId == null || bld?.id == selectedBuildingId
            allowedByPrivacy && matchesSearch && matchesGroup && matchesBuilding
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contacts_search_input")
        )

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedGroupId == null,
                onClick = { selectedGroupId = null; selectedBuildingId = null },
                label = { Text(strings.all) }
            )
            state.groups.filter { it.code == "7" || it.code == "8" }.forEach { grp ->
                FilterChip(
                    selected = selectedGroupId == grp.id,
                    onClick = { selectedGroupId = grp.id; selectedBuildingId = null },
                    label = { Text(if (isAr) grp.nameAr else grp.nameEn) }
                )
            }
            state.buildings
                .filter { selectedGroupId == null || it.groupId == selectedGroupId }
                .forEach { b ->
                    FilterChip(
                        selected = selectedBuildingId == b.id,
                        onClick = { selectedBuildingId = if (selectedBuildingId == b.id) null else b.id },
                        label = { Text(b.name) }
                    )
                }
        }

        Spacer(Modifier.height(10.dp))

        if (visibleContacts.isEmpty()) {
            EmptyStateBox(strings.emptyListTip)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleContacts, key = { it.id }) { res ->
                    val apt = state.apartments.firstOrNull { it.id == res.apartmentId }
                    val floor = state.floors.firstOrNull { it.id == apt?.floorId }
                    val bld = state.buildings.firstOrNull { it.id == floor?.buildingId }
                    val grp = state.groups.firstOrNull { it.id == bld?.groupId }
                    val grpLabel = grp?.let { if (isAr) it.nameAr else it.nameEn } ?: "-"

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenResidentCard(res.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            if (res.photoUri != null) {
                                AsyncImage(
                                    model = Uri.parse(res.photoUri),
                                    contentDescription = res.fullName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryBlue.copy(alpha = 0.14f))
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue)
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(res.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(res.phone, style = MaterialTheme.typography.bodyMedium, color = PrimaryBlue)
                                Text(
                                    text = "$grpLabel • ${bld?.name ?: "-"} • ${strings.apartments} ${apt?.number ?: "-"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row {
                                IconButton(onClick = { ShareExportUtils.dialPhone(context, res.phone) }) {
                                    Icon(Icons.Default.Call, contentDescription = strings.call, tint = PrimaryBlue)
                                }
                                IconButton(onClick = { ShareExportUtils.openWhatsApp(context, res.phone) }) {
                                    Icon(Icons.Default.Chat, contentDescription = strings.whatsapp, tint = SuccessGreen)
                                }
                                IconButton(onClick = {
                                    ShareExportUtils.shareResidentCardImage(
                                        context = context,
                                        fullName = res.fullName,
                                        phone = res.phone,
                                        groupLabel = grpLabel,
                                        buildingLabel = bld?.name ?: "-",
                                        floorLabel = floor?.name ?: "-",
                                        apartmentLabel = "${strings.apartments} ${apt?.number ?: "-"}"
                                    )
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = strings.shareCard, tint = NavyDark)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
