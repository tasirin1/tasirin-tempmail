package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Tes kontrak antar-provider (issue #217, diperkuat #230):
// warisanSesuaiDomain di MainActivity bertumpu pada janji bahwa
// domains() provider TANPA SESI adalah daftar lokal konstan
// tak-kosong yang aman dipanggil dari thread UI.
//
// Yang dibuktikan tes ini: tak-kosong, stabil antar-panggilan,
// dan — lewat instance BARU — tidak bergantung pada keadaan
// yang dibangun panggilan sebelumnya (pola "fetch pertama lalu
// cache" akan memberi daftar kosong/berbeda pada instance
// segar). Yang TIDAK bisa dibuktikan tes unit: bahwa
// implementasinya benar-benar tanpa jaringan — itu dijaga
// komentar kontrak di MailProvider.domains() dan telaah kode.
class MailProviderKontrakTest {

    @Test
    fun providerTanpaSesiDomainsKonstanTakKosong() {
        val tanpaSesi = Layanan.semua.filter { it.tanpaSesi }
        assertTrue("harus ada provider tanpa sesi", tanpaSesi.isNotEmpty())
        for (p in tanpaSesi) {
            val pertama = p.domains()
            assertTrue("domains() ${p.id} tidak boleh kosong", pertama.isNotEmpty())
            assertEquals(
                "domains() ${p.id} harus konstan antar-panggilan",
                pertama, p.domains()
            )
            val segar = p.javaClass.getDeclaredConstructor()
                .apply { isAccessible = true }.newInstance()
            assertEquals(
                "domains() ${p.id} pada instance segar harus sama " +
                    "(tidak boleh bergantung keadaan/fetch sebelumnya)",
                pertama, segar.domains()
            )
        }
    }
}
