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

}
