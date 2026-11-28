package id.tasirin.tempmail

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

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

    override fun fetchInbox(alamat: String): List<MailItem> = synchronized(kunciSesi) {
        // Panggilan untuk alamat yang sudah ditinggalkan dijawab
        // kosong (pola issue #44).
        if (alamat.isNotBlank() && alamatAktif.isNotBlank() && alamat != alamatAktif) {
            return@synchronized emptyList()
        }
        // Satu kali pemulihan — hanya untuk token ditolak
        // (HTTP 401/403). Kegagalan lain dilempar apa adanya TANPA
        // merusak sesi (pola issue #80).
        try {
            ambilInboxSekali(alamat, dariPemulihan = false)
        } catch (e: IllegalStateException) {
            val pesan = e.message ?: ""
            val kode = Regex("HTTP (\\d+)").find(pesan)
                ?.groupValues?.get(1)?.toIntOrNull()
            if (kode != 401 && kode != 403) throw e
            resetKotak()
            try {
                val hasilBaru = ambilInboxSekali(alamat, dariPemulihan = true)
                if (alamatAktif.isNotBlank() && alamatAktif != alamat) {
                    alamatDariServer = alamatAktif
                }
                hasilBaru
            } catch (e2: Exception) {
                if (alamatAktif.isNotBlank() && alamatAktif != alamat) {
                    alamatDariServer = alamatAktif
                }
                throw e2
            }
        }
    }

    // Wajib dipanggil sambil memegang kunciSesi.
    private fun ambilInboxSekali(alamatDiminta: String, dariPemulihan: Boolean): List<MailItem> {
        pastikanKotak()
        if (!dariPemulihan && alamatDiminta.isNotBlank() && alamatAktif.isNotBlank() &&
            alamatAktif != alamatDiminta
        ) {
            return emptyList()
        }
        val hasil = http.get("$BASE/inbox", headerToken())
        if (hasil.kode !in 200..299) throw IllegalStateException("Mailcat: HTTP ${hasil.kode}")
        val arr = uraiJson(hasil.body).optJSONArray("data") ?: return emptyList()
        val hasilAkhir = ArrayList<MailItem>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja (pola issue #109).
            val m = arr.optJSONObject(i) ?: continue
            val idPesan = m.optString("id")
            if (idPesan.isBlank()) continue
            hasilAkhir.add(
                MailItem(
                    id = idPesan,
                    from = m.optString("from"),
                    subject = m.optString("subject"),
                    time = waktuLokal(m.optString("receivedAt"))
                )
            )
        }
        return hasilAkhir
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
        if (hasil.kode == 401 || hasil.kode == 403) {
            // Token ditolak — pulihkan seperti fetchInbox (issue
            // #162): buang kotak, buat baru, laporkan alamatnya.
            // Email yang dicari memang sudah hilang bersama token
            // lama; sampaikan dengan jelas, bukan error mentah.
            resetKotak()
            pastikanKotak()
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
        MailDetail(
            from = email.optString("from"),
            subject = email.optString("subject"),
            date = waktuLokal(email.optString("receivedAt")),
            text = email.optString("text")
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
        internal fun waktuLokal(iso: String): String {
            val mentah = iso.trim()
            if (mentah.isEmpty()) return ""
            val t = Regex("""\.(\d+)""").replace(mentah) {
                "." + it.groupValues[1].take(3).padEnd(3, '0')
            }
            for (pola in arrayOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
            )) {
                try {
                    val masuk = SimpleDateFormat(pola, Locale.US)
                    masuk.isLenient = false
                    if (pola.endsWith("'Z'")) {
                        masuk.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }
                    val parsed = masuk.parse(t) ?: continue
                    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(parsed)
                } catch (e: Exception) {
                    // Coba format berikutnya.
                }
            }
            return ""
        }
    }
}
