package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Tes parser waktu bersama WaktuIso (issue #164): satu implementasi
// untuk semua provider. Muatan contoh adalah stempel ASLI yang
// tertangkap dari email uji tiap layanan.
class WaktuIsoTest {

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

    @Test
    fun `urai menerima offset dengan pecahan mikro`() {
        // Catchmail / ThrowawayMail: pecahan 6 digit + offset.
        val hasil = WaktuIso.urai("2026-11-28T14:03:49.753000+00:00")
        assertTrue(hasil.startsWith("2026-11-28"))
        assertTrue(hasil.endsWith("14:03"))
    }

    @Test
    fun `urai menerima zulu dengan pecahan`() {
        // Restmail / Mailcat: akhiran Z.
        val hasil = WaktuIso.urai("2026-11-28T21:10:49.000Z")
        assertTrue(hasil.startsWith("2026-11-28"))
        assertTrue(hasil.endsWith("21:10"))
    }

    @Test
    fun `urai menerima offset tanpa pecahan`() {
        val hasil = WaktuIso.urai("2026-11-25T11:43:07+00:00")
        assertTrue(hasil.endsWith("11:43"))
    }

    @Test
    fun `urai menolak nilai tidak sah jadi teks kosong`() {
        assertEquals("", WaktuIso.urai(""))
        assertEquals("", WaktuIso.urai("bukan-tanggal"))
        // Tanggal mustahil ditolak (tidak longgar), bukan digulirkan.
        assertEquals("", WaktuIso.urai("2026-13-40T25:61:61Z"))
    }

    @Test
    fun `uraiUtc membaca created_at tempmail-is sebagai UTC`() {
        val hasil = WaktuIso.uraiUtc("2026-11-28T21:10:49.000Z")
        assertTrue(hasil.startsWith("2026-11-28"))
        assertTrue(hasil.endsWith("21:10"))
        assertEquals("", WaktuIso.uraiUtc(""))
        assertEquals("", WaktuIso.uraiUtc("2026-13-01T00:00:00"))
    }

    @Test
    fun offsetTakLazimDitolakBukanDibacaLokal() {
        // Issue #203: "+0000" tanpa titik dua tidak boleh terurai
        // sebagian lalu dibaca sebagai waktu lokal perangkat.
        assertEquals("", WaktuIso.urai("2026-11-28T21:10:49+0000"))
        assertEquals(Long.MIN_VALUE, WaktuIso.keEpochMillis("2026-11-28T21:10:49+0000"))
    }
}
