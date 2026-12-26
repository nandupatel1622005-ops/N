package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiSafetyAssistant
import com.example.data.ActivityCategory
import com.example.data.ActivityLog
import com.example.data.ActivitySeverity
import com.example.data.AiTextState
import com.example.data.AppRule
import com.example.data.DeviceTelemetryHelper
import com.example.data.FamilyProfile
import com.example.data.InstalledAppUsage
import com.example.data.PdfReportGenerator
import com.example.data.SafeNestRepository
import com.example.data.SafeZone
import com.example.data.SharedByRole
import com.example.data.TrustedContact
import com.example.data.UiState
import com.example.data.VaultItem
import com.example.data.VaultMediaType
import com.example.data.WebCategory
import com.example.data.WebFilterAction
import com.example.data.WebFilterRule
import com.example.data.WebFilterSettings
import com.example.data.WebRuleSource
import com.example.data.WebsiteCheckState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SafeNestViewModel(
    private val repository: SafeNestRepository,
    private val currentUserId: String,
) : ViewModel() {

    val profileState: StateFlow<UiState<FamilyProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val appRulesState: StateFlow<UiState<List<AppRule>>> =
        repository.observeAppRules(currentUserId).toUiState("app_rules")

    val safeZonesState: StateFlow<UiState<List<SafeZone>>> =
        repository.observeSafeZones(currentUserId).toUiState("safe_zones")

    val contactsState: StateFlow<UiState<List<TrustedContact>>> =
        repository.observeTrustedContacts(currentUserId).toUiState("trusted_contacts")

    val logsState: StateFlow<UiState<List<ActivityLog>>> =
        repository.observeActivityLogs(currentUserId).toUiState("activity_logs")

    val vaultState: StateFlow<UiState<List<VaultItem>>> =
        repository.observeVaultItems(currentUserId).toUiState("vault_items")

    val webSettingsState: StateFlow<UiState<WebFilterSettings>> =
        repository.observeWebFilterSettings(currentUserId).toUiState("web_filter_settings")

    val webRulesState: StateFlow<UiState<List<WebFilterRule>>> =
        repository.observeWebRules(currentUserId).toUiState("web_rules")

    private val aiAssistant = GeminiSafetyAssistant()

    private val _websiteCheckState = MutableStateFlow<WebsiteCheckState>(WebsiteCheckState.Idle)
    val websiteCheckState: StateFlow<WebsiteCheckState> = _websiteCheckState.asStateFlow()

    private val _usageInsightState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val usageInsightState: StateFlow<AiTextState> = _usageInsightState.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppUsage>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppUsage>> = _installedApps.asStateFlow()

    private val _hasUsageAccess = MutableStateFlow(false)
    val hasUsageAccess: StateFlow<Boolean> = _hasUsageAccess.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _busyAction = MutableStateFlow<String?>(null)
    val busyAction: StateFlow<String?> = _busyAction.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _latestPdf = MutableStateFlow<File?>(null)
    val latestPdf: StateFlow<File?> = _latestPdf.asStateFlow()

    private var profileInitialized = false

    fun clearMessage() {
        _message.value = null
    }

    fun postMessage(msg: String) {
        _message.value = msg
    }

    fun initializeForDevice(context: Context) {
        val appContext = context.applicationContext
        refreshPermissionFlags(appContext)
        refreshInstalledApps(appContext)
        if (!profileInitialized) {
            profileInitialized = true
            viewModelScope.launch {
                val telemetry = withContext(Dispatchers.IO) {
                    DeviceTelemetryHelper.collectTelemetry(appContext)
                }
                repository.ensureInitialProfile(telemetry)
                    .onFailure { _message.value = it.localizedMessage ?: "Failed to initialize profile." }
            }
        }
    }

    fun refreshPermissionFlags(context: Context) {
        _hasUsageAccess.value = DeviceTelemetryHelper.hasUsageAccess(context)
        _hasLocationPermission.value = DeviceTelemetryHelper.hasLocationPermission(context)
    }

    fun refreshInstalledApps(context: Context) {
        val appContext = context.applicationContext
        _hasUsageAccess.value = DeviceTelemetryHelper.hasUsageAccess(appContext)
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                DeviceTelemetryHelper.readInstalledAppsAndUsage(appContext)
            }
            _installedApps.value = apps
        }
    }

    fun syncDeviceNow(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _busyAction.value = "sync"
            val telemetry = withContext(Dispatchers.IO) {
                DeviceTelemetryHelper.collectTelemetry(appContext)
            }
            val apps = withContext(Dispatchers.IO) {
                DeviceTelemetryHelper.readInstalledAppsAndUsage(appContext)
            }
            _installedApps.value = apps
            repository.syncDeviceTelemetry(telemetry)
                .onSuccess { _message.value = "Device status synced (${telemetry.batteryPercent}% • ${telemetry.networkType})" }
                .onFailure { _message.value = it.localizedMessage ?: "Could not sync device status." }
            _busyAction.value = null
        }
    }

    fun toggleStudyMode(active: Boolean) {
        viewModelScope.launch {
            repository.updateStudyMode(active)
                .onSuccess { _message.value = if (active) "Study Focus Mode is now ON" else "Study Focus Mode turned OFF" }
                .onFailure { _message.value = it.localizedMessage ?: "Could not update Study Mode." }
        }
    }

    fun saveProfileSettings(
        childName: String,
        deviceName: String,
        dailyLimitMinutes: Long,
        bedtimeEnabled: Boolean,
        bedtimeStart: String,
        bedtimeEnd: String,
        studyModeActive: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateProfileSettings(
                childName = childName,
                deviceName = deviceName,
                dailyLimitMinutes = dailyLimitMinutes,
                bedtimeEnabled = bedtimeEnabled,
                bedtimeStart = bedtimeStart,
                bedtimeEnd = bedtimeEnd,
                studyModeActive = studyModeActive,
            )
                .onSuccess { _message.value = "Family settings saved." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save settings." }
        }
    }

    fun checkInLocation(context: Context) {
        val appContext = context.applicationContext
        val zones = (safeZonesState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _busyAction.value = "location"
            val location = DeviceTelemetryHelper.getCurrentLocation(appContext)
            if (location == null) {
                _message.value = "Location unavailable right now. Please enable GPS and try again."
                _busyAction.value = null
                return@launch
            }
            val matchedZone = DeviceTelemetryHelper.findMatchingSafeZone(
                location.latitude,
                location.longitude,
                zones
            )
            val label = matchedZone?.let { "Inside ${it.name}" } ?: "Checked in (${String.format("%.3f", location.latitude)}, ${String.format("%.3f", location.longitude)})"
            repository.recordLocationCheckIn(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy.toDouble(),
                label = label,
            )
                .onSuccess { _message.value = "Location check-in saved: $label" }
                .onFailure { _message.value = it.localizedMessage ?: "Could not save check-in." }
            _busyAction.value = null
        }
    }

    fun saveAppRule(rule: AppRule) {
        viewModelScope.launch {
            repository.upsertAppRule(rule)
                .onSuccess { _message.value = "Rule saved for ${rule.appName}." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save app rule." }
        }
    }

    fun deleteAppRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteAppRule(ruleId)
                .onSuccess { _message.value = "App rule removed." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to delete rule." }
        }
    }

    fun addSafeZone(
        name: String,
        addressLabel: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Long,
        notifyOnCheckIn: Boolean,
    ) {
        viewModelScope.launch {
            repository.addSafeZone(name, addressLabel, latitude, longitude, radiusMeters, notifyOnCheckIn)
                .onSuccess { _message.value = "Safe zone '$name' added." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to add safe zone." }
        }
    }

    fun deleteSafeZone(zoneId: String) {
        viewModelScope.launch {
            repository.deleteSafeZone(zoneId)
                .onSuccess { _message.value = "Safe zone removed." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to remove safe zone." }
        }
    }

    fun addTrustedContact(name: String, phone: String, relation: String, emergency: Boolean) {
        viewModelScope.launch {
            repository.addTrustedContact(name, phone, relation, emergency)
                .onSuccess { _message.value = "Trusted contact '$name' saved." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save contact." }
        }
    }

    fun deleteTrustedContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteTrustedContact(contactId)
                .onSuccess { _message.value = "Contact removed." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to remove contact." }
        }
    }

    fun addVaultItemFromUri(
        context: Context,
        uri: Uri,
        forcedType: VaultMediaType? = null,
        sharedBy: SharedByRole = SharedByRole.PARENT,
    ) {
        val appContext = context.applicationContext
        val existingCount = (vaultState.value as? UiState.Success)?.data?.size ?: 0
        if (existingCount >= 50) {
            _message.value = "Daily Family Vault limit reached (50 items)."
            return
        }
        viewModelScope.launch {
            val (displayName, mime, sizeKb) = withContext(Dispatchers.IO) {
                DeviceTelemetryHelper.queryUriMetadata(appContext, uri)
            }
            val detectedType = forcedType ?: when {
                mime.startsWith("image/") -> VaultMediaType.PHOTO
                mime.startsWith("video/") -> VaultMediaType.VIDEO
                mime.startsWith("audio/") -> VaultMediaType.AUDIO
                else -> VaultMediaType.DOCUMENT
            }
            repository.addVaultItem(
                title = displayName,
                mediaType = detectedType,
                mimeType = mime,
                sizeKb = sizeKb,
                localUri = uri.toString(),
                sharedBy = sharedBy,
            )
                .onSuccess { _message.value = "Added '$displayName' to Family Vault." }
                .onFailure { _message.value = it.localizedMessage ?: "Could not save item." }
        }
    }

    fun deleteVaultItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteVaultItem(itemId)
                .onSuccess { _message.value = "Item removed from Family Vault." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to delete item." }
        }
    }

    fun generatePdfReport(context: Context, onReady: (File) -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data ?: run {
            _message.value = "Profile still loading. Please try again in a moment."
            return
        }
        val appRules = (appRulesState.value as? UiState.Success)?.data ?: emptyList()
        val zones = (safeZonesState.value as? UiState.Success)?.data ?: emptyList()
        val contacts = (contactsState.value as? UiState.Success)?.data ?: emptyList()
        val logs = (logsState.value as? UiState.Success)?.data ?: emptyList()
        val appContext = context.applicationContext

        viewModelScope.launch {
            _busyAction.value = "pdf"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generateReportFile(
                        context = appContext,
                        profile = profile,
                        appRules = appRules,
                        safeZones = zones,
                        contacts = contacts,
                        logs = logs,
                    )
                }
            }
            result.onSuccess { file ->
                _latestPdf.value = file
                repository.addActivityLog(
                    title = "PDF report generated",
                    detail = file.name,
                    category = ActivityCategory.REPORT,
                    severity = ActivitySeverity.GOOD
                )
                _message.value = "Wellbeing PDF report ready."
                onReady(file)
            }.onFailure { err ->
                _message.value = err.localizedMessage ?: "Could not create PDF report."
            }
            _busyAction.value = null
        }
    }

    fun saveWebFilterSettings(
        adultFilterEnabled: Boolean,
        safeSearchEnabled: Boolean,
        blockedCategories: List<String>,
    ) {
        viewModelScope.launch {
            repository.saveWebFilterSettings(adultFilterEnabled, safeSearchEnabled, blockedCategories)
                .onSuccess { _message.value = "Website filter policy updated." }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to update filter policy." }
        }
    }

    fun saveWebRule(
        domain: String,
        label: String,
        category: WebCategory,
        action: WebFilterAction,
        source: WebRuleSource = WebRuleSource.PARENT,
    ) {
        viewModelScope.launch {
            repository.upsertWebRule(domain, label, category, action, source)
                .onSuccess {
                    _message.value = if (action == WebFilterAction.BLOCK) "Blocked $domain" else "Allowed $domain"
                    _websiteCheckState.value = WebsiteCheckState.Idle
                }
                .onFailure { _message.value = it.localizedMessage ?: "Could not save website rule." }
        }
    }

    fun deleteWebRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteWebRule(ruleId)
                .onSuccess { _message.value = "Website rule removed." }
                .onFailure { _message.value = it.localizedMessage ?: "Could not remove rule." }
        }
    }

    fun analyzeWebsiteWithAi(rawUrl: String) {
        viewModelScope.launch {
            _websiteCheckState.value = WebsiteCheckState.Loading
            aiAssistant.analyzeWebsite(rawUrl)
                .onSuccess { analysis ->
                    _websiteCheckState.value = WebsiteCheckState.Success(analysis)
                }
                .onFailure { error ->
                    _websiteCheckState.value = WebsiteCheckState.Error(
                        error.localizedMessage ?: "Could not analyze website right now."
                    )
                }
        }
    }

    fun clearWebsiteCheck() {
        _websiteCheckState.value = WebsiteCheckState.Idle
    }

    fun generateUsageInsightWithAi() {
        val profile = (profileState.value as? UiState.Success)?.data
        val appRules = (appRulesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _usageInsightState.value = AiTextState.Loading
            val result = aiAssistant.streamUsageInsight(
                childName = profile?.childName ?: "your child",
                dailyLimitMinutes = profile?.dailyLimitMinutes?.toInt() ?: 180,
                installedApps = _installedApps.value,
                appRules = appRules,
                onChunk = { partial ->
                    _usageInsightState.value = AiTextState.Streaming(partial)
                }
            )
            result
                .onSuccess { full -> _usageInsightState.value = AiTextState.Success(full) }
                .onFailure { err ->
                    _usageInsightState.value = AiTextState.Error(
                        err.localizedMessage ?: "Could not generate wellbeing summary."
                    )
                }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "SafeNestVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
