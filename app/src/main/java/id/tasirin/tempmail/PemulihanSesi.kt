package id.tasirin.tempmail

// Kerangka pemulihan sesi bersama provider berbasis sesi
// (issue #165) — sebelumnya blok coba-pulih-laporkan disalin nyaris
// verbatim di tempmail.is, tempmail.now, dan DropMail, dan riwayat
// repo menunjukkan perbaikan pola ini harus ditempel satu-satu per
// provider (#80, #91, #106, #108). Mekanisme sesi tiap layanan
// tetap milik provider masing-masing (gerbang sinyal, reset, dan
// cara mengambil); kerangka ini hanya menjalankan urutannya:
//   ambil -> gagal dengan sinyal sesi mati -> reset -> ambil
//   sekali lagi -> laporkan alamat baru ke UI (juga bila pemulihan
//   ikut gagal, pola issue #106).
// Wajib dipanggil sambil memegang kunci sesi provider pemanggil.
internal object PemulihanSesi {

    // Kode HTTP dari pesan pengecualian berbentuk "... HTTP <kode>".
    fun kodeHttp(pesan: String?): Int? =
        Regex("HTTP (\\d+)").find(pesan ?: "")
            ?.groupValues?.get(1)?.toIntOrNull()

    fun <T> jalankan(
        alamatDiminta: String,
        sinyalMati: (IllegalStateException) -> Boolean,
        reset: (IllegalStateException) -> Unit,
        alamatAktif: () -> String,
        laporAlamatBaru: (String) -> Unit,
        ambil: (dariPemulihan: Boolean) -> T
    ): T {
        try {
            return ambil(false)
        } catch (e: IllegalStateException) {
            if (!sinyalMati(e)) throw e
            reset(e)
            try {
                val hasil = ambil(true)
                laporkan(alamatDiminta, alamatAktif, laporAlamatBaru)
                return hasil
            } catch (e2: Exception) {
                // Pemulihan ikut gagal (issue #106): sesi baru mungkin
                // sudah terbentuk di tengah jalan — laporkan
                // penyimpangan alamatnya sebelum melempar, supaya UI
                // menyelaraskan alamat pada polling sukses berikutnya.
                laporkan(alamatDiminta, alamatAktif, laporAlamatBaru)
                throw e2
            }
        }
    }

    private fun laporkan(
        alamatDiminta: String,
        alamatAktif: () -> String,
        laporAlamatBaru: (String) -> Unit
    ) {
        val aktif = alamatAktif()
        if (aktif.isNotBlank() && aktif != alamatDiminta) {
            laporAlamatBaru(aktif)
        }
    }
}
