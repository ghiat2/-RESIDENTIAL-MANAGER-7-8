package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.AnnouncementEntity
import com.example.data.remote.CloudAnnouncement
import com.example.data.remote.CloudUiState
import com.example.ui.AppUiState
import com.example.ui.CloudViewModel
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnnouncementsScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    cloudViewModel: CloudViewModel? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCloudAdmin by (cloudViewModel?.isCloudAdmin?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val isAdmin = state.prefs.isAdminUnlocked || isCloudAdmin
    var showForm by remember { mutableStateOf(false) }
    var editingAnn by remember { mutableStateOf<AnnouncementEntity?>(null) }

    val cloudAnnsState by (cloudViewModel?.cloudAnnouncements?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<CloudUiState<List<CloudAnnouncement>>>(CloudUiState.Success(emptyList())) })
    val cloudAnnouncements = (cloudAnnsState as? CloudUiState.Success)?.data ?: emptyList()

    val activeRes = state.residents.firstOrNull { it.id == state.prefs.activeResidentId }
    val activeApt = state.apartments.firstOrNull { it.id == activeRes?.apartmentId }
    val activeFloor = state.floors.firstOrNull { it.id == activeApt?.floorId }
    val activeBuilding = state.buildings.firstOrNull { it.id == activeFloor?.buildingId }

    val visibleAnnouncements = remember(state.announcements, isAdmin, activeBuilding, activeFloor) {
        if (isAdmin) state.announcements
        else state.announcements.filter { ann ->
            ann.targetType == "all" ||
                (ann.targetType == "group" && ann.targetId == activeBuilding?.groupId) ||
                (ann.targetType == "building" && ann.targetId == activeBuilding?.id) ||
                (ann.targetType == "floor" && ann.targetId == activeFloor?.id)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(strings.announcements, style = MaterialTheme.typography.headlineMedium)
            if (isAdmin) {
                Button(
                    onClick = { showForm = true },
                    modifier = Modifier.testTag("publish_announcement_button")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.publishAnnouncement)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (visibleAnnouncements.isEmpty() && cloudAnnouncements.isEmpty()) {
            EmptyStateBox(strings.emptyListTip)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(cloudAnnouncements, key = { "cloud_${it.id}" }) { ann ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PrimaryBlue.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "☁ ${ann.targetType} • ${ann.publishDate}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (isCloudAdmin && cloudViewModel != null) {
                                    IconButton(onClick = { cloudViewModel.deleteCloudAnnouncement(ann.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed)
                                    }
                                }
                            }
                            Text(ann.title, style = MaterialTheme.typography.titleLarge)
                            Text(ann.content, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                items(visibleAnnouncements, key = { it.id }) { ann ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PrimaryBlue.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${ann.targetType} • ${ann.publishDate}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (isAdmin) {
                                    Row {
                                        IconButton(onClick = { editingAnn = ann }) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.edit)
                                        }
                                        IconButton(onClick = { viewModel.deleteAnnouncement(ann) }) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed)
                                        }
                                    }
                                }
                            }
                            Text(ann.title, style = MaterialTheme.typography.titleLarge)
                            Text(ann.content, style = MaterialTheme.typography.bodyLarge)
                            if (ann.imageUri != null) {
                                AsyncImage(
                                    model = Uri.parse(ann.imageUri),
                                    contentDescription = ann.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingAnn != null) {
        AnnouncementFormDialog(
            state = state,
            initial = editingAnn,
            onDismiss = { showForm = false; editingAnn = null },
            onConfirm = { targetType, targetId, title, content, imageUri, date ->
                viewModel.upsertAnnouncement(
                    existingId = editingAnn?.id,
                    authorName = "المسؤول",
                    targetType = targetType,
                    targetId = targetId,
                    title = title,
                    content = content,
                    imageUri = imageUri,
                    publishDate = date
                )
                if (editingAnn == null) {
                    cloudViewModel?.publishCloudAnnouncement(
                        authorName = "المسؤول",
                        targetType = targetType,
                        title = title,
                        content = content,
                        publishDate = date
                    )
                }
                showForm = false
                editingAnn = null
            }
        )
    }
}

@Composable
private fun AnnouncementFormDialog(
    state: AppUiState,
    initial: AnnouncementEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, Long?, String, String, String?, String) -> Unit
) {
    val strings = LocalStrings.current
    var targetType by remember { mutableStateOf(initial?.targetType ?: "all") }
    var targetId by remember { mutableStateOf(initial?.targetId) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var imageUri by remember { mutableStateOf(initial?.imageUri) }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var date by remember { mutableStateOf(initial?.publishDate ?: today) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.publishAnnouncement) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all", "group", "building", "floor").forEach { t ->
                        FilterChip(
                            selected = targetType == t,
                            onClick = { targetType = t; targetId = null },
                            label = { Text(t) }
                        )
                    }
                }
                if (targetType == "group") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.groups.filter { it.code == "7" || it.code == "8" }.forEach { g ->
                            FilterChip(selected = targetId == g.id, onClick = { targetId = g.id }, label = { Text(g.nameAr) })
                        }
                    }
                } else if (targetType == "building") {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.buildings.forEach { b ->
                            FilterChip(selected = targetId == b.id, onClick = { targetId = b.id }, label = { Text(b.name) })
                        }
                    }
                } else if (targetType == "floor") {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.floors.forEach { f ->
                            FilterChip(selected = targetId == f.id, onClick = { targetId = f.id }, label = { Text(f.name) })
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, singleLine = true)
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("المحتوى") })
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("تاريخ النشر") }, singleLine = true)
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (imageUri == null) "إرفاق صورة" else "تم إرفاق صورة")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && content.isNotBlank(),
                onClick = { onConfirm(targetType, targetId, title.trim(), content.trim(), imageUri, date) }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
