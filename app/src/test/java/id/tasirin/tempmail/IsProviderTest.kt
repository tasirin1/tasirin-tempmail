package id.tasirin.tempmail

import org.junit.Assert.assertTrue
import org.junit.Test

// Tes IsProvider (issue #167): sebelumnya provider 379 baris ini
// tanpa tes sama sekali. Yang diuji di sini permukaan murninya —
// penguraian waktu created_at (UTC dari server).
class IsProviderTest {

    // Patok zona UTC seperti tes waktu lain (issue #166).
    private var zonaAsal: java.util.TimeZone? = null

    @org.junit.Before
    fun patokZonaUtc() {
        zonaAsal = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
    }

    @org.junit.After
    fun kembalikanZona() {
        zonaAsal?.let { java.util.TimeZone.setDefault(it) }
    }

    @Test
    fun waktuLokalDariCreatedAtUtc() {
        val hasil = IsProvider.waktuLokal("2026-11-28T21:10:49.000Z")
        assertTrue(hasil.startsWith("2026-11-28"))
        assertTrue(hasil.endsWith("21:10"))
    }

    @Test
    fun waktuLokalTanpaAkhiranZ() {
        val hasil = IsProvider.waktuLokal("2026-11-28T14:03:49")
        assertTrue(hasil.endsWith("14:03"))
    }
}
