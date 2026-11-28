package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Tes kontrak antar-provider (issue #217): warisanSesuaiDomain di
// MainActivity bertumpu pada janji bahwa domains() provider
// TANPA SESI adalah daftar lokal konstan tak-kosong yang aman
// dipanggil dari thread UI. Tes ini menegakkan janji itu —
// provider tanpa sesi baru yang domains()-nya dinamis/kosong
// gagal di sini, bukan diam-diam memakan alamat tersimpan
// pengguna.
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
        }
    }
}
