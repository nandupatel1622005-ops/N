package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FamilyProfile
import com.example.data.SafeZone
import com.example.data.TrustedContact
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NanduCard
import com.example.ui.components.SectionHeader
import java.util.Locale

@Composable
fun SafetyScreen(
    profile: FamilyProfile,
    safeZones: List<SafeZone>,
    contacts: List<TrustedContact>,
    busyAction: String?,
    onRequestLocationCheckIn: () -> Unit,
    onAddSafeZone: (name: String, address: String, lat: Double, lng: Double, radius: Long, notify: Boolean) -> Unit,
    onDeleteSafeZone: (String) -> Unit,
    onAddContact: (name: String, phone: String, relation: String, emergency: Boolean) -> Unit,
    onDeleteContact: (String) -> Unit,
) {
    val context = LocalContext.current
    var showAddZone by remember { mutableStateOf(false) }
    var showAddContact by remember { mutableStateOf(false) }

    val previewMap = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_location_backdrop)
    } else null

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Foreground Location Check-In Card
            item {
                NanduCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp)),
                    ) {
                        AsyncImage(
                            model = R.drawable.img_location_backdrop,
                            contentDescription = stringResource(R.string.cd_map_backdrop),
                            placeholder = previewMap,
                            error = previewMap,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        val pinColor = MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = pinColor.copy(alpha = 0.16f),
                                radius = size.minDimension * 0.34f,
                                center = center,
                            )
                            drawCircle(
                                color = pinColor.copy(alpha = 0.32f),
                                radius = size.minDimension * 0.2f,
                                center = center,
                            )
                            drawCircle(
                                color = pinColor,
                                radius = 10.dp.toPx(),
                                center = center,
                            )
                            drawCircle(
                                color = androidx.compose.ui.graphics.Color.White,
                                radius = 4.dp.toPx(),
                                center = center,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            androidx.compose.ui.graphics.Color.Transparent,
                                            androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.52f),
                                        )
                                    )
                                )
                                .padding(12.dp),
                        ) {
                            Column {
                                Text(
                                    text = profile.lastCheckInLabel ?: "No check-in yet",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = androidx.compose.ui.graphics.Color.White,
                                )
                                Text(
                                    text = if (profile.lastLatitude != null && profile.lastLongitude != null) {
                                        "${String.format(Locale.US, "%.4f", profile.lastLatitude)}, ${String.format(Locale.US, "%.4f", profile.lastLongitude)}" +
                                            (profile.lastAccuracyMeters?.let { " • ±${it.toInt()}m" } ?: "")
                                    } else {
                                        "Tap Check In Now for a foreground-only GPS update"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onRequestLocationCheckIn,
                            enabled = busyAction != "location",
                            modifier = Modifier.weight(1f).testTag("safety_check_in_btn"),
                        ) {
                            if (busyAction == "location") {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.check_in_now))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val lat = profile.lastLatitude ?: 28.6139
                                val lng = profile.lastLongitude ?: 77.2090
                                val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(profile.childName)})")
                                context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                            },
                            enabled = profile.lastLatitude != null && profile.lastLongitude != null,
                            modifier = Modifier.weight(1f).testTag("open_maps_btn"),
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.open_in_maps))
                        }
                    }
                }
            }

            // Safe Zones Section
            item {
                SectionHeader(
                    title = "Safe Zones (${safeZones.size})",
                    actionLabel = stringResource(R.string.add_safe_zone),
                    onActionClick = { showAddZone = true },
                )
            }

            if (safeZones.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Place,
                        title = "No safe zones added",
                        subtitle = "Add Home, School, or Coaching so check-ins match familiar places.",
                    )
                }
            } else {
                items(safeZones, key = { it.id }) { zone ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(zone.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${zone.addressLabel} • ${zone.radiusMeters}m radius",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteSafeZone(zone.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete safe zone",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Trusted Family Contacts Directory
            item {
                SectionHeader(
                    title = "Trusted Contacts (${contacts.size})",
                    actionLabel = stringResource(R.string.add_contact),
                    onActionClick = { showAddContact = true },
                )
            }

            if (contacts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PersonAdd,
                        title = "No trusted contacts yet",
                        subtitle = "Save emergency numbers like Mom, Dad, or School for one-tap calling.",
                    )
                }
            } else {
                items(contacts, key = { it.id }) { contact ->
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (contact.emergency) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (contact.emergency) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(contact.name, style = MaterialTheme.typography.titleSmall)
                                    if (contact.emergency) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "SOS",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${contact.relation} • ${contact.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
                                    context.startActivity(dial)
                                },
                                modifier = Modifier.testTag("call_contact_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Call ${contact.name}",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { onDeleteContact(contact.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove ${contact.name}",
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

    if (showAddZone) {
        AddSafeZoneDialog(
            defaultLat = profile.lastLatitude ?: 28.6139,
            defaultLng = profile.lastLongitude ?: 77.2090,
            onDismiss = { showAddZone = false },
            onSave = { name, address, lat, lng, radius, notify ->
                onAddSafeZone(name, address, lat, lng, radius, notify)
                showAddZone = false
            },
        )
    }

    if (showAddContact) {
        AddContactDialog(
            onDismiss = { showAddContact = false },
            onSave = { name, phone, relation, emergency ->
                onAddContact(name, phone, relation, emergency)
                showAddContact = false
            },
        )
    }
}

@Composable
private fun AddSafeZoneDialog(
    defaultLat: Double,
    defaultLng: Double,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Long, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var radiusText by remember { mutableStateOf("250") }
    var notify by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        title = { Text("Add Safe Zone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Place name (e.g. Home)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Short landmark / address") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = radiusText,
                    onValueChange = { radiusText = it.filter(Char::isDigit) },
                    label = { Text("Radius in meters (50 - 5000)") },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Log check-in alerts", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notify, onCheckedChange = { notify = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val radius = (radiusText.toLongOrNull() ?: 250L).coerceIn(50L, 5000L)
                    onSave(
                        name.ifBlank { "Home" },
                        address.ifBlank { "Saved using latest pin" },
                        defaultLat,
                        defaultLng,
                        radius,
                        notify,
                    )
                },
                modifier = Modifier.testTag("confirm_add_zone_btn"),
            ) {
                Text("Save Zone")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddContactDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("Parent") }
    var emergency by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
        title = { Text("Add Trusted Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = relation,
                    onValueChange = { relation = it },
                    label = { Text("Relation (Mom, Dad, School)") },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mark as SOS emergency", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = emergency, onCheckedChange = { emergency = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, relation, emergency) },
                enabled = name.isNotBlank() && phone.trim().length >= 3,
                modifier = Modifier.testTag("confirm_add_contact_btn"),
            ) {
                Text("Save Contact")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
