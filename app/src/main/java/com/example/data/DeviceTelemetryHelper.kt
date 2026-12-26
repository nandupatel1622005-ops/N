package com.example.data

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import kotlin.math.roundToInt

object DeviceTelemetryHelper {

    fun collectTelemetry(context: Context): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val networkType = readNetworkType(context)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalBytes = statFs.totalBytes.toDouble()
        val availBytes = statFs.availableBytes.toDouble()
        val totalGb = (totalBytes / 1_073_741_824.0).coerceAtLeast(1.0)
        val usedGb = ((totalBytes - availBytes) / 1_073_741_824.0).coerceIn(0.0, totalGb)

        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        val fullModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

        return DeviceTelemetry(
            batteryPercent = batteryPct,
            charging = isCharging,
            networkType = networkType,
            storageUsedGb = ((usedGb * 10).roundToInt()) / 10.0,
            storageTotalGb = ((totalGb * 10).roundToInt()) / 10.0,
            deviceModel = fullModel,
            androidVersion = "Android ${Build.VERSION.RELEASE}",
        )
    }

    private fun readNetworkType(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "Offline"
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun readInstalledAppsAndUsage(context: Context): List<InstalledAppUsage> {
        val pm = context.packageManager
        val usageByPackage = if (hasUsageAccess(context)) {
            readTodayUsageMinutes(context)
        } else {
            emptyMap()
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seen = mutableSetOf<String>()
        val results = mutableListOf<InstalledAppUsage>()

        for (resolveInfo in resolvedApps) {
            val pkg = resolveInfo.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val appName = resolveInfo.loadLabel(pm).toString().ifBlank { pkg.substringAfterLast('.') }
            val appInfo = resolveInfo.activityInfo?.applicationInfo
            val categoryLabel = categorizeApp(appInfo, pkg)
            val usedMins = usageByPackage[pkg] ?: 0
            results.add(
                InstalledAppUsage(
                    packageName = pkg,
                    appName = appName,
                    category = categoryLabel,
                    usedTodayMinutes = usedMins,
                )
            )
        }

        return results.sortedWith(compareByDescending<InstalledAppUsage> { it.usedTodayMinutes }.thenBy { it.appName.lowercase() })
    }

    private fun readTodayUsageMinutes(context: Context): Map<String, Int> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return emptyMap()
        return stats
            .groupBy { it.packageName }
            .mapValues { (_, list) ->
                (list.sumOf { it.totalTimeInForeground } / 60_000L).toInt().coerceIn(0, 1440)
            }
    }

    private fun categorizeApp(appInfo: ApplicationInfo?, pkg: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return "Games"
                ApplicationInfo.CATEGORY_VIDEO -> return "Video"
                ApplicationInfo.CATEGORY_AUDIO -> return "Audio"
                ApplicationInfo.CATEGORY_SOCIAL -> return "Social"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return "Study"
                ApplicationInfo.CATEGORY_IMAGE -> return "Media"
                ApplicationInfo.CATEGORY_NEWS -> return "News"
                ApplicationInfo.CATEGORY_MAPS -> return "Maps"
            }
        }
        val lower = pkg.lowercase()
        return when {
            lower.contains("youtube") || lower.contains("netflix") || lower.contains("video") -> "Video"
            lower.contains("chrome") || lower.contains("browser") -> "Browser"
            lower.contains("game") || lower.contains("play") -> "Games"
            lower.contains("calc") || lower.contains("docs") || lower.contains("notes") -> "Study"
            lower.contains("camera") || lower.contains("photo") || lower.contains("gallery") -> "Media"
            else -> "General"
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val priority = if (hasFine) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val cts = CancellationTokenSource()
        return try {
            client.getCurrentLocation(priority, cts.token).await() ?: client.lastLocation.await()
        } catch (_: Exception) {
            try {
                client.lastLocation.await()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun findMatchingSafeZone(
        latitude: Double,
        longitude: Double,
        zones: List<SafeZone>,
    ): SafeZone? {
        val result = FloatArray(1)
        return zones.firstOrNull { zone ->
            Location.distanceBetween(latitude, longitude, zone.latitude, zone.longitude, result)
            result[0] <= zone.radiusMeters.toFloat()
        }
    }

    fun queryUriMetadata(context: Context, uri: android.net.Uri): Triple<String, String, Long> {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Shared File"
        var sizeBytes = 0L
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
        return Triple(displayName, mime, (sizeBytes / 1024L).coerceAtLeast(1L))
    }
}
