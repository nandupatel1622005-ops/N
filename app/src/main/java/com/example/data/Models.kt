package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ActivityCategory {
    SAFETY, USAGE, STATUS, REPORT, VAULT;

    companion object {
        fun fromRaw(raw: String): ActivityCategory =
            entries.firstOrNull { it.name == raw } ?: STATUS
    }
}

enum class ActivitySeverity {
    INFO, WARNING, GOOD;

    companion object {
        fun fromRaw(raw: String): ActivitySeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class VaultMediaType {
    PHOTO, VIDEO, AUDIO, DOCUMENT;

    companion object {
        fun fromRaw(raw: String): VaultMediaType =
            entries.firstOrNull { it.name == raw } ?: DOCUMENT
    }
}

enum class SharedByRole {
    PARENT, CHILD;

    companion object {
        fun fromRaw(raw: String): SharedByRole =
            entries.firstOrNull { it.name == raw } ?: PARENT
    }
}

@Keep
@IgnoreExtraProperties
data class FamilyProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childName: String = "My Child",
    val deviceName: String = "Family Phone",
    val dailyLimitMinutes: Long = 180L,
    val bedtimeEnabled: Boolean = true,
    val bedtimeStart: String = "21:30",
    val bedtimeEnd: String = "07:00",
    val studyModeActive: Boolean = false,
    val batteryPercent: Long = 0L,
    val charging: Boolean = false,
    val networkType: String = "Offline",
    val storageUsedGb: Double = 0.0,
    val storageTotalGb: Double = 1.0,
    val deviceModel: String = "Android Device",
    val androidVersion: String = "",
    val pairingCode: String = "SN-0000",
    val lastCheckInLabel: String? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastAccuracyMeters: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppRule(
    @DocumentId val id: String = "",
    val packageName: String = "",
    val appName: String = "",
    val category: String = "General",
    val dailyLimitMinutes: Long = 60L,
    val usedTodayMinutes: Long = 0L,
    val blockedDuringBedtime: Boolean = true,
    val allowed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafeZone(
    @DocumentId val id: String = "",
    val name: String = "",
    val addressLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Long = 200L,
    val notifyOnCheckIn: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TrustedContact(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val relation: String = "",
    val emergency: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val title: String = "",
    val detail: String = "",
    val category: String = ActivityCategory.STATUS.name,
    val severity: String = ActivitySeverity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VaultItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val mediaType: String = VaultMediaType.DOCUMENT.name,
    val mimeType: String = "application/octet-stream",
    val sizeKb: Long = 0L,
    val localUri: String = "",
    val sharedBy: String = SharedByRole.PARENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class DeviceTelemetry(
    val batteryPercent: Int,
    val charging: Boolean,
    val networkType: String,
    val storageUsedGb: Double,
    val storageTotalGb: Double,
    val deviceModel: String,
    val androidVersion: String,
)

data class InstalledAppUsage(
    val packageName: String,
    val appName: String,
    val category: String,
    val usedTodayMinutes: Int,
)

enum class WebCategory(val displayLabel: String, val filterable: Boolean = true) {
    ADULT("Adult Content"),
    SOCIAL("Social Media"),
    GAMING("Gaming"),
    GAMBLING("Gambling"),
    VIDEO("Video Streaming"),
    SHOPPING("Shopping"),
    FORUMS("News & Forums"),
    CUSTOM("Custom", filterable = false);

    companion object {
        val filterableCategories: List<WebCategory> = entries.filter { it.filterable }

        fun fromRaw(raw: String): WebCategory =
            entries.firstOrNull { it.name == raw.uppercase() } ?: CUSTOM
    }
}

enum class WebFilterAction {
    BLOCK, ALLOW;

    companion object {
        fun fromRaw(raw: String): WebFilterAction =
            entries.firstOrNull { it.name == raw.uppercase() } ?: BLOCK
    }
}

enum class WebRuleSource {
    PARENT, AI_SUGGESTED;

    companion object {
        fun fromRaw(raw: String): WebRuleSource =
            entries.firstOrNull { it.name == raw.uppercase() } ?: PARENT
    }
}

@Keep
@IgnoreExtraProperties
data class WebFilterSettings(
    @DocumentId val id: String = "default",
    val adultFilterEnabled: Boolean = true,
    val safeSearchEnabled: Boolean = true,
    val blockedCategories: List<String> = listOf("ADULT", "GAMBLING"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WebFilterRule(
    @DocumentId val id: String = "",
    val domain: String = "",
    val label: String = "",
    val category: String = WebCategory.CUSTOM.name,
    val action: String = WebFilterAction.BLOCK.name,
    val source: String = WebRuleSource.PARENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Streaming(val text: String) : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
}

sealed interface WebsiteCheckState {
    data object Idle : WebsiteCheckState
    data object Loading : WebsiteCheckState
    data class Success(val analysis: com.example.ai.WebsiteSafetyAnalysis) : WebsiteCheckState
    data class Error(val message: String) : WebsiteCheckState
}
