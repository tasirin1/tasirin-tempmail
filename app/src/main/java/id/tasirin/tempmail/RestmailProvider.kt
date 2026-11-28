package id.tasirin.tempmail

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

// Layanan Restmail (restmail.net) — API JSON tanpa sesi dan tanpa
// kunci (terverifikasi langsung 2026-11-29, termasuk email uji yang
// tiba dan terbaca isinya). Bentuk respons terverifikasi:
//   GET restmail.net/mail/<nama>
//     -> [ {messageId, from:[{address, name}], to, subject,
//           date (ISO 8601 Zulu), text, headers, ...} ]
// Daftarnya SEKALIAN memuat isi teks tiap email, jadi detail
// dilayani dari cache daftar (pola KotakIsi DropMail).
// Alamat = nama apa pun @restmail.net; siapa pun yang tahu namanya
// bisa membaca inbox-nya — model yang sama dengan tempmail.plus,
// jadi tanpaSesi=true. Restmail adalah layanan uji publik lama;
// email bisa terhapus sewaktu-waktu oleh layanannya.
class RestmailProvider : MailProvider {

    override val id = "restmail"
    override val nama = "restmail.net"
    override val tanpaSesi = true
    override val bisaCustom = true

    // Cache isi bersama (KotakIsi): diganti atomik per ambil inbox.
    private val isiTerakhir = KotakIsi()

    override fun domains(): List<String> = DOMAINS

    override fun alamatAcak(domain: String?): String {
        val d = domain?.takeIf { it in DOMAINS } ?: DOMAINS[0]
        return AddressGenerator.randomLocalPart() + "@" + d
    }

    override fun alamatCustom(namaBersih: String, domain: String): String {
        // Domain di luar layanan ditolak, bukan dirangkai buta
        // (pola issue #62).
        if (domain !in DOMAINS) {
            throw IllegalStateException("Domain tidak didukung Restmail: $domain")
        }
        return "$namaBersih@$domain"
    }

    override fun fetchInbox(alamat: String): List<MailItem> {
        val nama = alamat.substringBefore("@")
        val hasil = HttpSesi().get("$BASE/mail/${TempMailApi.encPath(nama)}")
        if (hasil.kode !in 200..299) {
            throw IllegalStateException("Restmail: HTTP ${hasil.kode}")
        }
        // Respons non-JSON (halaman perantara) jangan bocor sebagai
        // JSONException mentah (pola issue #55/#88).
        val arr = try {
            JSONArray(hasil.body)
        } catch (e: Exception) {
            throw IllegalStateException("Restmail: respons bukan JSON (mungkin halaman perantara)")
        }
        val mentah = ArrayList<Triple<String, MailItem, MailDetail>>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja, jangan menggagalkan
            // seluruh pengambilan (pola issue #109/#119).
            val m = arr.optJSONObject(i) ?: continue
            val dari = pengirimPertama(m.optJSONArray("from"))
            val subjek = m.optString("subject")
            val mentahWaktu = m.optString("date").ifBlank { m.optString("receivedDate") }
            val waktu = waktuLokal(mentahWaktu)
            // messageId bisa kosong pada sebagian pesan; id cadangan
            // memakai sidik isi bersama (issue #163): tanggal+subjek
            // saja bisa bertabrakan antar dua pesan berbeda dan
            // associate di bawah menimpa isi salah satunya — kini
            // tripelnya memuat pengirim + isi dan sidiknya ganda.
            val idPesan = m.optString("messageId").ifBlank {
                TempMailApi.sidikTanpaId(
                    mentahWaktu + "|" + dari + "|" + subjek + "|" + m.optString("text")
                )
            }
            val item = MailItem(id = idPesan, from = dari, subject = subjek, time = waktu)
            mentah.add(
                Triple(
                    mentahWaktu, item,
                    MailDetail(from = dari, subject = subjek, date = waktu, text = m.optString("text"))
                )
            )
        }
        // Terbaru dulu: date ISO 8601 Zulu sebanding leksikografis.
        mentah.sortByDescending { it.first }
        isiTerakhir.gantiSemua(mentah.associate { it.second.id to it.third })
        return mentah.map { it.second }
    }

    override fun fetchDetail(alamat: String, item: MailItem): MailDetail {
        isiTerakhir[item.id]?.let { return it }
        fetchInbox(alamat)
        return isiTerakhir[item.id]
            ?: throw IllegalStateException("Email tidak ditemukan (mungkin sudah terhapus)")
    }

    companion object {
        private val DOMAINS = listOf("restmail.net")
        private const val BASE = "https://restmail.net"

        // "from" berbentuk array [{address, name}] — ambil address
        // pengirim pertama.
        internal fun pengirimPertama(from: JSONArray?): String {
            val o = from?.optJSONObject(0) ?: return ""
            return o.optString("address")
        }

        // "2026-11-28T21:10:49.000Z" (ISO 8601 Zulu dari API) ->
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
