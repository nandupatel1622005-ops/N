package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FamilyProfile

@Composable
fun SettingsSheetContent(
    profile: FamilyProfile,
    userEmail: String?,
    hasUsageAccess: Boolean,
    hasLocationPermission: Boolean,
    onOpenUsageSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSaveProfile: (childName: String, deviceName: String, bedtimeStart: String, bedtimeEnd: String) -> Unit,
    onSignOut: () -> Unit,
) {
    var childName by remember(profile.childName) { mutableStateOf(profile.childName) }
    var deviceName by remember(profile.deviceName) { mutableStateOf(profile.deviceName) }
    var bedtimeStart by remember(profile.bedtimeStart) { mutableStateOf(profile.bedtimeStart) }
    var bedtimeEnd by remember(profile.bedtimeEnd) { mutableStateOf(profile.bedtimeEnd) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Family Settings & Privacy",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!userEmail.isNullOrBlank()) {
            Text(
                text = "Signed in as $userEmail",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedTextField(
            value = childName,
            onValueChange = { childName = it.take(40) },
            label = { Text("Child Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = deviceName,
            onValueChange = { deviceName = it.take(60) },
            label = { Text("Device Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = bedtimeStart,
                onValueChange = { bedtimeStart = it.take(5) },
                label = { Text("Bedtime Start (HH:mm)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = bedtimeEnd,
                onValueChange = { bedtimeEnd = it.take(5) },
                label = { Text("Bedtime End (HH:mm)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Button(
            onClick = { onSaveProfile(childName, deviceName, bedtimeStart, bedtimeEnd) },
            modifier = Modifier.fillMaxWidth().testTag("save_family_settings_btn"),
        ) {
            Text("Save Profile Changes")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text("Permissions Status", style = MaterialTheme.typography.titleMedium)
        PermissionRow(
            label = "App Usage Access",
            granted = hasUsageAccess,
            onAction = onOpenUsageSettings,
        )
        PermissionRow(
            label = "Foreground Location Check-In",
            granted = hasLocationPermission,
            onAction = onRequestLocationPermission,
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Safety & Transparency Policy",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Text(
                    text = "Nandu is built for open, consent-based family wellbeing. For user safety and Google Play compliance, covert spyware features (hidden app icon, keystroke logging, intercepting private social chats, remote SMS sending, background audio/video/screen capture, and remote wipe) are intentionally excluded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("sign_out_btn"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out))
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (!granted) {
            TextButton(onClick = onAction) {
                Text("Enable")
            }
        } else {
            Text(
                text = "Active",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}
