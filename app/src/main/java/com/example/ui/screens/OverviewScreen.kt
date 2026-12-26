package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActivityLog
import com.example.data.ActivitySeverity
import com.example.data.AppRule
import com.example.data.FamilyProfile
import com.example.data.InstalledAppUsage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NanduCard
import com.example.ui.components.ScreenTimeRingGauge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusMetricTile
import com.example.ui.components.TransparencyBanner
import com.example.ui.components.formatMinutesCompact
import com.example.ui.components.formatTimestampShort
import java.util.Locale

@Composable
fun OverviewScreen(
    profile: FamilyProfile,
    appRules: List<AppRule>,
    installedApps: List<InstalledAppUsage>,
    recentLogs: List<ActivityLog>,
    busyAction: String?,
    onToggleStudyMode: (Boolean) -> Unit,
    onSyncStatus: () -> Unit,
    onCheckIn: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenReports: () -> Unit,
) {
    val totalUsedMinutes = maxOf(
        installedApps.sumOf { it.usedTodayMinutes },
        appRules.sumOf { it.usedTodayMinutes.toInt() }
    )
    val previewAvatar = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_child_avatar)
    } else null

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                TransparencyBanner()
            }

            // Child Profile + Active Device Hero Header
            item {
                NanduCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = R.drawable.img_child_avatar,
                            contentDescription = stringResource(R.string.cd_child_avatar),
                            placeholder = previewAvatar,
                            error = previewAvatar,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.childName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${profile.deviceName} • ${profile.androidVersion}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "PAIR CODE: ${profile.pairingCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Hero Screen Time Gauge + Study Focus Toggle
            item {
                NanduCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ScreenTimeRingGauge(
                            usedMinutes = totalUsedMinutes,
                            limitMinutes = profile.dailyLimitMinutes.toInt(),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Today's Screen Time",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            val remaining = (profile.dailyLimitMinutes.toInt() - totalUsedMinutes).coerceAtLeast(0)
                            Text(
                                text = if (remaining > 0) "${formatMinutesCompact(remaining)} remaining today" else "Daily goal reached",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (remaining > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = if (profile.bedtimeEnabled) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = null,
                                        tint = if (profile.bedtimeEnabled) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (profile.bedtimeEnabled) {
                                            "${profile.bedtimeStart} – ${profile.bedtimeEnd}"
                                        } else {
                                            "Bedtime Off"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (profile.bedtimeEnabled) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = if (profile.studyModeActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.study_mode_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (profile.studyModeActive) {
                                        "Active — distractions paused"
                                    } else {
                                        "Pause games & video apps while studying"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = profile.studyModeActive,
                                onCheckedChange = onToggleStudyMode,
                                modifier = Modifier.testTag("study_mode_switch"),
                            )
                        }
                    }
                }
            }

            // Live Device Telemetry Row
            item {
                SectionHeader(
                    title = "Device Status",
                    actionLabel = if (busyAction == "sync") "Syncing…" else "Sync Now",
                    onActionClick = onSyncStatus,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val lowBattery = profile.batteryPercent <= 20 && !profile.charging
                    StatusMetricTile(
                        icon = if (profile.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        label = if (profile.charging) "Charging" else "Battery",
                        value = "${profile.batteryPercent}%",
                        tint = if (lowBattery) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        containerColor = if (lowBattery) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    StatusMetricTile(
                        icon = if (profile.networkType == "Offline") Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                        label = "Network",
                        value = profile.networkType,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f),
                    )
                    StatusMetricTile(
                        icon = Icons.Rounded.Storage,
                        label = "Storage",
                        value = "${String.format(Locale.US, "%.0f", profile.storageUsedGb)}/${String.format(Locale.US, "%.0f", profile.storageTotalGb)}G",
                        tint = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Quick Actions Grid
            item {
                SectionHeader(title = "Quick Actions")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.Sync,
                        label = stringResource(R.string.sync_status_now),
                        busy = busyAction == "sync",
                        onClick = onSyncStatus,
                        modifier = Modifier.weight(1f).testTag("quick_sync_btn"),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.LocationOn,
                        label = stringResource(R.string.check_in_now),
                        busy = busyAction == "location",
                        onClick = onCheckIn,
                        modifier = Modifier.weight(1f).testTag("quick_checkin_btn"),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.PictureAsPdf,
                        label = stringResource(R.string.export_pdf),
                        busy = busyAction == "pdf",
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f).testTag("quick_pdf_btn"),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Vault",
                        busy = false,
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f).testTag("quick_vault_btn"),
                    )
                }
            }

            // Top App Summary Shortcut
            if (appRules.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Active App Rules",
                        actionLabel = "Manage",
                        onActionClick = onOpenApps,
                    )
                    Spacer(Modifier.height(6.dp))
                    NanduCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            appRules.take(3).forEach { rule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.appName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${rule.usedTodayMinutes}m used • ${rule.dailyLimitMinutes}m daily limit",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        color = if (rule.allowed) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = if (rule.allowed) "Allowed" else "Paused",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (rule.allowed) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity & Alerts
            item {
                SectionHeader(
                    title = "Recent Alerts & Activity",
                    actionLabel = "View All",
                    onActionClick = onOpenReports,
                )
            }

            if (recentLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Refresh,
                        title = "No alerts yet",
                        subtitle = "Tap Sync Device or Check In above to log your first status update.",
                    )
                }
            } else {
                items(recentLogs.take(4), key = { it.id }) { log ->
                    ActivityLogRowCard(log = log)
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !busy, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ActivityLogRowCard(log: ActivityLog) {
    val severity = ActivitySeverity.fromRaw(log.severity)
    val (icon, tint, bg) = when (severity) {
        ActivitySeverity.GOOD -> Triple(
            Icons.Rounded.CheckCircle,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        )
        ActivitySeverity.WARNING -> Triple(
            Icons.Rounded.Warning,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
        )
        ActivitySeverity.INFO -> Triple(
            Icons.Rounded.NotificationsActive,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (log.detail.isNotBlank()) {
                    Text(
                        text = log.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatTimestampShort(log.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
