package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji bagian murni ThrowawayMail: tampilan pengirim + format
// waktu. Komposisi alamat ditentukan server (diuji jaringan saat
// verifikasi langsung), jadi yang dikunci di sini hanya helper
// murni — pola CatchmailProviderTest.
class ThrowawayProviderTest {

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

    private val p = ThrowawayProvider()

    @Test
    fun tanpaPilihanDomainDanTanpaNamaSendiri() {
        assertEquals(emptyList<String>(), p.domains())
        try {
            p.alamatCustom("budi", "throwawaymail.app")
            fail("nama sendiri harus ditolak")
        } catch (e: IllegalStateException) {
            // Sesuai harapan: alamat ditentukan server.
        }
    }

    @Test
    fun tampilPengirimNamaDidahulukan() {
        assertEquals(
            "Budi <budi@contoh.com>",
            ThrowawayProvider.tampilPengirim("Budi", "budi@contoh.com")
        )
        // Bentuk persis email uji sungguhan 2026-11-29: from_name
        // null/kosong, from_address terisi.
        assertEquals(
            "juliustasirin@gmail.com",
            ThrowawayProvider.tampilPengirim("", "juliustasirin@gmail.com")
        )
        assertEquals("", ThrowawayProvider.tampilPengirim("", ""))
    }

    @Test
    fun waktuLokalDariIsoBerpecahanMikro() {
        // Stempel persis email uji sungguhan (21:10 UTC = 04:10 WIB).
        val teks = ThrowawayProvider.waktuLokal("2026-11-28T21:10:50.943931+00:00")
        assertTrue(teks.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
        assertTrue(teks.startsWith("2026-11-28"))
    }

    @Test
    fun waktuLokalTidakSahKosong() {
        assertEquals("", ThrowawayProvider.waktuLokal(""))
        assertEquals("", ThrowawayProvider.waktuLokal("bukan tanggal"))
    }
}
