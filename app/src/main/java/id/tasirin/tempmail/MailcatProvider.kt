package id.tasirin.tempmail

import org.json.JSONObject

// Layanan Mailcat (mailcat.ai) — API JSON berbasis token per kotak
// (terverifikasi langsung 2026-11-29, termasuk email uji yang tiba
// dan terbaca isinya):
//   POST /mailboxes -> {data:{email, token}}
//     Alamat ditentukan server (acak @mailcat.ai), jadi nama
//     sendiri tidak didukung. Token hanya diterbitkan sekali saat
//     pembuatan — disimpan di provider selama proses hidup.
//   GET /inbox (Authorization: Bearer <token>)
//     -> {data:[{id, from, subject, receivedAt, read}], meta:{...}}
//   GET /emails/<id> (Authorization: Bearer <token>)
//     -> {data:{email:{from, to, subject, text, receivedAt}, ...}}
// Email dihapus server sesudah ±1 jam (keterangan meta API).
// Token ditolak (401/403) -> kotak baru dibuat dan dilaporkan
// lewat alamatServer() (pola pemulihan DropMail issue #80/#106).
class MailcatProvider : MailProvider {

    override val id = "mailcat"
    override val nama = "mailcat.ai"
    override val tanpaSesi = false
    override val bisaCustom = false

    private val http = HttpSesi()

    // Kunci keadaan sesi (singleton disentuh banyak thread).
    private val kunciSesi = Any()

    @Volatile
    private var token: String = ""
    @Volatile
    private var alamatAktif: String = ""
    // Ditulis thread latar, dibaca UI thread lewat alamatServer().
    @Volatile
    private var alamatDariServer: String? = null

    private fun uraiJson(body: String): JSONObject {
        return try {
            JSONObject(body)
        } catch (e: Exception) {
            throw IllegalStateException("Mailcat: respons bukan JSON (mungkin halaman perantara)")
        }
    }

    private fun headerToken(): Map<String, String> =
        mapOf("Authorization" to "Bearer $token")

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun pastikanKotak() {
        if (token.isNotBlank()) return
        val hasil = http.postJson("$BASE/mailboxes", "")
        if (hasil.kode !in 200..299) throw IllegalStateException("Mailcat: HTTP ${hasil.kode}")
        val data = uraiJson(hasil.body).optJSONObject("data")
            ?: throw IllegalStateException("Mailcat: respons tidak lengkap dari server")
        val emailBaru = data.optString("email")
        val tokenBaru = data.optString("token")
        if (emailBaru.isBlank() || tokenBaru.isBlank()) {
            throw IllegalStateException("Mailcat: respons tidak lengkap dari server")
        }
        token = tokenBaru
        alamatAktif = emailBaru
    }

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun resetKotak() {
        token = ""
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
        throw IllegalStateException("mailcat.ai tidak mendukung nama sendiri")
    }

    // Vonis 403 (issue #221): penolakan token dari API berbentuk
    // JSON problem-details; 403 gerbang bot/rate-limit berbentuk
    // HTML/teks. Hanya yang pertama bukti token mati — gerbang
    // yang memblokir seluruh host akan menjawab 403 di SEMUA
    // jalur, jadi probe dua-jalur saja tidak cukup membedakan.
    private fun penolakanApi(body: String): Boolean {
        // Diperkuat (issue #235): gerbang pun bisa menjawab JSON,
        // jadi wajib ada tanda problem-details khas API (field
        // status/title atau tautan /errors/) — bukan sekadar '{'.
        val b = body.trimStart()
        // Hanya penanda KHAS Mailcat yang diterima (issue #243):
        // "status"/"title" adalah field generik problem-details
        // RFC 7807 yang juga dipakai gerbang — tautan /errors/
        // dari URL type layanan ini yang membedakan.
        return b.startsWith("{") &&
            (b.contains("/errors/") || b.contains("mailcat.ai"))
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
        // #212) — hanya untuk token ditolak (HTTP 401/403), kode
        // diekstrak pengekstrak bersama. Kegagalan lain dilempar
        // apa adanya TANPA merusak sesi (pola issue #80).
        PemulihanSesi.jalankan(
            alamatDiminta = alamat,
            sinyalMati = { e ->
                val kode = PemulihanSesi.kodeHttp(e.message)
                kode == 401 || kode == 403
            },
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
        val hasil = http.get("$BASE/inbox", headerToken())
        if (hasil.kode == 403 && !penolakanApi(hasil.body)) {
            // Gerbang sesaat, bukan token mati (issue #221): pesan
            // TANPA pola "HTTP <kode>" supaya PemulihanSesi tidak
            // memicu reset sesi.
            throw IllegalStateException("Mailcat: ditolak gerbang sesaat, coba lagi")
        }
        if (hasil.kode !in 200..299) throw IllegalStateException("Mailcat: HTTP ${hasil.kode}")
        // Field daftar hilang dari respons 200 = gangguan, bukan
        // inbox kosong (issue #177).
        val arr = uraiJson(hasil.body).optJSONArray("data")
            ?: throw IllegalStateException("Mailcat: respons tidak lengkap dari server")
        // Terbaru dulu dijamin dari sisi aplikasi (issue #244,
        // pola #241): urutan server tidak pernah terverifikasi.
        val mentah = ArrayList<Pair<Long, MailItem>>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja (pola issue #109).
            val m = arr.optJSONObject(i) ?: continue
            val idPesan = m.optString("id")
            if (idPesan.isBlank()) continue
            val (tampil, epoch) = WaktuIso.uraiDanEpoch(m.optString("receivedAt"))
            mentah.add(
                epoch to MailItem(
                    id = idPesan,
                    from = m.optString("from"),
                    subject = m.optString("subject"),
                    time = tampil
                )
            )
        }
        mentah.sortByDescending { it.first }
        return mentah.map { it.second }
    }

    override fun fetchDetail(alamat: String, item: MailItem): MailDetail = synchronized(kunciSesi) {
        if (alamat.isNotBlank() && alamatAktif.isNotBlank() && alamat != alamatAktif) {
            throw IllegalStateException("Alamat sudah berganti")
        }
        // Sesi belum terbentuk (proses baru): jangan membuat kotak
        // baru diam-diam untuk id dari kotak lama (pola issue #161).
        if (alamat.isNotBlank() && alamatAktif.isBlank()) {
            throw IllegalStateException("Alamat sudah berganti")
        }
        pastikanKotak()
        val hasil = http.get("$BASE/emails/${TempMailApi.encPath(item.id)}", headerToken())
        if (hasil.kode == 403 && !penolakanApi(hasil.body)) {
            // 403 non-JSON = gerbang bot/rate-limit (issue #221),
            // bukan penolakan token — kotak tidak dibuang.
            throw IllegalStateException(
                "Mailcat: akses ditolak sesaat (gerbang), coba lagi"
            )
        }
        if (hasil.kode == 403) {
            // 403 bisa berarti gerbang bot/rate-limit sesaat, bukan
            // token mati (issue #209): buktikan dulu lewat daftar
            // inbox — token yang sama di sana. Kotak sehat tidak
            // dibuang hanya karena satu 403.
            // Kegagalan jaringan pada probe dibungkus pesan
            // ramah (issue #224) — IOException mentah tidak
            // boleh bocor dari fetchDetail.
            val probe = try {
                http.get("$BASE/inbox", headerToken())
            } catch (e: java.io.IOException) {
                throw IllegalStateException(
                    "Mailcat: jaringan terganggu saat memeriksa kotak", e
                )
            }
            if (probe.kode in 200..299) {
                throw IllegalStateException(
                    "Mailcat: akses ditolak sesaat (HTTP 403), coba lagi"
                )
            }
            if (probe.kode == 403 && !penolakanApi(probe.body)) {
                // Gerbang menyeluruh (issue #221): kedua jalur
                // ditolak gerbang yang sama — bukan bukti token.
                throw IllegalStateException(
                    "Mailcat: akses ditolak sesaat (gerbang), coba lagi"
                )
            }
            if (probe.kode != 401 && probe.kode != 403) {
                throw IllegalStateException("Mailcat: HTTP ${probe.kode}")
            }
            // Token terbukti ditolak API di dua jalur — pulihkan
            // di blok 401/403 bersama di bawah.
        }
        if (hasil.kode == 401 || hasil.kode == 403) {
            // Token ditolak — pulihkan seperti fetchInbox (issue
            // #162): buang kotak, buat baru, laporkan alamatnya.
            // Email yang dicari memang sudah hilang bersama token
            // lama; sampaikan dengan jelas, bukan error mentah.
            resetKotak()
            try {
                pastikanKotak()
            } catch (e: Exception) {
                // Kotak pengganti belum bisa dibuat (issue #201):
                // sampaikan jelas; polling berikutnya membuat kotak
                // dan melaporkannya lewat alamatServer().
                throw IllegalStateException(
                    "Email tidak ditemukan (sesi berakhir; alamat baru belum bisa dibuat, coba lagi)"
                )
            }
            if (alamatAktif.isNotBlank() && alamatAktif != alamat) {
                alamatDariServer = alamatAktif
            }
            throw IllegalStateException(
                "Email tidak ditemukan (sesi berakhir, alamat baru dibuat)"
            )
        }
        if (hasil.kode == 404) {
            // Email terhapus otomatis (±1 jam) sementara kotak masih
            // hidup — bukan token yang mati, jadi kotak TIDAK dibuang.
            throw IllegalStateException("Email tidak ditemukan (mungkin sudah terhapus)")
        }
        if (hasil.kode !in 200..299) throw IllegalStateException("Mailcat: HTTP ${hasil.kode}")
        val email = uraiJson(hasil.body).optJSONObject("data")?.optJSONObject("email")
            ?: throw IllegalStateException("Mailcat: respons tidak lengkap dari server")
        // Cadangan HTML seperti ThrowawayProvider (issue #178):
        // email yang isinya hanya HTML tidak boleh tampil kosong.
        val teks = email.optString("text").takeIf { it.isNotBlank() }
            ?: email.optString("html").takeIf { it.isNotBlank() }
                ?.let { TempMailApi.htmlToText(it) }
            ?: ""
        MailDetail(
            from = email.optString("from"),
            subject = email.optString("subject"),
            date = waktuLokal(email.optString("receivedAt")),
            text = teks
        )
    }

    override fun alamatServer(): String? = alamatDariServer

    override fun alamatAktif(): String? = alamatAktif.ifBlank { null }

    companion object {
        private const val BASE = "https://api.mailcat.ai"

        // "2026-11-28T21:10:50.623Z" (ISO 8601 Zulu dari API) ->
        // "yyyy-MM-dd HH:mm" zona waktu perangkat. Pecahan detik
        // dipotong ke milidetik dulu (parser ketat menolak pecahan
        // lebih panjang — pelajaran CI v0.11.0). internal supaya
        // terkunci tes unit. Nilai tidak sah menghasilkan teks kosong.
        internal fun waktuLokal(iso: String): String = WaktuIso.urai(iso)
    }
}
