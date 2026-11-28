package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji komposisi alamat + format waktu Restmail — bagian murni
// yang tidak menyentuh jaringan/org.json, pola CatchmailProviderTest.
class RestmailProviderTest : TesZonaUtc() {


    private val p = RestmailProvider()

    @Test
    fun daftarDomainRestmail() {
        assertEquals(listOf("restmail.net"), p.domains())
    }

    @Test
    fun alamatAcakMemakaiDomainRestmail() {
        repeat(25) {
            val alamat = p.alamatAcak(null)
            assertEquals("restmail.net", alamat.substringAfter("@"))
            assertTrue(alamat.substringBefore("@").isNotEmpty())
        }
    }

    @Test
    fun alamatCustomMerangkaiNamaDanDomain() {
        assertEquals("budi@restmail.net", p.alamatCustom("budi", "restmail.net"))
    }

    @Test
    fun alamatCustomDomainAsingDitolak() {
        try {
            p.alamatCustom("budi", "mailto.plus")
            fail("domain asing harus ditolak")
        } catch (e: IllegalStateException) {
            // Sesuai harapan (pola issue #62).
        }
    }

    @Test
    fun waktuLokalDariIsoZulu() {
        // Stempel persis email uji sungguhan 2026-11-29
        // (21:10 UTC = 04:10 WIB); harinya tetap 2026-11-28 UTC.
        val teks = RestmailProvider.waktuLokal("2026-11-28T21:10:49.000Z")
        assertTrue(teks.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
        assertTrue(teks.startsWith("2026-11-28"))
    }

    @Test
    fun waktuLokalTidakSahKosong() {
        assertEquals("", RestmailProvider.waktuLokal(""))
        assertEquals("", RestmailProvider.waktuLokal("bukan tanggal"))
    }
}
