package id.tasirin.tempmail

import org.json.JSONArray
import org.json.JSONObject

// Layanan ThrowawayMail (throwawaymail.app) — API JSON berbasis
// kotak surat (terverifikasi langsung 2026-11-29, termasuk email
// uji yang tiba dan terbaca isinya):
//   POST /api/mailboxes {} -> {mailbox_id, address, expires_at}
//     Alamat ditentukan server (tiga kata acak @throwawaymail.app),
//     jadi nama sendiri tidak didukung. Kotak berumur ±10 menit;
//     sesudah mati server menjawab 404 dan provider membuat kotak
//     baru + melaporkannya lewat alamatServer() (pola pemulihan
//     DropMail issue #80/#106).
//   GET /api/mailboxes/<id>/messages
//     -> [{message_id, from_address, from_name, subject,
//          received_at, size, read}]
//   GET /api/mailboxes/<id>/messages/<message_id>
//     -> rincian yang sama + text + html.
class ThrowawayProvider : MailProvider {

    override val id = "throwaway"
    override val nama = "throwawaymail.app"
    override val tanpaSesi = false
    override val bisaCustom = false

    private val http = HttpSesi()

    // Kunci keadaan sesi (singleton disentuh banyak thread).
    private val kunciSesi = Any()

    @Volatile
    private var kotakId: String = ""
    @Volatile
    private var alamatAktif: String = ""
    // Ditulis thread latar, dibaca UI thread lewat alamatServer().
    @Volatile
    private var alamatDariServer: String? = null

    // Urai JSON dengan pesan yang bisa dipahami pengguna — respons
    // non-JSON (halaman perantara) tidak boleh bocor sebagai
    // JSONException mentah (pola issue #55/#88).
    private fun uraiJson(body: String): JSONObject {
        return try {
            JSONObject(body)
        } catch (e: Exception) {
            throw IllegalStateException("ThrowawayMail: respons bukan JSON (mungkin halaman perantara)")
        }
    }

    private fun uraiJsonArray(body: String): JSONArray {
        return try {
            JSONArray(body)
        } catch (e: Exception) {
            throw IllegalStateException("ThrowawayMail: respons bukan JSON (mungkin halaman perantara)")
        }
    }

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun pastikanKotak() {
        if (kotakId.isNotBlank()) return
        val hasil = http.postJson("$BASE/mailboxes", "{}")
        if (hasil.kode !in 200..299) throw IllegalStateException("ThrowawayMail: HTTP ${hasil.kode}")
        val json = uraiJson(hasil.body)
        val idBaru = json.optString("mailbox_id")
        val alamatBaru = json.optString("address")
        if (idBaru.isBlank() || alamatBaru.isBlank()) {
            throw IllegalStateException("ThrowawayMail: respons tidak lengkap dari server")
        }
        kotakId = idBaru
        alamatAktif = alamatBaru
    }

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun resetKotak() {
        kotakId = ""
        alamatAktif = ""
        alamatDariServer = null
    }

    override fun domains(): List<String> = emptyList()

    override fun alamatAcak(domain: String?): String = synchronized(kunciSesi) {
        if (alamatAktif.isNotBlank()) resetKotak()
        pastikanKotak()
        alamatDariServer = null
        alamatAktif
    }

    override fun alamatCustom(namaBersih: String, domain: String): String {
        throw IllegalStateException("throwawaymail.app tidak mendukung nama sendiri")
    }

    override fun fetchInbox(alamat: String): List<MailItem> = synchronized(kunciSesi) {
        // Panggilan untuk alamat yang sudah ditinggalkan dijawab
        // kosong (pola issue #44).
        if (alamat.isNotBlank() && alamatAktif.isNotBlank() && alamat != alamatAktif) {
            // Jawaban kosong WAJIB disertai laporan alamat aktif
            // (issue #201): tanpa itu UI macet selamanya di alamat
            // mati sesudah pemulihan detail yang gagal di tengah.
            alamatDariServer = alamatAktif
            return@synchronized emptyList()
        }
        // Satu kali pemulihan lewat kerangka bersama (issue
        // #212) — hanya untuk kotak mati (HTTP 404). Kegagalan
        // jaringan dan HTTP lain dilempar apa adanya TANPA
        // merusak sesi (pola issue #80).
        PemulihanSesi.jalankan(
            alamatDiminta = alamat,
            sinyalMati = { e -> PemulihanSesi.kodeHttp(e.message) == 404 },
            reset = { resetKotak() },
            alamatAktif = { alamatAktif },
            laporAlamatBaru = { alamatDariServer = it },
            ambil = { dariPemulihan -> ambilInboxSekali(alamat, dariPemulihan) }
        )
    }

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun ambilInboxSekali(alamatDiminta: String, dariPemulihan: Boolean): List<MailItem> {
        pastikanKotak()
        if (!dariPemulihan && alamatDiminta.isNotBlank() && alamatAktif.isNotBlank() &&
            alamatAktif != alamatDiminta
        ) {
            // Kotak baru saja dibuat diam-diam untuk alamat yang
            // berbeda dari yang diminta — laporkan (issue #201).
            alamatDariServer = alamatAktif
            return emptyList()
        }
        val hasil = http.get("$BASE/mailboxes/${TempMailApi.encPath(kotakId)}/messages")
        if (hasil.kode !in 200..299) throw IllegalStateException("ThrowawayMail: HTTP ${hasil.kode}")
        val arr = uraiJsonArray(hasil.body)
        // Terbaru dulu dijamin dari sisi aplikasi (issue #241,
        // pola #215): urutan server tidak pernah terverifikasi,
        // jadi urutkan menurut received_at terurai — satu urai
        // untuk tampilan + kunci (uraiDanEpoch #205).
        val mentah = ArrayList<Pair<Long, MailItem>>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja (pola issue #109).
            val m = arr.optJSONObject(i) ?: continue
            val idPesan = m.optString("message_id")
            if (idPesan.isBlank()) continue
            val (tampil, epoch) = WaktuIso.uraiDanEpoch(m.optString("received_at"))
            mentah.add(
                epoch to MailItem(
                    id = idPesan,
                    from = tampilPengirim(m.optString("from_name"), m.optString("from_address")),
                    subject = m.optString("subject"),
                    time = tampil
                )
            )
        }
        mentah.sortByDescending { it.first }
        // Satu id satu baris (issue #270, menyusul #263):
        // sesudah pengurutan, kemunculan pertama = yang terbaru.
        return mentah.map { it.second }.distinctBy { it.id }
    }

    override fun fetchDetail(alamat: String, item: MailItem): MailDetail = synchronized(kunciSesi) {
        if (alamat.isNotBlank() && alamatAktif.isNotBlank() && alamat != alamatAktif) {
            throw IllegalStateException("Alamat sudah berganti")
        }
        // Sesi belum terbentuk sama sekali (proses baru) sementara
        // alamat yang diminta bukan alamat sesi ini (issue #161):
        // jangan membuat kotak BARU diam-diam lalu mencari id lama
        // di sana — pasti tidak ketemu dan membingungkan.
        if (alamat.isNotBlank() && alamatAktif.isBlank()) {
            throw IllegalStateException("Alamat sudah berganti")
        }
        pastikanKotak()
        val hasil = http.get(
            "$BASE/mailboxes/${TempMailApi.encPath(kotakId)}/messages/${TempMailApi.encPath(item.id)}"
        )
        if (hasil.kode == 404) {
            // Bedakan kotak mati dari pesan yang hilang saja
            // (issue #202): tanya daftar pesan kotak yang sama —
            // kotak yang masih hidup menjawab 2xx di sana, dan
            // membuangnya hanya karena satu pesan hilang akan
            // mengorbankan semua email lain + mengganti alamat
            // yang sedang ditunggu pengguna.
            // Kegagalan jaringan pada probe dibungkus pesan
            // ramah (issue #224) — IOException mentah tidak
            // boleh bocor dari fetchDetail.
            val probe = try {
                http.get(
                    "$BASE/mailboxes/${TempMailApi.encPath(kotakId)}/messages"
                )
            } catch (e: java.io.IOException) {
                throw IllegalStateException(
                    "ThrowawayMail: jaringan terganggu saat memeriksa kotak", e
                )
            }
            if (probe.kode in 200..299) {
                throw IllegalStateException(
                    "Email tidak ditemukan (mungkin sudah terhapus)"
                )
            }
            if (probe.kode != 404) {
                throw IllegalStateException("ThrowawayMail: HTTP ${probe.kode}")
            }
            // Kotak memang mati (kedaluwarsa, umur ±10 menit) —
            // pulihkan seperti fetchInbox (issue #161): buang kotak
            // mati, buat kotak baru, laporkan alamatnya ke UI. Isi
            // email lama memang sudah hilang bersama kotaknya;
            // sampaikan itu dengan jelas, bukan error mentah.
            resetKotak()
            try {
                pastikanKotak()
            } catch (e: Exception) {
                // Kotak pengganti belum bisa dibuat (issue #201):
                // sampaikan jelas; polling berikutnya membuat kotak
                // dan melaporkannya lewat alamatServer().
                throw IllegalStateException(
                    "Email tidak ditemukan (kotak sudah kedaluwarsa; alamat baru belum bisa dibuat, coba lagi)"
                )
            }
            if (alamatAktif.isNotBlank() && alamatAktif != alamat) {
                alamatDariServer = alamatAktif
            }
            throw IllegalStateException(
                "Email tidak ditemukan (kotak sudah kedaluwarsa, alamat baru dibuat)"
            )
        }
        if (hasil.kode !in 200..299) throw IllegalStateException("ThrowawayMail: HTTP ${hasil.kode}")
        val root = uraiJson(hasil.body)
        val teks = root.optString("text").takeIf { it.isNotBlank() }
            ?: root.optString("html").takeIf { it.isNotBlank() }?.let { TempMailApi.htmlToText(it) }
            ?: ""
        MailDetail(
            from = tampilPengirim(root.optString("from_name"), root.optString("from_address")),
            subject = root.optString("subject"),
            date = waktuLokal(root.optString("received_at")),
            text = teks
        )
    }

    override fun alamatServer(): String? = alamatDariServer

    override fun alamatAktif(): String? = alamatAktif.ifBlank { null }

    companion object {
        private const val BASE = "https://throwawaymail.app/api"

        // Nama tampil didahulukan bila ada ("Nama <a@b.com>"),
        // selain itu alamat polos. internal supaya terkunci tes unit.
        internal fun tampilPengirim(nama: String, alamat: String): String {
            val n = nama.trim()
            val a = alamat.trim()
            // Penjaga nama == alamat (issue #277, sejajar
            // Restmail/Catchmail): jangan tampil ganda
            // "a@b.com <a@b.com>".
            return if (n.isNotBlank() && a.isNotBlank() && n != a) "$n <$a>" else a.ifBlank { n }
        }

        // "2026-11-28T21:10:50.943931+00:00" (ISO 8601 dari API) ->
        // "yyyy-MM-dd HH:mm" zona waktu perangkat. Pecahan detik
        // dipotong ke milidetik dulu (parser ketat menolak pecahan
        // lebih panjang — pelajaran CI v0.11.0). internal supaya
        // terkunci tes unit. Nilai tidak sah menghasilkan teks kosong.
        internal fun waktuLokal(iso: String): String = WaktuIso.urai(iso)
    }
}
