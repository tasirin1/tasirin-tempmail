package id.tasirin.tempmail

import org.json.JSONArray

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

    // Alamat pemilik cache isi saat ini (issue #213). Disetel
    // HANYA sesudah fetch berhasil (issue #220) — label yang
    // dipasang sebelum jaringan membuat fetch yang gagal
    // melabeli cache alamat lama sebagai milik alamat baru.
    // @Volatile: provider singleton disentuh banyak thread.
    @Volatile
    private var alamatCache: String = ""

    // Kunci pasangan (cache isi, label alamatnya): keduanya
    // ditulis/dibaca sebagai satu kesatuan (issue #239) — tanpa
    // kunci, thread lain bisa membaca cache alamat baru berlabel
    // alamat lama di sela dua penulisan.
    private val kunciCache = Any()

    // Alamat yang terakhir DIMINTA ke fetchInbox (issue #240):
    // hanya fetch untuk alamat ini yang boleh menerbitkan
    // cache+labelnya.
    @Volatile
    private var alamatDimintaTerakhir: String = ""

    override fun fetchInbox(alamat: String): List<MailItem> {
        val (items, peta) = ambilInboxLengkap(alamat)
        terbitkan(alamat, peta)
        return items
    }

    // Terbitkan cache+label di bawah gerbang generasi (issue
    // #240): hanya fetch untuk alamat terakhir-diminta.
    private fun terbitkan(alamat: String, peta: Map<String, MailDetail>) {
        synchronized(kunciCache) {
            if (alamat == alamatDimintaTerakhir) {
                isiTerakhir.gantiSemua(peta)
                alamatCache = alamat
            }
        }
    }

    // Ambil daftar + peta isi tanpa menerbitkan apa pun.
    // fetchDetail memakai peta hasil ambilnya SENDIRI (issue
    // #258): bergantung penerbitan cache membuatnya gagal bila
    // gerbang generasi menekan penerbitan di tengah rotasi.
    private fun ambilInboxLengkap(
        alamat: String
    ): Pair<List<MailItem>, Map<String, MailDetail>> {
        // Validasi + trim SEBELUM generasi disetel (issue #259,
        // pola #251 di Kitten/Mailnesia).
        val nama = alamat.substringBefore("@").trim()
        if (nama.isEmpty()) return emptyList<MailItem>() to emptyMap()
        alamatDimintaTerakhir = alamat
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
        val mentah = ArrayList<Triple<Long, MailItem, MailDetail>>()
        for (i in 0 until arr.length()) {
            // Satu elemen rusak dilewati saja, jangan menggagalkan
            // seluruh pengambilan (pola issue #109/#119).
            val m = arr.optJSONObject(i) ?: continue
            val dari = pengirimPertama(m.optJSONArray("from"))
            val subjek = m.optString("subject")
            val mentahWaktu = m.optString("date").ifBlank { m.optString("receivedDate") }
            // Satu urai untuk tampilan + kunci urutan (issue
            // #226, pola uraiDanEpoch #205).
            val (waktu, epoch) = WaktuIso.uraiDanEpoch(mentahWaktu)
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
                    epoch, item,
                    MailDetail(from = dari, subject = subjek, date = waktu, text = m.optString("text"))
                )
            )
        }
        // Terbaru dulu menurut INSTAN terurai (issue #210, pola
        // #174 di DropMail): perbandingan leksikografis string
        // mentah rapuh terhadap campuran format pecahan/Z.
        mentah.sortByDescending { it.first }
        // Satu id satu baris (issue #263, pola dedupe Kitten):
        // sesudah pengurutan, kemunculan pertama = yang terbaru.
        val unik = mentah.distinctBy { it.second.id }
        return unik.map { it.second } to
            unik.associate { it.second.id to it.third }
    }

    override fun fetchDetail(alamat: String, item: MailItem): MailDetail {
        // Cache hanya dilayani untuk alamat pemiliknya (issue
        // #213): tanpa kunci alamat, isi alamat lama bisa tampil
        // sesudah pengguna berganti alamat.
        synchronized(kunciCache) {
            if (alamatCache.isBlank() || alamatCache == alamat) {
                isiTerakhir[item.id]?.let { return it }
            }
        }
        // Fallback memakai peta hasil ambil SENDIRI (issue
        // #258), bukan membaca ulang cache yang penerbitannya
        // bisa ditekan gerbang generasi di tengah rotasi.
        val (_, petaSendiri) = ambilInboxLengkap(alamat)
        terbitkan(alamat, petaSendiri)
        return petaSendiri[item.id]
            ?: throw IllegalStateException("Email tidak ditemukan (mungkin sudah terhapus)")
    }

    companion object {
        private val DOMAINS = listOf("restmail.net")
        private const val BASE = "https://restmail.net"

        // "from" berbentuk array [{address, name}] — ambil pengirim
        // pertama; nama tampil didahulukan bila ada (issue #182),
        // konsisten dengan ThrowawayProvider.
        internal fun pengirimPertama(from: JSONArray?): String {
            val o = from?.optJSONObject(0) ?: return ""
            val alamat = o.optString("address").trim()
            val nama = o.optString("name").trim()
            return if (nama.isNotBlank() && alamat.isNotBlank() && nama != alamat) {
                "$nama <$alamat>"
            } else {
                alamat.ifBlank { nama }
            }
        }

        // "2026-11-28T21:10:49.000Z" (ISO 8601 Zulu dari API) ->
        // "yyyy-MM-dd HH:mm" zona waktu perangkat. Pecahan detik
        // dipotong ke milidetik dulu (parser ketat menolak pecahan
        // lebih panjang — pelajaran CI v0.11.0). internal supaya
        // terkunci tes unit. Nilai tidak sah menghasilkan teks kosong.
        internal fun waktuLokal(iso: String): String = WaktuIso.urai(iso)
    }
}
