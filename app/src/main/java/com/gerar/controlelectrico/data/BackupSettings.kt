package com.gerar.controlelectrico.data

import com.gerar.controlelectrico.domain.AppSettings
import org.json.JSONObject

internal object BackupSettings {
    fun parse(value: JSONObject): AppSettings = AppSettings(
        igvRate = value.optDouble("igvRate", 0.18),
        roundUpToTenth = value.optBoolean("roundUpToTenth", true),
        supplyAlias = value.optString("supplyAlias"),
        accountHolder = value.optString("accountHolder"),
        monthlyReminderEnabled = value.optBoolean("monthlyReminderEnabled", false),
        reminderDay = value.optInt("reminderDay", 25).coerceIn(1, 28),
        googleSheetId = value.optString("googleSheetId"),
        googleSheetName = value.optString("googleSheetName"),
        googleSheetUpdatedAt = value.optString("googleSheetUpdatedAt"),
        updateRepositoryUrl = value.optString("updateRepositoryUrl", AppSettings().updateRepositoryUrl)
    )
}
