package id.tasirin.tempmail

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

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
            return@synchronized emptyList()
        }
        // Satu kali pemulihan — hanya untuk kotak mati (HTTP 404).
        // Kegagalan jaringan dan HTTP lain dilempar apa adanya
        // TANPA merusak sesi (pola issue #80).
        try {
            ambilInboxSekali(alamat, dariPemulihan = false)
        } catch (e: IllegalStateException) {
            val pesan = e.message ?: ""
            if (!pesan.contains("HTTP 404")) throw e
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
        val hasil = http.get("$BASE/mailboxes/${TempMailApi.encPath(kotakId)}/messages")
        if (hasil.kode !in 200..299) throw IllegalStateException("ThrowawayMail: HTTP ${hasil.kode}")
        val arr = uraiJsonArray(hasil.body)
        val hasilAkhir = ArrayList<MailItem>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja (pola issue #109).
            val m = arr.optJSONObject(i) ?: continue
            val idPesan = m.optString("message_id")
            if (idPesan.isBlank()) continue
            hasilAkhir.add(
                MailItem(
                    id = idPesan,
                    from = tampilPengirim(m.optString("from_name"), m.optString("from_address")),
                    subject = m.optString("subject"),
                    time = waktuLokal(m.optString("received_at"))
                )
            )
        }
        return hasilAkhir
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
            // Kotak kedaluwarsa (umur ±10 menit) — pulihkan seperti
            // fetchInbox (issue #161): buang kotak mati, buat kotak
            // baru, laporkan alamatnya ke UI. Isi email lama memang
            // sudah hilang bersama kotaknya; sampaikan itu dengan
            // jelas, bukan error mentah "HTTP 404".
            resetKotak()
            pastikanKotak()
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
            return if (n.isNotBlank() && a.isNotBlank()) "$n <$a>" else a.ifBlank { n }
        }

        // "2026-11-28T21:10:50.943931+00:00" (ISO 8601 dari API) ->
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
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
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
