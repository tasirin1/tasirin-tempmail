package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji komposisi alamat + pembersih pengirim + format waktu
// Catchmail — bagian murni yang tidak menyentuh jaringan/org.json,
// pola KittenProviderTest.
class CatchmailProviderTest : TesZonaUtc() {


    private val p = CatchmailProvider()

    @Test
    fun daftarDomainCatchmail() {
        assertEquals(
            listOf("catchmail.io", "mailistry.com", "zeppost.com"),
            p.domains()
        )
    }

    @Test
    fun alamatAcakMengikutiDomainPilihan() {
        repeat(25) {
            val alamat = p.alamatAcak(null)
            // Tanpa pilihan: domain ACAK dari daftar resmi
            // (issue #228, seragam dengan PlusProvider).
            assertTrue(alamat.substringAfter("@") in p.domains())
            assertTrue(alamat.substringBefore("@").isNotEmpty())
        }
        assertEquals("zeppost.com", p.alamatAcak("zeppost.com").substringAfter("@"))
        // Pilihan domain sisa layanan lain jatuh ke domain acak resmi.
        assertTrue(
            p.alamatAcak("mailto.plus").substringAfter("@") in p.domains()
        )
    }

    @Test
    fun alamatCustomMerangkaiNamaDanDomain() {
        assertEquals("budi@mailistry.com", p.alamatCustom("budi", "mailistry.com"))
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
    fun pengirimKurungSudutDibersihkan() {
        // Bentuk persis dari email uji sungguhan 2026-11-28.
        assertEquals(
            "juliustasirin@gmail.com",
            CatchmailProvider.bersihkanPengirim("<juliustasirin@gmail.com>")
        )
        // Issue #272: nama tampil dipertahankan (konvensi #182).
        assertEquals(
            "Nama Tampil <a@b.com>",
            CatchmailProvider.bersihkanPengirim("Nama Tampil <a@b.com>")
        )
        assertEquals("a@b.com", CatchmailProvider.bersihkanPengirim("a@b.com"))
        // Issue #275: kutip penutup nama tanpa kutip pembuka utuh.
        assertEquals(
            "Bank \"BCA\" <a@b.com>",
            CatchmailProvider.bersihkanPengirim("Bank \"BCA\" <a@b.com>")
        )
        assertEquals(
            "Nama <a@b.com>",
            CatchmailProvider.bersihkanPengirim("\"Nama\" <a@b.com>")
        )
        // Issue #276: alamat kosong di kurung -> nama saja.
        assertEquals("Sistem", CatchmailProvider.bersihkanPengirim("Sistem <>"))
        // Issue #284: kutip tepi tunggal tak berpasangan dikupas.
        assertEquals(
            "Bank BCA <a@b.com>",
            CatchmailProvider.bersihkanPengirim("\"Bank BCA <a@b.com>")
        )
        assertEquals("a@b.com", CatchmailProvider.bersihkanPengirim("\" <a@b.com>"))
        // Issue #285: kurung kosong tanpa nama -> kosong.
        assertEquals("", CatchmailProvider.bersihkanPengirim("<>"))
        // Issue #288: kutip tunggal di TENGAH nama dibiarkan.
        assertEquals(
            "A\"B <a@b.com>",
            CatchmailProvider.bersihkanPengirim("A\"B <a@b.com>")
        )
        // Issue #289: nama berlapis kutip dibiarkan apa adanya.
        assertEquals(
            "\"\"\" <a@b.com>",
            CatchmailProvider.bersihkanPengirim("\"\"\" <a@b.com>")
        )
        assertEquals("", CatchmailProvider.bersihkanPengirim(""))
    }

    @Test
    fun waktuLokalDariIsoBerpecahanMikro() {
        // Stempel persis email uji sungguhan (14:03 UTC = 21:03 WIB);
        // formatnya tanggal + jam:menit, harinya tetap 2026-11-28.
        val teks = CatchmailProvider.waktuLokal("2026-11-28T14:03:49.753000+00:00")
        assertTrue(teks.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
        assertTrue(teks.startsWith("2026-11-28"))
    }

    @Test
    fun waktuLokalTidakSahKosong() {
        assertEquals("", CatchmailProvider.waktuLokal(""))
        assertEquals("", CatchmailProvider.waktuLokal("bukan tanggal"))
    }
}
