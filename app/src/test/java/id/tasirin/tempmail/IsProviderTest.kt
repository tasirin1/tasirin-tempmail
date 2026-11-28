package id.tasirin.tempmail

import org.junit.Assert.assertTrue
import org.junit.Test

// Tes IsProvider (issue #167): sebelumnya provider 379 baris ini
// tanpa tes sama sekali. Yang diuji di sini permukaan murninya —
// penguraian waktu created_at (UTC dari server).
class IsProviderTest : TesZonaUtc() {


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
