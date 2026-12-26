package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class SafeNestRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<FamilyProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        FamilyProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeAppRules(userId: String): Flow<List<AppRule>> = flow {
        val path = "users/$userId/app_rules"
        emitAll(
            userDoc(userId).collection("app_rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.usedTodayMinutes }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeSafeZones(userId: String): Flow<List<SafeZone>> = flow {
        val path = "users/$userId/safe_zones"
        emitAll(
            userDoc(userId).collection("safe_zones")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SafeZone::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeTrustedContacts(userId: String): Flow<List<TrustedContact>> = flow {
        val path = "users/$userId/trusted_contacts"
        emitAll(
            userDoc(userId).collection("trusted_contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrustedContact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<TrustedContact> { it.emergency }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> = flow {
        val path = "users/$userId/activity_logs"
        emitAll(
            userDoc(userId).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeVaultItems(userId: String): Flow<List<VaultItem>> = flow {
        val path = "users/$userId/vault_items"
        emitAll(
            userDoc(userId).collection("vault_items")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VaultItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureInitialProfile(telemetry: DeviceTelemetry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val codeDigits = (1000 + abs(uid.hashCode() % 9000)).toString()
                val payload = mapOf(
                    "userId" to uid,
                    "childName" to "Aarav",
                    "deviceName" to telemetry.deviceModel.take(60).ifBlank { "Family Phone" },
                    "dailyLimitMinutes" to 180L,
                    "bedtimeEnabled" to true,
                    "bedtimeStart" to "21:30",
                    "bedtimeEnd" to "07:00",
                    "studyModeActive" to false,
                    "batteryPercent" to telemetry.batteryPercent.coerceIn(0, 100).toLong(),
                    "charging" to telemetry.charging,
                    "networkType" to telemetry.networkType.take(20).ifBlank { "Offline" },
                    "storageUsedGb" to telemetry.storageUsedGb.coerceIn(0.0, 2048.0),
                    "storageTotalGb" to telemetry.storageTotalGb.coerceIn(1.0, 2048.0),
                    "deviceModel" to telemetry.deviceModel.take(80).ifBlank { "Android Device" },
                    "androidVersion" to telemetry.androidVersion.take(24).ifBlank { "Android" },
                    "pairingCode" to "ND-$codeDigits",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                addActivityLog(
                    title = "Family device linked",
                    detail = "Transparent monitoring enabled on ${telemetry.deviceModel}",
                    category = ActivityCategory.STATUS,
                    severity = ActivitySeverity.GOOD
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDeviceTelemetry(telemetry: DeviceTelemetry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "batteryPercent" to telemetry.batteryPercent.coerceIn(0, 100).toLong(),
                    "charging" to telemetry.charging,
                    "networkType" to telemetry.networkType.take(20).ifBlank { "Offline" },
                    "storageUsedGb" to telemetry.storageUsedGb.coerceIn(0.0, 2048.0),
                    "storageTotalGb" to telemetry.storageTotalGb.coerceIn(1.0, 2048.0),
                    "deviceModel" to telemetry.deviceModel.take(80).ifBlank { "Android Device" },
                    "androidVersion" to telemetry.androidVersion.take(24).ifBlank { "Android" },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val sev = if (telemetry.batteryPercent <= 20 && !telemetry.charging) {
                ActivitySeverity.WARNING
            } else {
                ActivitySeverity.GOOD
            }
            addActivityLog(
                title = "Device status synced",
                detail = "Battery ${telemetry.batteryPercent}%${if (telemetry.charging) " (charging)" else ""} • ${telemetry.networkType}",
                category = ActivityCategory.STATUS,
                severity = sev
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(
        childName: String,
        deviceName: String,
        dailyLimitMinutes: Long,
        bedtimeEnabled: Boolean,
        bedtimeStart: String,
        bedtimeEnd: String,
        studyModeActive: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val cleanChild = childName.trim().take(40).ifBlank { "My Child" }
            val cleanDevice = deviceName.trim().take(60).ifBlank { "Family Phone" }
            val safeLimit = dailyLimitMinutes.coerceIn(30L, 720L)
            val safeStart = bedtimeStart.takeIf { TIME_REGEX.matches(it) } ?: "21:30"
            val safeEnd = bedtimeEnd.takeIf { TIME_REGEX.matches(it) } ?: "07:00"
            ref.update(
                mapOf(
                    "childName" to cleanChild,
                    "deviceName" to cleanDevice,
                    "dailyLimitMinutes" to safeLimit,
                    "bedtimeEnabled" to bedtimeEnabled,
                    "bedtimeStart" to safeStart,
                    "bedtimeEnd" to safeEnd,
                    "studyModeActive" to studyModeActive,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudyMode(active: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "studyModeActive" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            addActivityLog(
                title = if (active) "Study Focus Mode enabled" else "Study Focus Mode ended",
                detail = if (active) "Entertainment apps paused for focus time." else "Normal schedule resumed.",
                category = ActivityCategory.USAGE,
                severity = if (active) ActivitySeverity.INFO else ActivitySeverity.GOOD
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLocationCheckIn(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        label: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeLabel = label.trim().take(120).ifBlank { "Shared location" }
            ref.update(
                mapOf(
                    "lastCheckInLabel" to safeLabel,
                    "lastLatitude" to latitude.coerceIn(-90.0, 90.0),
                    "lastLongitude" to longitude.coerceIn(-180.0, 180.0),
                    "lastAccuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            addActivityLog(
                title = "Location check-in",
                detail = "$safeLabel (±${accuracyMeters.toInt()}m)",
                category = ActivityCategory.SAFETY,
                severity = ActivitySeverity.GOOD
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAppRule(rule: AppRule): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/app_rules"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(rule.id.ifBlank { rule.packageName })
            val ref = userDoc(uid).collection("app_rules").document(docId)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "appName" to rule.appName.trim().take(80).ifBlank { "App" },
                        "category" to rule.category.trim().take(30).ifBlank { "General" },
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0L, 720L),
                        "usedTodayMinutes" to rule.usedTodayMinutes.coerceIn(0L, 1440L),
                        "blockedDuringBedtime" to rule.blockedDuringBedtime,
                        "allowed" to rule.allowed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "packageName" to rule.packageName.trim().take(150).ifBlank { docId },
                        "appName" to rule.appName.trim().take(80).ifBlank { "App" },
                        "category" to rule.category.trim().take(30).ifBlank { "General" },
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0L, 720L),
                        "usedTodayMinutes" to rule.usedTodayMinutes.coerceIn(0L, 1440L),
                        "blockedDuringBedtime" to rule.blockedDuringBedtime,
                        "allowed" to rule.allowed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppRule(ruleId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/app_rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank())
            val ref = userDoc(uid).collection("app_rules").document(ruleId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSafeZone(
        name: String,
        addressLabel: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Long,
        notifyOnCheckIn: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/safe_zones"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("safe_zones").document()
            path = ref.path
            ref.set(
                mapOf(
                    "name" to name.trim().take(50).ifBlank { "Safe Place" },
                    "addressLabel" to addressLabel.trim().take(120).ifBlank { "Pinned coordinates" },
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "radiusMeters" to radiusMeters.coerceIn(50L, 5000L),
                    "notifyOnCheckIn" to notifyOnCheckIn,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSafeZone(zoneId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/safe_zones/$zoneId"
        return try {
            val uid = requireUserId()
            require(zoneId.isNotBlank())
            val ref = userDoc(uid).collection("safe_zones").document(zoneId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addTrustedContact(
        name: String,
        phone: String,
        relation: String,
        emergency: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trusted_contacts"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            val cleanPhone = phone.trim().take(25)
            val cleanRelation = relation.trim().take(40).ifBlank { "Family" }
            require(cleanName.isNotEmpty()) { "Please enter a contact name." }
            require(cleanPhone.length >= 3) { "Please enter a valid phone number." }
            val ref = userDoc(uid).collection("trusted_contacts").document()
            path = ref.path
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "relation" to cleanRelation,
                    "emergency" to emergency,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrustedContact(contactId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trusted_contacts/$contactId"
        return try {
            val uid = requireUserId()
            require(contactId.isNotBlank())
            val ref = userDoc(uid).collection("trusted_contacts").document(contactId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addActivityLog(
        title: String,
        detail: String,
        category: ActivityCategory,
        severity: ActivitySeverity,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/activity_logs"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("activity_logs").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(80).ifBlank { "Activity" },
                    "detail" to detail.trim().take(240),
                    "category" to category.name,
                    "severity" to severity.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addVaultItem(
        title: String,
        mediaType: VaultMediaType,
        mimeType: String,
        sizeKb: Long,
        localUri: String,
        sharedBy: SharedByRole = SharedByRole.PARENT,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vault_items"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("vault_items").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(80).ifBlank { "Shared File" },
                    "mediaType" to mediaType.name,
                    "mimeType" to mimeType.trim().take(80).ifBlank { "application/octet-stream" },
                    "sizeKb" to sizeKb.coerceIn(0L, 5000000L),
                    "localUri" to localUri.trim().take(500),
                    "sharedBy" to sharedBy.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            addActivityLog(
                title = "Shared to Family Vault",
                detail = "${title.trim().take(60)} (${mediaType.name.lowercase()})",
                category = ActivityCategory.VAULT,
                severity = ActivitySeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultItem(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vault_items/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val ref = userDoc(uid).collection("vault_items").document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeWebFilterSettings(userId: String): Flow<WebFilterSettings> = flow {
        val path = "users/$userId/web_filter_settings/default"
        emitAll(
            userDoc(userId).collection("web_filter_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) WebFilterSettings()
                    else snapshot.toObject(
                        WebFilterSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: WebFilterSettings()
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeWebRules(userId: String): Flow<List<WebFilterRule>> = flow {
        val path = "users/$userId/web_rules"
        emitAll(
            userDoc(userId).collection("web_rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WebFilterRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<WebFilterRule> { it.action != WebFilterAction.BLOCK.name }.thenBy { it.domain })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveWebFilterSettings(
        adultFilterEnabled: Boolean,
        safeSearchEnabled: Boolean,
        blockedCategories: List<String>,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/web_filter_settings/default"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("web_filter_settings").document("default")
            path = ref.path
            val validCats = WebCategory.filterableCategories.map { it.name }.toSet()
            val cleanCats = blockedCategories
                .map { it.uppercase() }
                .filter { it in validCats }
                .distinct()
                .toMutableList()
            if (adultFilterEnabled && "ADULT" !in cleanCats) {
                cleanCats.add(0, "ADULT")
            }
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "adultFilterEnabled" to adultFilterEnabled,
                        "safeSearchEnabled" to safeSearchEnabled,
                        "blockedCategories" to cleanCats,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "adultFilterEnabled" to adultFilterEnabled,
                        "safeSearchEnabled" to safeSearchEnabled,
                        "blockedCategories" to cleanCats,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertWebRule(
        domain: String,
        label: String,
        category: WebCategory,
        action: WebFilterAction,
        source: WebRuleSource = WebRuleSource.PARENT,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/web_rules"
        return try {
            val uid = requireUserId()
            val cleanDomain = com.example.ai.GeminiSafetyAssistant.normalizeDomain(domain)
            require(cleanDomain.length >= 3) { "Please enter a valid domain name." }
            val docId = sanitizeDocId(cleanDomain)
            val ref = userDoc(uid).collection("web_rules").document(docId)
            path = ref.path
            val cleanLabel = label.trim().take(80).ifBlank { category.displayLabel }
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "label" to cleanLabel,
                        "category" to category.name,
                        "action" to action.name,
                        "source" to source.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "domain" to cleanDomain,
                        "label" to cleanLabel,
                        "category" to category.name,
                        "action" to action.name,
                        "source" to source.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            addActivityLog(
                title = if (action == WebFilterAction.BLOCK) "Website blocked" else "Website allowed",
                detail = "$cleanDomain (${category.displayLabel})",
                category = ActivityCategory.SAFETY,
                severity = if (action == WebFilterAction.BLOCK) ActivitySeverity.INFO else ActivitySeverity.GOOD
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWebRule(ruleId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/web_rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank())
            val ref = userDoc(uid).collection("web_rules").document(ruleId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120).ifBlank { "app_rule" }

    companion object {
        private val TIME_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    }
}
