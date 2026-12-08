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
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.data.local.ChatRoomEntity
import com.example.data.remote.CloudChatRoom
import com.example.data.remote.CloudUiState
import com.example.ui.AppUiState
import com.example.ui.CloudViewModel
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    state: AppUiState,
    viewModel: MainViewModel,
    cloudViewModel: CloudViewModel? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCloudAdmin by (cloudViewModel?.isCloudAdmin?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val isAdmin = state.prefs.isAdminUnlocked || isCloudAdmin
    val isAr = state.prefs.language == "ar"

    var useCloudMode by remember(state.isOnline) { mutableStateOf(state.isOnline && cloudViewModel != null) }

    val cloudRoomsState by (cloudViewModel?.cloudRooms?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<CloudUiState<List<CloudChatRoom>>>(CloudUiState.Success(emptyList())) })
    val cloudMessagesState by (cloudViewModel?.cloudMessages?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<CloudUiState<List<com.example.data.remote.CloudChatMessage>>>(CloudUiState.Success(emptyList())) })
    val selectedCloudRoomId by (cloudViewModel?.selectedCloudRoomId?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf("room_general") })

    val activeRes = state.residents.firstOrNull { it.id == state.prefs.activeResidentId }
    val activeApt = state.apartments.firstOrNull { it.id == activeRes?.apartmentId }
    val activeFloor = state.floors.firstOrNull { it.id == activeApt?.floorId }
    val activeBuilding = state.buildings.firstOrNull { it.id == activeFloor?.buildingId }

    val accessibleRooms = remember(state.chatRooms, isAdmin, activeBuilding, activeFloor) {
        if (isAdmin) state.chatRooms
        else state.chatRooms.filter { room ->
            room.type == "general" ||
                (room.type == "building" && room.buildingId == activeBuilding?.id) ||
                (room.type == "floor" && room.floorId == activeFloor?.id)
        }
    }

    var selectedRoomId by remember { mutableStateOf<Long?>(null) }
    val currentRoom: ChatRoomEntity? = accessibleRooms.firstOrNull { it.id == selectedRoomId } ?: accessibleRooms.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }
    var draftText by remember { mutableStateOf("") }
    var pendingAttachmentUri by remember { mutableStateOf<String?>(null) }
    var showCreateRoomDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingAttachmentUri = uri.toString()
    }

    val roomMessages = remember(state.messages, currentRoom, searchQuery) {
        if (currentRoom == null) emptyList()
        else state.messages
            .filter { it.roomId == currentRoom.id }
            .filter { searchQuery.isBlank() || it.content.contains(searchQuery, ignoreCase = true) || it.senderName.contains(searchQuery, ignoreCase = true) }
    }

    val cloudRooms = (cloudRoomsState as? CloudUiState.Success)?.data ?: emptyList()
    val currentCloudRoom = cloudRooms.firstOrNull { it.id == selectedCloudRoomId } ?: cloudRooms.firstOrNull()
    val cloudMessages = ((cloudMessagesState as? CloudUiState.Success)?.data ?: emptyList())
        .filter { searchQuery.isBlank() || it.content.contains(searchQuery, ignoreCase = true) || it.senderName.contains(searchQuery, ignoreCase = true) }

    val senderName = if (isAdmin) "المسؤول" else (activeRes?.fullName ?: "ساكن")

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
            Text(strings.chat, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cloudViewModel != null) {
                    FilterChip(
                        selected = useCloudMode,
                        onClick = { useCloudMode = !useCloudMode },
                        label = { Text(if (useCloudMode) "السحابي" else "المحلي") }
                    )
                }
                if (isAdmin) {
                    Button(
                        onClick = { showCreateRoomDialog = true },
                        modifier = Modifier.testTag("create_chat_room_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.createRoom)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (useCloudMode && cloudViewModel != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                cloudRooms.forEach { room ->
                    FilterChip(
                        selected = currentCloudRoom?.id == room.id,
                        onClick = { cloudViewModel.selectCloudRoom(room.id) },
                        label = { Text(if (isAr) room.nameAr else room.nameEn) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cloudMessagesState is CloudUiState.Loading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = PrimaryBlue)
                        }
                    }
                } else if (cloudMessages.isEmpty()) {
                    item { EmptyStateBox(strings.emptyListTip) }
                } else {
                    items(cloudMessages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == cloudViewModel.currentUserId
                        val ts = msg.updatedAt ?: msg.createdAt ?: Timestamp.now()
                        val timeStr = remember(ts) {
                            SimpleDateFormat("HH:mm", Locale.US).format(ts.toDate())
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMine) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (msg.pinned) WarningAmber else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${msg.senderName} • $timeStr" + if (msg.pinned) " 📌" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryBlue
                                    )
                                    Row {
                                        if (isCloudAdmin) {
                                            IconButton(
                                                onClick = { cloudViewModel.togglePinCloudMessage(msg.roomId, msg.id, !msg.pinned) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.PushPin, contentDescription = strings.pin, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (isCloudAdmin || isMine) {
                                            IconButton(
                                                onClick = { cloudViewModel.deleteCloudMessage(msg.roomId, msg.id) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = { cloudViewModel.reportCloudMessage(msg.roomId, msg.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = strings.report,
                                                tint = if (msg.reported) CrimsonRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text(strings.messageHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    enabled = currentCloudRoom != null && draftText.isNotBlank(),
                    onClick = {
                        val room = currentCloudRoom ?: return@IconButton
                        cloudViewModel.sendCloudMessage(
                            roomId = room.id,
                            senderName = senderName,
                            content = draftText.trim(),
                            roomMembers = room.memberUids
                        )
                        draftText = ""
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = PrimaryBlue)
                }
            }
        } else {
            // Room selector chips (Offline RoomDB)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                accessibleRooms.forEach { room ->
                    FilterChip(
                        selected = currentRoom?.id == room.id,
                        onClick = { selectedRoomId = room.id },
                        label = { Text(if (isAr) room.nameAr else room.nameEn) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Messages list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (roomMessages.isEmpty()) {
                    item { EmptyStateBox(strings.emptyListTip) }
                } else {
                    items(roomMessages, key = { it.id }) { msg ->
                        val isMine = msg.senderResidentId == state.prefs.activeResidentId && !isAdmin || (isAdmin && msg.senderName == "المسؤول")
                        val timeStr = remember(msg.createdAt) {
                            SimpleDateFormat("HH:mm", Locale.US).format(Date(msg.createdAt))
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMine) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (msg.isPinned) WarningAmber else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${msg.senderName} • $timeStr" + if (msg.isPinned) " 📌" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryBlue
                                    )
                                    Row {
                                        if (isAdmin) {
                                            IconButton(onClick = { viewModel.togglePinMessage(msg) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.PushPin, contentDescription = strings.pin, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (isAdmin || isMine) {
                                            IconButton(onClick = { viewModel.deleteMessage(msg) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CrimsonRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(onClick = { viewModel.reportMessage(msg) }, modifier = Modifier.size(28.dp)) {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = strings.report,
                                                tint = if (msg.isReported) CrimsonRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (msg.content.isNotBlank()) {
                                    Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                                }
                                if (msg.attachmentUri != null) {
                                    AsyncImage(
                                        model = Uri.parse(msg.attachmentUri),
                                        contentDescription = "Attachment",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                Text(
                                    text = "✓✓ ${msg.syncStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Compose Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = "Attach image",
                        tint = if (pendingAttachmentUri != null) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text(strings.messageHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    enabled = currentRoom != null && (draftText.isNotBlank() || pendingAttachmentUri != null),
                    onClick = {
                        val room = currentRoom ?: return@IconButton
                        viewModel.sendMessage(
                            roomId = room.id,
                            senderName = senderName,
                            senderResidentId = state.prefs.activeResidentId,
                            content = draftText.trim(),
                            attachmentUri = pendingAttachmentUri,
                            attachmentType = if (pendingAttachmentUri != null) "image" else null
                        )
                        draftText = ""
                        pendingAttachmentUri = null
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = PrimaryBlue)
                }
            }
        }
    }

    if (showCreateRoomDialog) {
        CreateRoomDialog(
            state = state,
            onDismiss = { showCreateRoomDialog = false },
            onConfirm = { nameAr, type, buildingId, floorId ->
                viewModel.createChatRoom(nameAr, nameAr, type, null, buildingId, floorId)
                val bNum = state.buildings.firstOrNull { it.id == buildingId }?.number
                val fNum = state.floors.firstOrNull { it.id == floorId }?.number
                cloudViewModel?.createCloudRoom(
                    nameAr = nameAr,
                    nameEn = nameAr,
                    roomType = type,
                    buildingNumber = bNum,
                    floorNumber = fNum
                )
                showCreateRoomDialog = false
            }
        )
    }
}

@Composable
private fun CreateRoomDialog(
    state: AppUiState,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long?, Long?) -> Unit
) {
    val strings = LocalStrings.current
    var type by remember { mutableStateOf("building") }
    var buildingId by remember { mutableStateOf(state.buildings.firstOrNull()?.id) }
    var floorId by remember { mutableStateOf<Long?>(null) }
    var customName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createRoom) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == "building", onClick = { type = "building"; floorId = null }, label = { Text(strings.buildingChats) })
                    FilterChip(selected = type == "floor", onClick = { type = "floor" }, label = { Text(strings.floorChats) })
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.buildings.forEach { b ->
                        FilterChip(
                            selected = buildingId == b.id,
                            onClick = {
                                buildingId = b.id
                                if (customName.isBlank()) customName = "نقاش ${b.name}"
                            },
                            label = { Text(b.name) }
                        )
                    }
                }
                if (type == "floor" && buildingId != null) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.floors.filter { it.buildingId == buildingId }.forEach { f ->
                            FilterChip(
                                selected = floorId == f.id,
                                onClick = {
                                    floorId = f.id
                                    customName = "${state.buildings.firstOrNull { it.id == buildingId }?.name ?: ""} - ${f.name}"
                                },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("اسم الغرفة") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(enabled = customName.isNotBlank(), onClick = { onConfirm(customName.trim(), type, buildingId, floorId) }) {
                Text(strings.save)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
