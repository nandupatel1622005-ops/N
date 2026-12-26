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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppRule
import com.example.data.FamilyProfile
import com.example.data.InstalledAppUsage
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.data.AiTextState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NanduCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatMinutesCompact
import kotlin.math.roundToInt

private data class MergedAppEntry(
    val packageName: String,
    val appName: String,
    val category: String,
    val usedTodayMinutes: Int,
    val existingRule: AppRule?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsAndRulesScreen(
    profile: FamilyProfile,
    installedApps: List<InstalledAppUsage>,
    appRules: List<AppRule>,
    hasUsageAccess: Boolean,
    usageInsightState: AiTextState,
    onRequestAiInsight: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onRefreshApps: () -> Unit,
    onUpdateDailyLimitAndBedtime: (dailyLimitMinutes: Long, bedtimeEnabled: Boolean) -> Unit,
    onSaveAppRule: (AppRule) -> Unit,
    onDeleteAppRule: (String) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var editingApp by remember { mutableStateOf<MergedAppEntry?>(null) }

    val rulesByPackage = remember(appRules) { appRules.associateBy { it.packageName } }
    val mergedApps = remember(installedApps, appRules) {
        val fromDevice = installedApps.map { app ->
            val rule = rulesByPackage[app.packageName]
            MergedAppEntry(
                packageName = app.packageName,
                appName = app.appName,
                category = app.category,
                usedTodayMinutes = maxOf(app.usedTodayMinutes, rule?.usedTodayMinutes?.toInt() ?: 0),
                existingRule = rule,
            )
        }
        val extraRuleApps = appRules
            .filter { rule -> installedApps.none { it.packageName == rule.packageName } }
            .map { rule ->
                MergedAppEntry(
                    packageName = rule.packageName,
                    appName = rule.appName,
                    category = rule.category,
                    usedTodayMinutes = rule.usedTodayMinutes.toInt(),
                    existingRule = rule,
                )
            }
        (fromDevice + extraRuleApps)
            .sortedWith(
                compareByDescending<MergedAppEntry> { it.existingRule != null }
                    .thenByDescending { it.usedTodayMinutes }
                    .thenBy { it.appName.lowercase() }
            )
    }

    val totalScreenMinutes = remember(mergedApps) { mergedApps.sumOf { it.usedTodayMinutes } }
    val topUsedApps = remember(mergedApps) {
        mergedApps.filter { it.usedTodayMinutes > 0 }
            .sortedByDescending { it.usedTodayMinutes }
            .take(5)
    }
    val categoryTotals = remember(mergedApps) {
        mergedApps.filter { it.usedTodayMinutes > 0 }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.usedTodayMinutes } }
            .entries.sortedByDescending { it.value }
            .take(4)
    }

    val categories = remember(mergedApps) {
        listOf("All", "With Rules") + mergedApps.map { it.category }.distinct().sorted()
    }

    val filteredApps = remember(mergedApps, searchQuery, selectedCategory) {
        mergedApps.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.appName.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                "All" -> true
                "With Rules" -> item.existingRule != null
                else -> item.category == selectedCategory
            }
            matchesQuery && matchesCategory
        }
    }

    var draftDailyLimit by remember(profile.dailyLimitMinutes) {
        mutableFloatStateOf(profile.dailyLimitMinutes.toFloat())
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!hasUsageAccess) {
                item {
                    NanduCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.usage_access_banner_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.usage_access_banner_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onOpenUsageSettings,
                            modifier = Modifier.testTag("grant_usage_access_btn"),
                        ) {
                            Text(stringResource(R.string.grant_access))
                        }
                    }
                }
            }

            // Daily App Usage Summary Dashboard
            item {
                NanduCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Daily Usage Summary",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Text(
                            text = formatMinutesCompact(totalScreenMinutes),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (topUsedApps.isEmpty()) {
                        Text(
                            text = "No foreground app screen time recorded yet today. Grant Usage Access above or tap Refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val maxMins = topUsedApps.maxOf { it.usedTodayMinutes }.coerceAtLeast(1)
                        val barColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            topUsedApps.forEach { app ->
                                val ratio = (app.usedTodayMinutes.toFloat() / maxMins.toFloat()).coerceIn(0.05f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formatMinutesCompact(app.usedTodayMinutes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                    ) {
                                        drawRoundRect(
                                            color = trackColor,
                                            cornerRadius = CornerRadius(5.dp.toPx()),
                                            size = size,
                                        )
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset.Zero,
                                            size = Size(size.width * ratio, size.height),
                                            cornerRadius = CornerRadius(5.dp.toPx()),
                                        )
                                    }
                                }
                            }
                        }
                        if (categoryTotals.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categoryTotals.forEach { (cat, mins) ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = formatMinutesCompact(mins),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onRequestAiInsight,
                        enabled = usageInsightState !is AiTextState.Loading && usageInsightState !is AiTextState.Streaming,
                        modifier = Modifier.fillMaxWidth().testTag("ai_usage_insight_btn"),
                    ) {
                        if (usageInsightState is AiTextState.Loading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing usage…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Get AI Parenting Insight")
                        }
                    }
                    when (usageInsightState) {
                        is AiTextState.Streaming -> {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = usageInsightState.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        is AiTextState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = usageInsightState.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        is AiTextState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = usageInsightState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Daily Limit & Bedtime Control Card
            item {
                NanduCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Daily Screen Time Limit",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = formatMinutesCompact(draftDailyLimit.roundToInt()),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(
                            onClick = {
                                onUpdateDailyLimitAndBedtime(
                                    draftDailyLimit.roundToInt().toLong(),
                                    profile.bedtimeEnabled,
                                )
                            },
                            modifier = Modifier.testTag("save_daily_limit_btn"),
                        ) {
                            Text("Save")
                        }
                    }
                    Slider(
                        value = draftDailyLimit,
                        onValueChange = { draftDailyLimit = it },
                        valueRange = 30f..480f,
                        steps = 14,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.bedtime_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${profile.bedtimeStart} – ${profile.bedtimeEnd}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = profile.bedtimeEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateDailyLimitAndBedtime(
                                    profile.dailyLimitMinutes,
                                    enabled,
                                )
                            },
                            modifier = Modifier.testTag("bedtime_toggle_switch"),
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Installed Apps (${filteredApps.size})",
                    actionLabel = "Refresh",
                    onActionClick = onRefreshApps,
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps or categories") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_search_input"),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                        )
                    }
                }
            }

            if (filteredApps.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Apps,
                        title = "No matching apps found",
                        subtitle = "Try clearing the search filter or tap Refresh.",
                    )
                }
            } else {
                items(filteredApps, key = { it.packageName }) { item ->
                    AppUsageRuleCard(
                        entry = item,
                        onClick = { editingApp = item },
                    )
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }
    }

    editingApp?.let { target ->
        ModalBottomSheet(onDismissRequest = { editingApp = null }) {
            AppRuleEditorSheet(
                entry = target,
                onSave = { rule ->
                    onSaveAppRule(rule)
                    editingApp = null
                },
                onDelete = { ruleId ->
                    onDeleteAppRule(ruleId)
                    editingApp = null
                },
                onDismiss = { editingApp = null },
            )
        }
    }
}

@Composable
private fun AppUsageRuleCard(
    entry: MergedAppEntry,
    onClick: () -> Unit,
) {
    val rule = entry.existingRule
    val limit = rule?.dailyLimitMinutes?.toInt() ?: 0
    val ratio = if (limit > 0) (entry.usedTodayMinutes.toFloat() / limit.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("app_rule_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (rule != null && !rule.allowed) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.appName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (rule != null && !rule.allowed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(entry.category)
                            append(" • ${entry.usedTodayMinutes}m today")
                            if (limit > 0) append(" / ${limit}m limit")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color = when {
                        rule == null -> MaterialTheme.colorScheme.surfaceVariant
                        !rule.allowed -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = when {
                                rule == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                !rule.allowed -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                rule == null -> "Set Rule"
                                !rule.allowed -> "Paused"
                                else -> "Rule On"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                rule == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                !rule.allowed -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                }
            }
            if (limit > 0) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (ratio >= 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AppRuleEditorSheet(
    entry: MergedAppEntry,
    onSave: (AppRule) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var allowed by remember { mutableStateOf(entry.existingRule?.allowed ?: true) }
    var blockBedtime by remember { mutableStateOf(entry.existingRule?.blockedDuringBedtime ?: true) }
    var limitMinutes by remember {
        mutableFloatStateOf((entry.existingRule?.dailyLimitMinutes ?: 60L).toFloat())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.appName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${entry.category} • ${entry.usedTodayMinutes}m used today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.existingRule != null) {
                IconButton(onClick = { onDelete(entry.existingRule.id) }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove rule",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Allow app", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Turn off to mark app as paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = allowed, onCheckedChange = { allowed = it })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Pause during bedtime", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Applies to your family bedtime window",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = blockBedtime, onCheckedChange = { blockBedtime = it })
        }

        Column {
            Text(
                text = "Daily limit: ${formatMinutesCompact(limitMinutes.roundToInt())}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Slider(
                value = limitMinutes,
                onValueChange = { limitMinutes = it },
                valueRange = 15f..360f,
                steps = 22,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSave(
                        AppRule(
                            id = entry.existingRule?.id ?: "",
                            packageName = entry.packageName,
                            appName = entry.appName,
                            category = entry.category,
                            dailyLimitMinutes = limitMinutes.roundToInt().toLong(),
                            usedTodayMinutes = entry.usedTodayMinutes.toLong(),
                            blockedDuringBedtime = blockBedtime,
                            allowed = allowed,
                        )
                    )
                },
                modifier = Modifier.weight(1f).testTag("save_app_rule_btn"),
            ) {
                Text("Save Rule")
            }
        }
    }
}
