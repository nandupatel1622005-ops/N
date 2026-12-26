package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generateReportFile(
        context: Context,
        profile: FamilyProfile,
        appRules: List<AppRule>,
        safeZones: List<SafeZone>,
        contacts: List<TrustedContact>,
        logs: List<ActivityLog>,
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val outFile = File(reportsDir, "Nandu_Wellbeing_Report_$fileStamp.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val tealColor = Color.rgb(15, 106, 95)
        val charcoal = Color.rgb(17, 32, 28)
        val muted = Color.rgb(82, 102, 96)
        val mintBg = Color.rgb(223, 242, 236)
        val lineColor = Color.rgb(212, 223, 219)

        val headerBgPaint = Paint().apply { color = tealColor }
        canvas.drawRect(0f, 0f, 595f, 106f, headerBgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mintBg
            textSize = 11.5f
        }
        canvas.drawText("Nandu Family Wellbeing Report", 36f, 50f, titlePaint)
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        canvas.drawText("Transparent parental control summary • Generated $dateText", 36f, 76f, subtitlePaint)

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tealColor
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = charcoal
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 10f
        }
        val dividerPaint = Paint().apply {
            color = lineColor
            strokeWidth = 1f
        }
        val boxPaint = Paint().apply { color = mintBg }

        var y = 136f

        // Profile summary box
        canvas.drawRoundRect(36f, y - 16f, 559f, y + 66f, 12f, 12f, boxPaint)
        canvas.drawText("Child Profile: ${profile.childName}", 52f, y + 4f, sectionPaint)
        canvas.drawText("Device: ${profile.deviceName} (${profile.deviceModel}, ${profile.androidVersion})", 52f, y + 24f, bodyPaint)
        val limitHours = profile.dailyLimitMinutes / 60
        val limitMins = profile.dailyLimitMinutes % 60
        canvas.drawText(
            "Daily Limit: ${limitHours}h ${limitMins}m  •  Bedtime: ${if (profile.bedtimeEnabled) "${profile.bedtimeStart} - ${profile.bedtimeEnd}" else "Off"}  •  Study Mode: ${if (profile.studyModeActive) "Active" else "Off"}",
            52f, y + 44f, bodyPaint
        )
        y += 96f

        // Device status
        canvas.drawText("1. Device Status", 36f, y, sectionPaint)
        y += 18f
        canvas.drawText(
            "Battery: ${profile.batteryPercent}% (${if (profile.charging) "Charging" else "Unplugged"})   |   Network: ${profile.networkType}   |   Storage: ${String.format(Locale.US, "%.1f", profile.storageUsedGb)} / ${String.format(Locale.US, "%.1f", profile.storageTotalGb)} GB",
            36f, y, bodyPaint
        )
        y += 16f
        val checkInText = if (profile.lastLatitude != null && profile.lastLongitude != null) {
            "Last Check-In: ${profile.lastCheckInLabel ?: "Recorded"} (${String.format(Locale.US, "%.4f", profile.lastLatitude)}, ${String.format(Locale.US, "%.4f", profile.lastLongitude)})"
        } else {
            "Last Check-In: No foreground location check-in recorded yet"
        }
        canvas.drawText(checkInText, 36f, y, mutedPaint)
        y += 18f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // App usage & rules
        canvas.drawText("2. App Limits & Today's Usage (${appRules.size} rules)", 36f, y, sectionPaint)
        y += 18f
        if (appRules.isEmpty()) {
            canvas.drawText("No per-app rules configured yet.", 36f, y, mutedPaint)
            y += 18f
        } else {
            appRules.take(8).forEach { rule ->
                val status = if (!rule.allowed) "Paused" else if (rule.blockedDuringBedtime) "Bedtime lock" else "Allowed"
                canvas.drawText(
                    "• ${rule.appName.take(28)} (${rule.category}) — ${rule.usedTodayMinutes}m used / ${rule.dailyLimitMinutes}m limit [$status]",
                    40f, y, bodyPaint
                )
                y += 16f
            }
        }
        y += 10f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // Safe zones
        canvas.drawText("3. Safe Zones (${safeZones.size})", 36f, y, sectionPaint)
        y += 18f
        if (safeZones.isEmpty()) {
            canvas.drawText("No safe zones added yet.", 36f, y, mutedPaint)
            y += 18f
        } else {
            safeZones.take(5).forEach { zone ->
                canvas.drawText(
                    "• ${zone.name} — ${zone.addressLabel} (${zone.radiusMeters}m radius)",
                    40f, y, bodyPaint
                )
                y += 16f
            }
        }
        y += 10f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // Trusted contacts
        canvas.drawText("4. Trusted Family Contacts (${contacts.size})", 36f, y, sectionPaint)
        y += 18f
        if (contacts.isEmpty()) {
            canvas.drawText("No emergency contacts saved yet.", 36f, y, mutedPaint)
            y += 18f
        } else {
            contacts.take(5).forEach { c ->
                val tag = if (c.emergency) " [Emergency]" else ""
                canvas.drawText("• ${c.name} (${c.relation}) — ${c.phone}$tag", 40f, y, bodyPaint)
                y += 16f
            }
        }
        y += 10f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 24f

        // Recent activity logs
        canvas.drawText("5. Recent Activity & Safety Alerts", 36f, y, sectionPaint)
        y += 18f
        if (logs.isEmpty()) {
            canvas.drawText("No recent activity logs.", 36f, y, mutedPaint)
        } else {
            logs.take(10).forEach { log ->
                if (y > 790f) return@forEach
                canvas.drawText("• [${log.category}] ${log.title}: ${log.detail.take(64)}", 40f, y, bodyPaint)
                y += 16f
            }
        }

        // Footer
        canvas.drawText(
            "Consent-based wellbeing report created by Nandu. Covert keylogging, hidden apps, and chat interception are excluded.",
            36f, 816f, mutedPaint
        )

        doc.finishPage(page)
        FileOutputStream(outFile).use { stream ->
            doc.writeTo(stream)
        }
        doc.close()
        return outFile
    }
}
