package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Tes NowProvider (issue #167): sebelumnya provider ini tanpa tes
// sama sekali. Permukaan murninya tipis (sisanya jaringan sesi),
// jadi yang dikunci adalah kontrak tanpa jaringannya.
class NowProviderTest : TesZonaUtc() {

    @Test
    fun tanpaPilihanDomain() {
        assertTrue(NowProvider().domains().isEmpty())
    }

    @Test
    fun alamatCustomDitolak() {
        try {
            NowProvider().alamatCustom("siapa", "tempmail.now")
            fail("alamatCustom harus menolak")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("tidak mendukung"))
        }
    }

    @Test
    fun keadaanAwalKosong() {
        val p = NowProvider()
        assertNull(p.alamatAktif())
        assertNull(p.alamatServer())
        assertEquals("now", p.id)
    }

    @Test
    fun waktuTampilMenormalkanIsoDanMenjagaBentukAsing() {
        // Issue #206: stempel ISO UTC tampil sebagai waktu lokal
        // (zona dipatok UTC oleh kelas dasar TesZonaUtc); bentuk
        // tak dikenal lolos apa adanya.
        assertEquals("2026-11-28 21:10", NowProvider.waktuTampil("2026-11-28T21:10:49Z"))
        assertEquals("kemarin sore", NowProvider.waktuTampil("kemarin sore"))
    }
}
