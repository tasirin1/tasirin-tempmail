package id.tasirin.tempmail

import java.text.SimpleDateFormat
import java.util.Locale

// Layanan Mailnesia (mailnesia.com) — kotak masuk publik menurut
// nama, dibaca lewat feed RSS (terverifikasi langsung 2026-11-25,
// termasuk email uji yang tiba dan terbaca isinya):
//   GET /rss/<nama lokal> -> RSS 2.0; tiap <item>:
//     <title>Subjek – pengirim</title> (pemisah " – " en-dash)
//     <link>https://mailnesia.com/mailbox/<nama>/<id pesan></link>
//     <description>isi teks email (CDATA)</description>
//     <pubDate>RFC 822</pubDate>
// Isi email ikut di feed — tidak ada panggilan detail terpisah.
// Alamat = nama apa pun @mailnesia.com; siapa pun yang tahu nama
// lokalnya bisa membaca inbox-nya — model yang sama dengan
// tempmail.plus, jadi tanpaSesi=true.
class MailnesiaProvider : MailProvider {

    override val id = "nesia"
    override val nama = "mailnesia.com"
    override val tanpaSesi = true
    override val bisaCustom = true

    override fun domains(): List<String> = listOf(DOMAIN)

    override fun alamatAcak(domain: String?): String {
        // Satu-satunya domain layanan ini mailnesia.com; pilihan
        // domain lain (sisa layanan sebelumnya) jatuh ke domain itu.
        return AddressGenerator.randomLocalPart() + "@" + DOMAIN
    }

    override fun alamatCustom(namaBersih: String, domain: String): String {
        // Konsisten dengan PlusProvider: domain di luar layanan
        // ditolak, bukan dirangkai buta (pola issue #62).
        if (domain != DOMAIN) {
            throw IllegalStateException("Domain tidak didukung Mailnesia: $domain")
        }
        return "$namaBersih@$DOMAIN"
    }

    // Cache isi dari feed terakhir (KotakIsi): diganti atomik per
    // ambil inbox, bukan clear()+isi ulang.
    private val isiTerakhir = KotakIsi()

    // Alamat pemilik cache isi saat ini (issue #213). Disetel
    // HANYA sesudah fetch berhasil (issue #220) — label yang
    // dipasang sebelum jaringan membuat fetch yang gagal
    // melabeli cache alamat lama sebagai milik alamat baru.
    // @Volatile: provider singleton disentuh banyak thread.
    @Volatile
    private var alamatCache: String = ""

    // Kunci pasangan (cache isi, label alamatnya): keduanya
    // ditulis/dibaca sebagai satu kesatuan (issue #239).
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

    // Terbitkan cache+label di bawah gerbang generasi (#240).
    private fun terbitkan(alamat: String, peta: Map<String, MailDetail>) {
        synchronized(kunciCache) {
            if (alamat == alamatDimintaTerakhir) {
                isiTerakhir.gantiSemua(peta)
                alamatCache = alamat
            }
        }
    }

    // Ambil daftar + peta isi tanpa menerbitkan apa pun;
    // fetchDetail memakai peta hasil ambilnya SENDIRI (#258).
    private fun ambilInboxLengkap(
        alamat: String
    ): Pair<List<MailItem>, Map<String, MailDetail>> {
        val lokal = alamat.substringBefore("@").trim()
        if (lokal.isEmpty()) return emptyList<MailItem>() to emptyMap()
        // Generasi disetel SESUDAH validasi (issue #251): alamat
        // lokal kosong tidak boleh menekan penerbitan fetch sah.
        alamatDimintaTerakhir = alamat
        // Instance HttpSesi per panggilan seperti tempmail.plus
        // (layanan tanpa sesi/kuki — issue #87). Nama lokal masuk
        // segmen path: pakai encPath, bukan encoder query (issue #74).
        val hasil = HttpSesi().get("$BASE/rss/${TempMailApi.encPath(lokal)}")
        if (hasil.kode !in 200..299) {
            throw IllegalStateException("Mailnesia: HTTP ${hasil.kode}")
        }
        // Respons non-RSS (halaman perantara) jangan diurai buta jadi
        // inbox kosong (pola issue #55/#88).
        if (!hasil.body.contains("<rss") && !hasil.body.contains("<channel")) {
            throw IllegalStateException("Mailnesia: respons bukan RSS (mungkin halaman perantara)")
        }
        // Dedupe satu id satu baris hidup di uraiRss (#263/#269).
        val pasangan = uraiRss(hasil.body)
        return pasangan.map { it.first } to
            pasangan.associate { it.first.id to it.second }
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
        // Cadangan: segarkan daftar lalu cari di peta hasil
        // ambil SENDIRI (issue #258), bukan membaca ulang cache
        // yang penerbitannya bisa ditekan gerbang generasi.
        val (_, petaSendiri) = ambilInboxLengkap(alamat)
        terbitkan(alamat, petaSendiri)
        return petaSendiri[item.id]
            ?: throw IllegalStateException("Email tidak ditemukan (mungkin sudah terhapus)")
    }

    companion object {
        private const val DOMAIN = "mailnesia.com"
        private const val BASE = "https://mailnesia.com"

        // Pemisah judul RSS: "Subjek – pengirim" (en-dash U+2013
        // diapit spasi) — ditulis sebagai escape supaya tidak ada
        // karakter tak terlihat di sumber.
        private const val PEMISAH = " \u2013 "

        // Urai RSS -> pasangan (item daftar, detail isi). Murni tanpa
        // jaringan — terkunci tes unit dengan contoh feed sungguhan.
        // Urutan feed dipertahankan (Mailnesia menyusun terbaru dulu).
        internal fun uraiRss(body: String): List<Pair<MailItem, MailDetail>> {
            val hasil = ArrayList<Pair<MailItem, MailDetail>>()
            var dari = 0
            while (true) {
                val awal = body.indexOf("<item>", dari)
                if (awal < 0) break
                // Penutup item harus di LUAR CDATA (issue #278):
                // isi email adalah CDATA yang bisa memuat literal
                // "</item>" — kandidat di dalam CDATA yang belum
                // tertutup dilewati.
                var akhir = body.indexOf("</item>", awal)
                while (akhir >= 0) {
                    // Pindai CDATA dibatasi ke wilayah item ini
                    // (lanjutan issue #294): CDATA tak tertutup
                    // di luar item tidak menelan penutupnya.
                    val bukaMentah = body.lastIndexOf("<![CDATA[", akhir)
                    val tutupMentah = body.lastIndexOf("]]>", akhir)
                    val cdataBuka = if (bukaMentah >= awal) bukaMentah else -1
                    val cdataTutup = if (tutupMentah >= awal) tutupMentah else -1
                    if (cdataBuka <= cdataTutup) break
                    akhir = body.indexOf("</item>", akhir + 1)
                }
                if (akhir < 0) break
                val blok = body.substring(awal, akhir)
                dari = akhir + "</item>".length
                val judul = tagXml(blok, "title").trim()
                val tautan = tagXml(blok, "link").trim()
                val isi = tagXml(blok, "description").trim()
                val tanggal = tagXml(blok, "pubDate").trim()
                // Pisah di pemisah TERAKHIR supaya subjek yang memuat
                // " – " tetap utuh sebagai subjek.
                val pisah = judul.lastIndexOf(PEMISAH)
                val subjek = if (pisah >= 0) judul.substring(0, pisah) else judul
                val pengirim = if (pisah >= 0) judul.substring(pisah + PEMISAH.length) else ""
                val waktu = waktuLokal(tanggal)
                val idTautan = tautan.substringAfterLast("/").trim()
                val id = if (idTautan.isNotBlank() && idTautan.all { it.isDigit() }) {
                    idTautan
                } else {
                    // Item tanpa id tautan tetap bisa dibuka (isinya
                    // ada di feed) — pakai sidik isi BERSAMA (issue
                    // #211): tripelnya kini memuat isi juga, supaya
                    // dua item se-pengirim/subjek/detik dengan isi
                    // berbeda tidak saling menimpa (kelas #163).
                    TempMailApi.sidikTanpaId(
                        pengirim + "|" + subjek + "|" + tanggal + "|" + isi
                    )
                }
                val item = MailItem(id = id, from = pengirim, subject = subjek, time = waktu)
                hasil.add(
                    item to MailDetail(
                        from = pengirim, subject = subjek, date = waktu, text = isi
                    )
                )
            }
            // Satu id satu baris (issue #263), di sini di fungsi
            // murni supaya terkunci tes unit (issue #269):
            // kemunculan pertama di feed yang dipertahankan.
            return hasil.distinctBy { it.first.id }
        }

        // Isi satu tag XML dari blok item. Bungkus CDATA dibuka apa
        // adanya; teks non-CDATA didekode entitasnya SATU lintasan
        // (pola issue #73/#123 — hasil decode tidak dipindai ulang).
        private fun tagXml(blok: String, tag: String): String {
            // Pencarian tag PEMBUKA juga sadar CDATA (issue
            // #298): literal tag di dalam CDATA tag lain (mis.
            // isi email yang menyebut <pubDate> secara literal)
            // bukan tag sungguhan — kandidat di dalam CDATA
            // yang belum tertutup dilewati.
            var awal = blok.indexOf("<$tag>")
            while (awal >= 0) {
                val buka = blok.lastIndexOf("<![CDATA[", awal)
                val tutup = blok.lastIndexOf("]]>", awal)
                if (buka <= tutup) break
                // Netralisasi (issue #299): CDATA hanya
                // "tak tertutup di dalam penampungnya" bila
                // tag penutup PENAMPUNG-nya (elemen terakhir
                // yang membuka sebelum CDATA ini) muncul
                // SEBELUM terminator CDATA pertama. Tag
                // penutup liar di dalam CDATA sehat (mis.
                // </b> di isi email) TIDAK menetralkan —
                // tanpa syarat ini lubang #298 terbuka lagi
                // untuk urutan penutup-sebelum-pembuka.
                // Kasus #296 tetap tertangani: </title>
                // memang penampung CDATA title.
                val namaPenampung = listOf(
                    "title", "link", "description", "pubDate"
                ).map { it to blok.lastIndexOf("<$it>", buka) }
                    .filter { it.second >= 0 }
                    .maxByOrNull { it.second }?.first
                val akhirCdata = blok.indexOf("]]>", buka)
                val tutupPenampung = namaPenampung?.let {
                    blok.indexOf("</$it>", buka)
                } ?: -1
                if (tutupPenampung >= 0 && tutupPenampung < awal &&
                    (akhirCdata < 0 || tutupPenampung < akhirCdata)
                ) {
                    break
                }
                awal = blok.indexOf("<$tag>", awal + 1)
            }
            if (awal < 0) return ""
            val mulai = awal + tag.length + 2
            // Isi CDATA dicari penutupnya SESUDAH terminator
            // CDATA (issue #286): literal tag penutup di dalam
            // isi email (mis. "</description>") tidak memotong
            // dan prefix CDATA tidak bocor mentah. CDATA boleh
            // mulai di posisi mana pun di dalam tag (issue
            // #290): spasi sebelum CDATA atau teks ekor
            // sesudahnya tidak membocorkan markup mentah.
            var akhir = blok.indexOf("</$tag>", mulai)
            while (akhir >= 0) {
                // Pindai CDATA dibatasi ke wilayah tag ini
                // sendiri (issue #294): CDATA tak tertutup di
                // tag saudara tidak boleh mengosongkan tag ini.
                val bukaMentah = blok.lastIndexOf("<![CDATA[", akhir)
                val tutupMentah = blok.lastIndexOf("]]>", akhir)
                val bukaT = if (bukaMentah >= mulai) bukaMentah else -1
                val tutupT = if (tutupMentah >= mulai) tutupMentah else -1
                if (bukaT <= tutupT) break
                akhir = blok.indexOf("</$tag>", akhir + 1)
            }
            if (akhir < 0) return ""
            val mentah = blok.substring(mulai, akhir)
            if (!mentah.contains("<![CDATA[")) return decodeEntitas(mentah)
            // Rangkai per segmen (issue #291/#292): teks di luar
            // CDATA didekode entitasnya, isi CDATA apa adanya,
            // dan SEMUA seksi CDATA dibuka bungkusnya (enkode
            // terbelah untuk isi ber-literal ]]>).
            val sb = StringBuilder()
            var pos = 0
            while (true) {
                val buka = mentah.indexOf("<![CDATA[", pos)
                if (buka < 0) {
                    sb.append(decodeEntitas(mentah.substring(pos)))
                    break
                }
                sb.append(decodeEntitas(mentah.substring(pos, buka)))
                val tutup = mentah.indexOf("]]>", buka)
                if (tutup < 0) {
                    sb.append(decodeEntitas(mentah.substring(buka)))
                    break
                }
                sb.append(mentah.substring(buka + "<![CDATA[".length, tutup))
                pos = tutup + "]]>".length
            }
            return sb.toString()
        }

        private val reEntitasXml = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|lt|gt|quot|apos|amp);")

        private fun titikKode(cp: Int?, asal: String): String {
            if (cp == null || cp < 0 || cp > 0x10FFFF || cp in 0xD800..0xDFFF) return asal
            return String(Character.toChars(cp))
        }

        private fun decodeEntitas(teks: String): String = teks.replace(reEntitasXml) { m ->
            val isi = m.groupValues[1]
            when {
                isi.startsWith("#x") || isi.startsWith("#X") ->
                    titikKode(isi.substring(2).toIntOrNull(16), m.value)
                isi.startsWith("#") ->
                    titikKode(isi.substring(1).toIntOrNull(), m.value)
                isi == "lt" -> "<"
                isi == "gt" -> ">"
                isi == "quot" -> "\""
                isi == "apos" -> "'"
                else -> "&" // amp
            }
        }

        // "Wed, 25 Nov 2026 03:47:01 -0800" (RFC 822 dari RSS) ->
        // "yyyy-MM-dd HH:mm" zona waktu perangkat. internal supaya
        // terkunci tes unit. Nilai tidak sah menghasilkan teks kosong.
        internal fun waktuLokal(pubDate: String): String {
            val t = pubDate.trim()
            if (t.isEmpty()) return ""
            return try {
                val masuk = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
                masuk.isLenient = false
                val parsed = masuk.parse(t) ?: return ""
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(parsed)
            } catch (e: Exception) {
                ""
            }
        }
    }
}
