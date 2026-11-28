package id.tasirin.tempmail

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// Parser waktu ISO 8601 bersama semua provider (issue #164) —
// sebelumnya fungsi waktuLokal disalin ke enam provider dan sudah
// divergen (DropMail tanpa varian pecahan detik, tempmail.is
// longgar). Satu implementasi di sini; provider hanya mendelegasi.
//
// Aturan bersama: pecahan detik berapa pun digitnya dipotong ke
// milidetik dulu (parser ketat menolak pecahan lebih panjang —
// pelajaran CI v0.11.0), penguraian TIDAK longgar (tanggal mustahil
// ditolak, bukan digulirkan), pola dicoba dari yang paling lengkap,
// dan nilai yang tidak terurai menghasilkan teks kosong — tidak
// pernah teks mentah zona lain yang menyamar sebagai waktu lokal.
internal object WaktuIso {

    private val rePecahan = Regex("""\.(\d+)""")

    private fun potongPecahan(iso: String): String =
        rePecahan.replace(iso) {
            "." + it.groupValues[1].take(3).padEnd(3, '0')
        }

    private fun formatLokal(
        t: String,
        pola: String,
        paksaUtc: Boolean = false
    ): String? {
        return try {
            val masuk = SimpleDateFormat(pola, Locale.US)
            masuk.isLenient = false
            if (paksaUtc) masuk.timeZone = TimeZone.getTimeZone("UTC")
            val parsed = masuk.parse(t) ?: return null
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(parsed)
        } catch (e: Exception) {
            null
        }
    }

    // ISO 8601 dengan zona: offset (+00:00), Zulu (Z), atau tanpa
    // zona (diartikan zona perangkat, pola terakhir warisan
    // Catchmail). Contoh masukan: "2026-11-28T21:10:49.753000+00:00".
    fun urai(iso: String): String = uraiDanEpoch(iso).first

    // Urai SEKALI untuk dua kebutuhan (issue #205): teks tampilan
    // lokal + epoch pengurutan dari satu Date yang sama — pemanggil
    // yang butuh keduanya tidak mengurai stempel yang sama dua kali.
    fun uraiDanEpoch(iso: String): Pair<String, Long> {
        val tanggal = uraiTanggal(iso) ?: return "" to Long.MIN_VALUE
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(tanggal) to
            tanggal.time
    }

    // Instan sebagai epoch milidetik — untuk PENGURUTAN (issue
    // #174): membandingkan string ISO mentah secara leksikografis
    // rapuh terhadap campuran format offset/Z/pecahan. Nilai tidak
    // sah = Long.MIN_VALUE (tenggelam ke paling lama).
    fun keEpochMillis(iso: String): Long = uraiTanggal(iso)?.time ?: Long.MIN_VALUE

    private fun uraiTanggal(iso: String): java.util.Date? {
        val mentah = iso.trim()
        if (mentah.isEmpty()) return null
        val t = potongPecahan(mentah)
        for (pola in arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss"
        )) {
            try {
                val masuk = SimpleDateFormat(pola, Locale.US)
                masuk.isLenient = false
                if (pola.endsWith("'Z'")) {
                    masuk.timeZone = TimeZone.getTimeZone("UTC")
                }
                // Wajib SELURUH string terpakai (issue #203):
                // parse() biasa menerima awalan saja dan membuang
                // ekor zona tak lazim (mis. +0000) diam-diam,
                // sehingga stempel UTC terbaca sebagai waktu lokal.
                val posisi = java.text.ParsePosition(0)
                val hasil = masuk.parse(t, posisi)
                if (hasil != null && posisi.index == t.length) return hasil
            } catch (e: Exception) {
                // Coba pola berikutnya.
            }
        }
        return null
    }

    // Bentuk tempmail.is: created_at adalah UTC tanpa penanda zona
    // yang konsisten (ekor sesudah 19 karakter pertama diabaikan,
    // mis. akhiran Z) — uraikan sebagai UTC secara ketat.
    fun uraiUtc(mentah: String): String {
        if (mentah.isBlank()) return ""
        return formatLokal(
            mentah.take(19),
            "yyyy-MM-dd'T'HH:mm:ss",
            paksaUtc = true
        ) ?: ""
    }
}
