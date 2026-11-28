package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Tes KotakIsi (issue #167): cache bersama provider sesi ini
// sebelumnya tanpa tes, padahal invariant tukar-atomiknya dijaga
// banyak issue (#40/#43/#90).
class KotakIsiTest {

    private fun detail(subjek: String) =
        MailDetail(from = "a@b.c", subject = subjek, date = "2026-11-28 21:10", text = "isi")

    @Test
    fun taruhDanAmbil() {
        val k = KotakIsi()
        assertNull(k["1"])
        k.taruh("1", detail("satu"))
        assertEquals("satu", k["1"]?.subject)
        // Taruh id yang sama menimpa, bukan menggandakan.
        k.taruh("1", detail("satu-baru"))
        assertEquals("satu-baru", k["1"]?.subject)
    }

    @Test
    fun gantiSemuaMembuangEntriLama() {
        val k = KotakIsi()
        k.taruh("lama", detail("lama"))
        k.gantiSemua(mapOf("baru" to detail("baru")))
        assertNull(k["lama"])
        assertEquals("baru", k["baru"]?.subject)
    }

    @Test
    fun buangSatuDanKosongkan() {
        val k = KotakIsi()
        k.taruh("1", detail("satu"))
        k.taruh("2", detail("dua"))
        k.buang("1")
        assertNull(k["1"])
        assertEquals("dua", k["2"]?.subject)
        k.kosongkan()
        assertNull(k["2"])
    }
}
