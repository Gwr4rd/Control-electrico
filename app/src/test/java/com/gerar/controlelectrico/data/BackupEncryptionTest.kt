package com.gerar.controlelectrico.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupEncryptionTest {
    @Test fun readsLegacyAndroidAndWebBackupsWithTheirOwnKdfIterations() {
        for (iterations in listOf(120000, 180000)) {
            val json = javaClass.getResource("/protected-$iterations.json")!!.readText()
            val restored = JSONObject(BackupEncryption.decrypt(JSONObject(json), "prueba-123"))
            assertEquals("U01", restored.getJSONArray("users").getJSONObject(0).getString("userId"))
        }
    }
    @Test fun encryptDecryptRoundTripPreservesUnicode() {
        val original = "{\"name\":\"María, Perú\"}"
        val envelope = JSONObject(BackupEncryption.encrypt(original, "prueba-123"))
        assertEquals(180000, envelope.getInt("iterations"))
        assertEquals(original, BackupEncryption.decrypt(envelope, "prueba-123"))
    }
    @Test(expected = javax.crypto.AEADBadTagException::class)
    fun wrongPasswordCannotRestoreData() {
        val envelope = JSONObject(BackupEncryption.encrypt("{}", "prueba-123"))
        BackupEncryption.decrypt(envelope, "incorrecta")
    }
}
