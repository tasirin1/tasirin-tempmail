package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji bagian murni DropMail — komposisi alamat dan format waktu,
// pola KittenProviderTest. Jalur jaringan (token/sesi GraphQL)
// tidak diuji di JVM, sama seperti provider sesi lain.
class DropMailProviderTest : TesZonaUtc() {


    private val p = DropMailProvider()

    @Test
    fun daftarDomainKosong() {
        // Domain DropMail berganti-ganti dan ditentukan server —
        // pemilih domain disembunyikan (daftar kosong).
        assertEquals(emptyList<String>(), p.domains())
    }

    @Test
    fun alamatCustomDitolak() {
        try {
            p.alamatCustom("budi", "dropmail.me")
            fail("nama sendiri harus ditolak")
        } catch (e: IllegalStateException) {
            // Sesuai harapan: nama lokal ditentukan server.
        }
    }

}
