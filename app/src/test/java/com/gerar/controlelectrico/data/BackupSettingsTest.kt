package com.gerar.controlelectrico.data

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupSettingsTest {
    @Test fun restoresBillingSettingsIncludingZeroIgv() {
        val settings = BackupSettings.parse(JSONObject("""{"igvRate":0,"roundUpToTenth":false,"supplyAlias":"Casa, segundo piso","accountHolder":"María","reminderDay":15}"""))
        assertEquals(0.0, settings.igvRate, 0.000001)
        assertFalse(settings.roundUpToTenth)
        assertEquals("Casa, segundo piso", settings.supplyAlias)
        assertEquals("María", settings.accountHolder)
        assertEquals(15, settings.reminderDay)
    }
}
