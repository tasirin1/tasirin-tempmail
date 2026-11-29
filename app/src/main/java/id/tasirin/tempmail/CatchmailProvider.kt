package id.tasirin.tempmail

import org.json.JSONObject
import java.net.URLEncoder

// Layanan Catchmail (catchmail.io) — API JSON tanpa sesi dan tanpa
// kunci (terverifikasi langsung 2026-11-28, termasuk email uji yang
// tiba dan terbaca isinya). Bentuk respons terverifikasi:
//   GET api.catchmail.io/api/v1/mailbox?address=<alamat>
//     -> {address, messages:[{id, mailbox, from, subject,
//          date (ISO 8601), size}], count, total}
//     "from" berbentuk "<pengirim@contoh.com>" (kurung sudut saja,
//     tanpa nama tampil) — dibersihkan saat diurai.
//   GET api.catchmail.io/api/v1/message/<id>?mailbox=<alamat>
//     -> {id, from, to, subject, date, body:{text, html}, ...}
// Alamat = nama apa pun di domain layanan; siapa pun yang tahu
// alamatnya bisa membaca inbox-nya — model yang sama dengan
// tempmail.plus, jadi tanpaSesi=true.
class CatchmailProvider : MailProvider {

    override val id = "catchmail"
    override val nama = "catchmail.io"
    override val tanpaSesi = true
    override val bisaCustom = true

    override fun domains(): List<String> = DOMAINS

    override fun alamatAcak(domain: String?): String {
        // Fallback domain acak dari daftar resmi — seragam
        // dengan PlusProvider (issue #228); provider berdomain
        // tunggal (Restmail/Kitten/Mailnesia) tidak punya pilihan.
        val d = domain?.takeIf { it in DOMAINS } ?: DOMAINS.random()
        return AddressGenerator.randomLocalPart() + "@" + d
    }

    override fun alamatCustom(namaBersih: String, domain: String): String {
        // Konsisten dengan PlusProvider: domain di luar layanan
        // ditolak, bukan dirangkai buta (pola issue #62).
        if (domain !in DOMAINS) {
            throw IllegalStateException("Domain tidak didukung Catchmail: $domain")
        }
        return "$namaBersih@$domain"
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    // Header asal situs: API menjawab 200 dengan header ini pada
    // verifikasi langsung; tanpa keduanya belum teruji, jadi
    // disertakan persis seperti jalur yang terbukti.
    private val headerAsal = mapOf(
        "Origin" to "https://catchmail.io",
        "Referer" to "https://catchmail.io/"
    )

    override fun fetchInbox(alamat: String): List<MailItem> {
        val hasil = HttpSesi().get("$BASE/mailbox?address=${enc(alamat)}", headerAsal)
        if (hasil.kode !in 200..299) {
            throw IllegalStateException("Catchmail: HTTP ${hasil.kode}")
        }
        // Respons non-JSON (halaman perantara) jangan bocor sebagai
        // JSONException mentah (pola issue #55/#88).
        val root = try {
            JSONObject(hasil.body)
        } catch (e: Exception) {
            throw IllegalStateException("Catchmail: respons bukan JSON (mungkin halaman perantara)")
        }
        // Field daftar hilang dari respons 200 = format berubah /
        // objek error — laporkan sebagai gangguan, jangan ditelan
        // jadi "inbox kosong" selamanya (issue #177).
        val arr = root.optJSONArray("messages")
            ?: throw IllegalStateException("Catchmail: respons tidak lengkap dari server")
        // Urutan dijamin dari sisi aplikasi (issue #215): urutan
        // mentah API tidak pernah terverifikasi, jadi daftar
        // diurutkan menurut instan terurai seperti provider lain.
        val mentah = ArrayList<Pair<Long, MailItem>>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja, jangan menggagalkan
            // seluruh pengambilan (pola issue #109/#119).
            val m = arr.optJSONObject(i) ?: continue
            val idPesan = m.optString("id")
            if (idPesan.isBlank()) continue
            val mentahWaktu = m.optString("date")
            // Satu urai untuk tampilan + kunci urutan (issue
            // #225, pola uraiDanEpoch #205) — sebelumnya stempel
            // diurai dua kali per pesan.
            val (tampil, epoch) = WaktuIso.uraiDanEpoch(mentahWaktu)
            mentah.add(
                epoch to MailItem(
                    id = idPesan,
                    from = bersihkanPengirim(m.optString("from")),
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

    override fun fetchDetail(alamat: String, item: MailItem): MailDetail {
        val hasil = HttpSesi().get(
            "$BASE/message/${TempMailApi.encPath(item.id)}?mailbox=${enc(alamat)}",
            headerAsal
        )
        if (hasil.kode !in 200..299) {
            throw IllegalStateException("Catchmail: HTTP ${hasil.kode}")
        }
        val root = try {
            JSONObject(hasil.body)
        } catch (e: Exception) {
            throw IllegalStateException("Catchmail: respons bukan JSON (mungkin halaman perantara)")
        }
        val body = root.optJSONObject("body")
        val teks = body?.optString("text")?.takeIf { it.isNotBlank() }
            ?: body?.optString("html")?.takeIf { it.isNotBlank() }?.let { TempMailApi.htmlToText(it) }
            ?: ""
        return MailDetail(
            from = bersihkanPengirim(root.optString("from")),
            subject = root.optString("subject"),
            date = waktuLokal(root.optString("date")),
            text = teks
        )
    }

    companion object {
        private val DOMAINS = listOf("catchmail.io", "mailistry.com", "zeppost.com")
        private const val BASE = "https://api.catchmail.io/api/v1"

        // "from" API berbentuk "<a@b.com>" atau "Nama <a@b.com>".
        // Nama tampil DIPERTAHANKAN sesuai konvensi #182 (issue
        // #272): bentuk bernama dinormalkan "Nama <a@b.com>",
        // bentuk tanpa nama cukup alamatnya, selain itu teks apa
        // adanya. internal supaya terkunci tes unit.
        internal fun bersihkanPengirim(mentah: String): String {
            val t = mentah.trim()
            val awal = t.indexOf('<')
            val akhir = t.indexOf('>', awal + 1)
            if (awal < 0 || akhir <= awal) return t
            val alamat = t.substring(awal + 1, akhir).trim()
            // Kupas HANYA pasangan kutip yang cocok (issue #275):
            // trim('"') membuang juga kutip penutup nama yang
            // tidak diawali kutip (Bank "BCA" rusak). Kutip tepi
            // TUNGGAL yang tak berpasangan ikut dikupas (issue
            // #284) — dibedakan dari pasangan internal lewat
            // hitungan kutip di nama.
            val namaMentah = t.substring(0, awal).trim()
            val nama = when {
                // Pasangan pembungkus hanya bila isi di
                // antaranya TANPA kutip sama sekali (issue
                // #289): nama berlapis kutip dibiarkan apa
                // adanya, bukan dimutilasi.
                namaMentah.length >= 2 &&
                    namaMentah.first() == '"' && namaMentah.last() == '"' &&
                    !namaMentah.substring(1, namaMentah.length - 1).contains('"') ->
                    namaMentah.substring(1, namaMentah.length - 1).trim()
                // Kutip tunggal hanya dikupas bila di TEPI
                // (issue #288): kutip di tengah nama dibiarkan.
                namaMentah.count { it == '"' } == 1 &&
                    (namaMentah.first() == '"' || namaMentah.last() == '"') ->
                    namaMentah.replace("\"", "").trim()
                else -> namaMentah
            }
            // Alamat kosong di dalam kurung: tampilkan nama saja,
            // jangan "Nama <>" (issue #276); nama pun kosong ->
            // kosong, jangan bocorkan teks mentah "<>" (issue
            // #285).
            if (alamat.isBlank()) return nama
            return if (nama.isNotBlank() && nama != alamat) {
                "$nama <$alamat>"
            } else {
                alamat
            }
        }

        // "2026-11-28T14:03:49.753000+00:00" (ISO 8601 dari API) ->
        // "yyyy-MM-dd HH:mm" zona waktu perangkat. internal supaya
        // terkunci tes unit. Nilai tidak sah menghasilkan teks kosong.
        internal fun waktuLokal(iso: String): String = WaktuIso.urai(iso)
    }
}
