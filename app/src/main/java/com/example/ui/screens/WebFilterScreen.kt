package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WebCategory
import com.example.data.WebFilterAction
import com.example.data.WebFilterRule
import com.example.data.WebFilterSettings
import com.example.data.WebRuleSource
import com.example.data.WebsiteCheckState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NanduCard
import com.example.ui.components.SectionHeader

private const val FAMILY_SAFE_DNS = "family.adguard-dns.com"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebFilterScreen(
    settings: WebFilterSettings,
    webRules: List<WebFilterRule>,
    websiteCheckState: WebsiteCheckState,
    onSaveSettings: (adultEnabled: Boolean, safeSearchEnabled: Boolean, blockedCategories: List<String>) -> Unit,
    onSaveWebRule: (domain: String, label: String, category: WebCategory, action: WebFilterAction, source: WebRuleSource) -> Unit,
    onDeleteWebRule: (String) -> Unit,
    onAnalyzeUrl: (String) -> Unit,
    onClearAnalysis: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var urlInput by remember { mutableStateOf("") }
    var ruleFilter by remember { mutableStateOf("ALL") }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    val blockedCount = webRules.count { it.action == WebFilterAction.BLOCK.name }
    val filteredRules = remember(webRules, ruleFilter) {
        when (ruleFilter) {
            "BLOCK" -> webRules.filter { it.action == WebFilterAction.BLOCK.name }
            "ALLOW" -> webRules.filter { it.action == WebFilterAction.ALLOW.name }
            else -> webRules
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Auto-Protection Card
            item {
                NanduCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Policy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Web Content Filter",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${settings.blockedCategories.size} categories blocked • $blockedCount URLs blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Block Adult Content", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Blocks explicit & NSFW domains automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.adultFilterEnabled,
                            onCheckedChange = { enabled ->
                                val updatedCats = settings.blockedCategories.toMutableList()
                                if (enabled && "ADULT" !in updatedCats) updatedCats.add("ADULT")
                                if (!enabled) updatedCats.remove("ADULT")
                                onSaveSettings(enabled, settings.safeSearchEnabled, updatedCats)
                            },
                            modifier = Modifier.testTag("adult_filter_switch"),
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SafeSearch Enforcement", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Recommended policy for browsers & search",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.safeSearchEnabled,
                            onCheckedChange = { safeSearch ->
                                onSaveSettings(settings.adultFilterEnabled, safeSearch, settings.blockedCategories)
                            },
                            modifier = Modifier.testTag("safesearch_switch"),
                        )
                    }
                }
            }

            // Gemini AI Website Safety Checker
            item {
                NanduCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Smart Website Safety Check",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Enter any URL or domain to analyze its category, adult-content risk, and age rating before adding a rule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            placeholder = { Text("e.g. reddit.com or example.com") },
                            leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("web_check_input"),
                        )
                        Button(
                            onClick = { onAnalyzeUrl(urlInput) },
                            enabled = urlInput.trim().length >= 3 && websiteCheckState !is WebsiteCheckState.Loading,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("web_check_button"),
                        ) {
                            if (websiteCheckState is WebsiteCheckState.Loading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Text("Check")
                            }
                        }
                    }

                    when (websiteCheckState) {
                        is WebsiteCheckState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = websiteCheckState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        is WebsiteCheckState.Success -> {
                            val result = websiteCheckState.analysis
                            val isRisk = result.adultContentDetected || result.safetyRating == "BLOCK"
                            val isCaution = result.safetyRating == "CAUTION"
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = when {
                                    isRisk -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    isCaution -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = when {
                                                isRisk -> Icons.Rounded.Block
                                                isCaution -> Icons.Rounded.Warning
                                                else -> Icons.Rounded.CheckCircle
                                            },
                                            contentDescription = null,
                                            tint = when {
                                                isRisk -> MaterialTheme.colorScheme.error
                                                isCaution -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.tertiary
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${result.domain} • ${result.safetyRating}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                    Text(
                                        text = "Category: ${result.category.displayLabel}  •  Age: ${result.ageRecommendation}" +
                                            if (result.adultContentDetected) "  •  Adult content detected" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Text(
                                        text = result.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onSaveWebRule(
                                                    result.domain,
                                                    result.category.displayLabel,
                                                    result.category,
                                                    WebFilterAction.BLOCK,
                                                    WebRuleSource.AI_SUGGESTED,
                                                )
                                                urlInput = ""
                                            },
                                            modifier = Modifier.testTag("ai_block_url_btn"),
                                        ) {
                                            Text("Block Site")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onSaveWebRule(
                                                    result.domain,
                                                    result.category.displayLabel,
                                                    result.category,
                                                    WebFilterAction.ALLOW,
                                                    WebRuleSource.AI_SUGGESTED,
                                                )
                                                urlInput = ""
                                            },
                                        ) {
                                            Text("Allow Site")
                                        }
                                        TextButton(onClick = onClearAnalysis) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }

            // Category Blocking Chips
            item {
                NanduCard {
                    Text(
                        text = "Blocked Website Categories",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap a category to toggle automatic filtering across your policy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WebCategory.filterableCategories.forEach { category ->
                            val isBlocked = category.name in settings.blockedCategories
                            FilterChip(
                                selected = isBlocked,
                                onClick = {
                                    val updated = settings.blockedCategories.toMutableList()
                                    if (isBlocked) updated.remove(category.name) else updated.add(category.name)
                                    val adultEnabled = "ADULT" in updated
                                    onSaveSettings(adultEnabled, settings.safeSearchEnabled, updated)
                                },
                                label = { Text(category.displayLabel) },
                                leadingIcon = if (isBlocked) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }
            }

            // System-Level Private DNS Helper (Real Android Protection!)
            item {
                NanduCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Device-Wide Adult Blocking (Private DNS)",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "For automatic system-level blocking in every browser, set Private DNS hostname to $FAMILY_SAFE_DNS",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(FAMILY_SAFE_DNS))
                                onMessage("Copied $FAMILY_SAFE_DNS")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy DNS")
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                                    .onFailure { onMessage("Open Settings > Network & Internet > Private DNS") }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Open Settings")
                        }
                    }
                }
            }

            // Specific URL Rules Section
            item {
                SectionHeader(
                    title = "URL Rules (${webRules.size})",
                    actionLabel = "Add URL",
                    onActionClick = { showAddRuleDialog = true },
                )
                Spacer(Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf("ALL" to "All", "BLOCK" to "Blocked", "ALLOW" to "Allowed")
                    options.forEachIndexed { index, (key, label) ->
                        SegmentedButton(
                            selected = ruleFilter == key,
                            onClick = { ruleFilter = key },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            if (filteredRules.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PublicOff,
                        title = "No URL rules yet",
                        subtitle = "Check a website above or tap Add URL to block or allow specific domains.",
                    )
                }
            } else {
                items(filteredRules, key = { it.id }) { rule ->
                    val isBlock = rule.action == WebFilterAction.BLOCK.name
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isBlock) MaterialTheme.colorScheme.errorContainer
                                        else MaterialTheme.colorScheme.tertiaryContainer
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isBlock) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                    contentDescription = rule.action,
                                    tint = if (isBlock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.domain,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${WebCategory.fromRaw(rule.category).displayLabel} • ${if (rule.source == WebRuleSource.AI_SUGGESTED.name) "AI Checked" else "Parent Rule"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    val nextAction = if (isBlock) WebFilterAction.ALLOW else WebFilterAction.BLOCK
                                    onSaveWebRule(
                                        rule.domain,
                                        rule.label,
                                        WebCategory.fromRaw(rule.category),
                                        nextAction,
                                        WebRuleSource.fromRaw(rule.source),
                                    )
                                }
                            ) {
                                Text(if (isBlock) "Allow" else "Block")
                            }
                            IconButton(onClick = { onDeleteWebRule(rule.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${rule.domain}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }
    }

    if (showAddRuleDialog) {
        AddWebRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onSave = { domain, label, category, action ->
                onSaveWebRule(domain, label, category, action, WebRuleSource.PARENT)
                showAddRuleDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWebRuleDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, WebCategory, WebFilterAction) -> Unit,
) {
    var domain by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(WebCategory.CUSTOM) }
    var isBlock by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        title = { Text("Add Website Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain or URL") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Optional note") },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(if (isBlock) "Action: Block URL" else "Action: Allow URL", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = isBlock, onCheckedChange = { isBlock = it })
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WebCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayLabel) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        domain,
                        label.ifBlank { selectedCategory.displayLabel },
                        selectedCategory,
                        if (isBlock) WebFilterAction.BLOCK else WebFilterAction.ALLOW,
                    )
                },
                enabled = domain.trim().length >= 3,
                modifier = Modifier.testTag("confirm_add_web_rule_btn"),
            ) {
                Text(if (isBlock) "Block" else "Allow")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
