package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji bagian murni Mailcat: format waktu. Alamat + token
// ditentukan server (diuji jaringan saat verifikasi langsung),
// jadi yang dikunci di sini hanya helper murni — pola
// CatchmailProviderTest.
class MailcatProviderTest {

    // waktuLokal memformat ke zona waktu perangkat; tanggal yang
    // ditegaskan tes dihitung dalam UTC, jadi patok zona selama tes
    // berjalan (issue #166 — tanpa ini tes gagal di mesin WIB).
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

    private val p = MailcatProvider()

    @Test
    fun tanpaPilihanDomainDanTanpaNamaSendiri() {
        assertEquals(emptyList<String>(), p.domains())
        try {
            p.alamatCustom("budi", "mailcat.ai")
            fail("nama sendiri harus ditolak")
        } catch (e: IllegalStateException) {
            // Sesuai harapan: alamat ditentukan server.
        }
    }

    @Test
    fun waktuLokalDariIsoZulu() {
        // Stempel persis email uji sungguhan 2026-11-29
        // (21:10 UTC = 04:10 WIB); harinya tetap 2026-11-28 UTC.
        val teks = MailcatProvider.waktuLokal("2026-11-28T21:10:50.623Z")
        assertTrue(teks.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
        assertTrue(teks.startsWith("2026-11-28"))
    }

    @Test
    fun waktuLokalTidakSahKosong() {
        assertEquals("", MailcatProvider.waktuLokal(""))
        assertEquals("", MailcatProvider.waktuLokal("bukan tanggal"))
    }
}
