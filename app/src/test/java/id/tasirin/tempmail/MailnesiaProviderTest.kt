package id.tasirin.tempmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Uji komposisi alamat, format waktu, dan pengurai RSS Mailnesia —
// bagian murni yang tidak menyentuh jaringan, pola KittenProviderTest.
// Contoh feed di bawah adalah salinan persis feed email uji
// sungguhan (2026-11-25, id pesan 1305549607).
class MailnesiaProviderTest : TesZonaUtc() {


    private val p = MailnesiaProvider()

    @Test
    fun daftarDomainHanyaMailnesia() {
        assertEquals(listOf("mailnesia.com"), p.domains())
    }

    @Test
    fun alamatAcakSelaluDomainMailnesia() {
        repeat(25) {
            val alamat = p.alamatAcak(null)
            assertEquals("mailnesia.com", alamat.substringAfter("@"))
            assertTrue(alamat.substringBefore("@").isNotEmpty())
        }
        assertEquals("mailnesia.com", p.alamatAcak("mailto.plus").substringAfter("@"))
    }

    @Test
    fun alamatCustomMerangkaiNamaDanDomain() {
        assertEquals("budi@mailnesia.com", p.alamatCustom("budi", "mailnesia.com"))
    }

    @Test
    fun alamatCustomDomainAsingDitolak() {
        try {
            p.alamatCustom("budi", "mailto.plus")
            fail("domain asing harus ditolak")
        } catch (e: IllegalStateException) {
            // Sesuai harapan (pola issue #62).
        }
    }

    @Test
    fun waktuLokalDariPubDateRss() {
        val teks = MailnesiaProvider.waktuLokal("Wed, 25 Nov 2026 03:47:01 -0800")
        assertTrue(teks.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
        assertTrue(teks.startsWith("2026-11-25"))
    }

    @Test
    fun waktuLokalTidakSahKosong() {
        assertEquals("", MailnesiaProvider.waktuLokal(""))
        assertEquals("", MailnesiaProvider.waktuLokal("besok"))
    }

    @Test
    fun uraiRssEmailUjiSungguhan() {
        val feed = """
            <rss version="2.0">
              <channel>
                <link>https://mailnesia.com</link>
                <title>aliveuji25 @ Mailnesia</title>
                <description>Anonymous Email in Seconds</description>
                <item>
                  <title>Uji kode 654321 – juliustasirin@gmail.com</title>
                  <link>https://mailnesia.com/mailbox/aliveuji25/1305549607</link>
                  <guid>https://mailnesia.com/mailbox/aliveuji25/1305549607</guid>
                  <description><![CDATA[ Halo, ini email uji buat Mailnesia. Kode verifikasi kamu 654321.
            Abaikan email ini. ]]></description>
                  <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        val (item, detail) = hasil[0]
        assertEquals("1305549607", item.id)
        assertEquals("Uji kode 654321", item.subject)
        assertEquals("juliustasirin@gmail.com", item.from)
        assertTrue(item.time.startsWith("2026-11-25"))
        assertTrue(detail.text.startsWith("Halo, ini email uji buat Mailnesia."))
        assertTrue(detail.text.contains("Kode verifikasi kamu 654321."))
        assertEquals(item.from, detail.from)
        assertEquals(item.subject, detail.subject)
    }

    @Test
    fun uraiRssFeedKosong() {
        val feed = """
            <rss version="2.0">
              <channel>
                <link>https://mailnesia.com</link>
                <title>aliveuji25 @ Mailnesia</title>
                <description>Anonymous Email in Seconds</description>
              </channel>
            </rss>
        """.trimIndent()
        assertTrue(MailnesiaProvider.uraiRss(feed).isEmpty())
    }

    @Test
    fun uraiRssSubjekMemuatPemisahDanIdBukanAngka() {
        // Subjek yang sendiri memuat " – " harus utuh (pisah di
        // pemisah terakhir); tautan tanpa id angka -> id sintetis.
        val feed = """
            <rss version="2.0">
              <channel>
                <item>
                  <title>Kode – Penting – a@b.c</title>
                  <link>https://mailnesia.com/mailbox/uji/abc</link>
                  <description><![CDATA[isi saja]]></description>
                  <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("Kode – Penting", hasil[0].first.subject)
        assertEquals("a@b.c", hasil[0].first.from)
        assertTrue(hasil[0].first.id.startsWith("tanpa-id-"))
        assertEquals("isi saja", hasil[0].second.text)
    }

    @Test
    fun uraiRssMembuangIdKembar() {
        // Issue #269 (dedupe #263 terkunci tes): item yang id
        // tautannya sama hanya muncul sekali — kemunculan
        // pertama di feed.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Kode 111111 – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/1234567890</link>
                <description><![CDATA[ isi pertama ]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
              <item>
                <title>Kode 111111 – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/1234567890</link>
                <description><![CDATA[ isi KEDUA yang berbeda ]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("1234567890", hasil[0].first.id)
        // Issue #279: kedua salinan kini BERBEDA isi — yang
        // menang harus kemunculan pertama, bukan terakhir.
        assertTrue(hasil[0].second.text.contains("isi pertama"))
        assertTrue(!hasil[0].second.text.contains("KEDUA"))
    }

    @Test
    fun uraiRssIsiMemuatLiteralItemTidakTerpotong() {
        // Issue #278: literal </item> di dalam CDATA isi email
        // bukan penutup item — item terbaca utuh dan feed
        // sesudahnya tetap terurai.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Dokumen XML – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/111</link>
                <description><![CDATA[ contoh tag </item> di tengah isi ]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
              <item>
                <title>Email kedua – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/222</link>
                <description><![CDATA[ isi kedua ]]></description>
                <pubDate>Wed, 25 Nov 2026 03:48:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(2, hasil.size)
        assertTrue(hasil[0].second.text.contains("</item>"))
        assertEquals("222", hasil[1].first.id)
    }

    @Test
    fun uraiRssIsiMemuatLiteralDescriptionTidakTerpotong() {
        // Issue #286: literal </description> di dalam CDATA
        // isi bukan penutup tag — isi utuh dan prefix CDATA
        // tidak bocor mentah.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Dokumen XML – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/333</link>
                <description><![CDATA[ bahas tag </description> di isi ]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertTrue(hasil[0].second.text.contains("</description>"))
        assertTrue(!hasil[0].second.text.contains("<![CDATA["))
    }

    @Test
    fun uraiRssCdataTidakPadaPosisiPersisTidakBocor() {
        // Issue #290: spasi sebelum CDATA dan teks ekor
        // sesudahnya tidak membocorkan markup CDATA mentah.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Spasi dulu – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/444</link>
                <description> <![CDATA[ isi berspasi ]]> ekor teks</description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertTrue(hasil[0].second.text.contains("isi berspasi"))
        // Issue #293: teks ekor sesudah CDATA sungguh ada di
        // fixture dan ikut tampil bersih.
        assertTrue(hasil[0].second.text.contains("ekor teks"))
        assertTrue(!hasil[0].second.text.contains("<![CDATA["))
        assertTrue(!hasil[0].second.text.contains("]]>"))
    }

    @Test
    fun uraiRssCdataTerbelahDanEntitasDiLuarCdata() {
        // Issue #291: enkode CDATA terbelah untuk isi
        // ber-literal ]]> — kedua seksi dibuka, hasil
        // gabungannya memuat ]]> apa adanya tanpa markup.
        // Issue #292: teks ber-entitas di luar CDATA ikut
        // terdecode.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Teknis – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/555</link>
                <description>Tom &amp; Jerry <![CDATA[bagian ]]]]><![CDATA[> sambung]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        val teks = hasil[0].second.text
        assertTrue(teks.contains("Tom & Jerry"))
        assertTrue(teks.contains("bagian ]]> sambung"))
        assertTrue(!teks.contains("<![CDATA["))
        assertTrue(!teks.contains("&amp;"))
    }

    @Test
    fun uraiRssCdataTakTertutupDiLuarItemTidakMenelanItem() {
        // Issue #294 + lanjutannya: CDATA tak tertutup di
        // LUAR item (judul kanal) tidak boleh menelan penutup
        // item — pemindai item dan tagXml kini membatasi
        // pindai CDATA ke wilayahnya sendiri. (CDATA tak
        // tertutup di DALAM item yang sama memang ambigu dan
        // item itu gugur utuh — sama di semua versi.)
        val feed = """
            <rss version="2.0"><channel>
              <title><![CDATA[Kanal tak tertutup</title>
              <item>
                <title>Subjek – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/777</link>
                <description>isi bersih</description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("isi bersih", hasil[0].second.text)
        assertTrue(hasil[0].first.time.isNotBlank())
    }

    @Test
    fun uraiRssCdataTakTertutupDiTitleItemLinkTetapPulih() {
        // Issue #296: separuh tagXml dari perbaikan #294 —
        // CDATA tak tertutup di title ITEM tidak boleh
        // menelan penutup link (di kode lama link hilang dan
        // id jatuh ke sidik cadangan).
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title><![CDATA[Judul tak tertutup</title>
                <link>https://mailnesia.com/mailbox/uji/888</link>
                <description><![CDATA[isi utuh]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("888", hasil[0].first.id)
        assertEquals("isi utuh", hasil[0].second.text)
    }

    @Test
    fun uraiRssLiteralTagDiDalamCdataBukanTagSungguhan() {
        // Issue #298: literal <pubDate> di dalam CDATA
        // description bukan tanggal sungguhan; literal <link>
        // di dalam CDATA title bukan tautan sungguhan.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title><![CDATA[ Bahas <link>https://contoh.id/123</link> – a@b.com]]></title>
                <link>https://mailnesia.com/mailbox/uji/999</link>
                <description><![CDATA[contoh format <pubDate>Kemarin</pubDate> di RSS]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("999", hasil[0].first.id)
        assertTrue(hasil[0].first.time.isNotBlank())
        assertTrue(hasil[0].second.text.contains("contoh format"))
    }

    @Test
    fun uraiRssTagPenutupLiarDiCdataSehatTidakMenetralkan() {
        // Issue #299 (regresi #298): tag penutup liar di
        // dalam CDATA description yang SEHAT, sebelum literal
        // <pubDate>, tidak boleh membuat literal itu diterima
        // sebagai tanggal sungguhan.
        val feed = """
            <rss version="2.0"><channel>
              <item>
                <title>Bahas HTML – a@b.com</title>
                <link>https://mailnesia.com/mailbox/uji/111</link>
                <description><![CDATA[contoh <b>tebal</b> lalu <pubDate>Kemarin</pubDate> ya]]></description>
                <pubDate>Wed, 25 Nov 2026 03:47:01 -0800</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hasil = MailnesiaProvider.uraiRss(feed)
        assertEquals(1, hasil.size)
        assertEquals("111", hasil[0].first.id)
        assertTrue(hasil[0].first.time.isNotBlank())
    }
}
