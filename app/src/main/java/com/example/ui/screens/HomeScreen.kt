package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppUiState
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun HomeScreen(
    state: AppUiState,
    onOpenGroup: (Long) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onOpenAdminCodeDialog: () -> Unit,
    onOpenRequestAdminDialog: () -> Unit,
    onLockAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isAdmin = state.prefs.isAdminUnlocked

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Role & Sync Banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NavyDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo_fg_1796729594593),
                                contentDescription = strings.appTitle,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (state.isOnline) strings.onlineReady else strings.offlineReady,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.isOnline) Color(0xFF86EFAC) else Color(0xFFCBD5E1)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isAdmin) SuccessGreen else Color(0xFF1E3A5F)
                        ) {
                            Text(
                                text = if (isAdmin) strings.adminModeActive else strings.residentModeActive,
                                color = PureWhite,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Separate Admin Code Button vs Resident Upgrade Request Button
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isAdmin) {
                            Button(
                                onClick = onLockAdmin,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lock_admin_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.exitAdminBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            Button(
                                onClick = onOpenAdminCodeDialog,
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_code_button")
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.adminUnlockBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = onOpenRequestAdminDialog,
                                border = BorderStroke(1.dp, Color(0xFF60A5FA)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("resident_request_admin_button")
                            ) {
                                Icon(Icons.Outlined.AssignmentInd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.residentRequestAdminBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // 1) Group 7 & Group 8 Square 1:1 Cards (Exact same size as lower service cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GroupSquareCard(
                        title = strings.group7Title,
                        drawableRes = R.drawable.img_group_7_1796729595006,
                        borderColor = PrimaryBlue,
                        onClick = { onOpenGroup(1L) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_7_card")
                    )
                    GroupSquareCard(
                        title = strings.group8Title,
                        drawableRes = R.drawable.img_group_8_1796729596520,
                        borderColor = CrimsonRed,
                        onClick = { onOpenGroup(2L) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_8_card")
                    )
                }

                // 2) Groups 7+8 Wide Horizontal Card spanning 2 columns directly underneath
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, NavyDark),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .testTag("group_7_8_card")
                        .clickable { onOpenGroup(3L) }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_group_7_8_1796729596114),
                            contentDescription = strings.groupsCombinedTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = NavyDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(topStart = 12.dp),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        ) {
                            Text(
                                text = strings.groupsCombinedTitle,
                                color = PureWhite,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 3) Lower 1:1 Square Cards matching exact dimensions of Group 7 & 8
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ServiceSquareCard(
                        title = strings.contacts,
                        subtitle = strings.contactsSubtitle,
                        icon = Icons.Filled.Contacts,
                        accent = PrimaryBlue,
                        onClick = { onNavigateRoute("contacts") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_contacts_card")
                    )
                    ServiceSquareCard(
                        title = strings.announcements,
                        subtitle = strings.announcementsSubtitle,
                        icon = Icons.Filled.Campaign,
                        accent = CrimsonRed,
                        onClick = { onNavigateRoute("announcements") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_announcements_card")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ServiceSquareCard(
                        title = strings.chat,
                        subtitle = strings.chatSubtitle,
                        icon = Icons.Filled.Forum,
                        accent = NavyDark,
                        onClick = { onNavigateRoute("chat") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_chat_card")
                    )
                    ServiceSquareCard(
                        title = strings.finance,
                        subtitle = strings.financeSubtitle,
                        icon = Icons.Filled.AccountBalanceWallet,
                        accent = PrimaryBlue,
                        onClick = { onNavigateRoute("finance") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_finance_card")
                    )
                }
            }
        }

        // 4) Main Statistics & Financial Performance Ring Chart
        item {
            val m = state.metrics
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.financialPerformance,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${strings.totalContributions}: ${String.format(Locale.US, "%.0f", m.totalDue)} ${strings.currency}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${strings.collectedAmount}: ${String.format(Locale.US, "%.0f", m.totalCollected)} ${strings.currency}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.remainingAmount}: ${String.format(Locale.US, "%.0f", m.totalRemaining)} ${strings.currency}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonRed,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 10.dp.toPx()
                                drawArc(
                                    color = Color(0xFFE2E8F0),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = PrimaryBlue,
                                    startAngle = -90f,
                                    sweepAngle = (m.performanceRate / 100f) * 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${m.performanceRate}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = PrimaryBlue
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatChip(strings.groupsCount, m.groupsCount.toString(), Modifier.weight(1f))
                        StatChip(strings.buildingsCount, m.buildingsCount.toString(), Modifier.weight(1f))
                        StatChip(strings.floorsCount, m.floorsCount.toString(), Modifier.weight(1f))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatChip(strings.apartmentsCount, m.apartmentsCount.toString(), Modifier.weight(1f))
                        StatChip(strings.residentsCount, m.residentsCount.toString(), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupSquareCard(
    title: String,
    drawableRes: Int,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = borderColor.copy(alpha = 0.9f),
                shape = RoundedCornerShape(topEnd = 12.dp),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(
                    text = title,
                    color = PureWhite,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ServiceSquareCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
