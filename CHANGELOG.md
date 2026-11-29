# Changelog

Semua perubahan penting proyek ini dicatat di berkas ini.
Format mengikuti [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
versi mengikuti [Semantic Versioning](https://semver.org/).

## [0.12.16] - 2026-11-29

### Fixed

- Hasil audit ronde 16 (1 temuan terverifikasi, issue #299,
  Rendah — diperbaiki di rilis ini. Area A bersih total
  enam ronde berturut-turut):
  - Mailnesia: netralisasi CDATA tak tertutup pada
    pencarian tag pembuka diperketat — kini hanya berlaku
    bila tag penutup elemen penampung CDATA itu muncul
    sebelum terminator CDATA pertama (CDATA sungguh tak
    tertutup). Tag penutup liar di dalam CDATA yang sehat
    (mis. penutup tebal di isi email) tidak lagi membuka
    kembali lubang literal tag dari #298 (#299).

## [0.12.15] - 2026-11-29

### Fixed

- Hasil audit ronde 15 (1 temuan terverifikasi, issue #298,
  Rendah — diperbaiki di rilis ini. Area A bersih total
  lima ronde berturut-turut, Area C bersih ronde ini):
  - Mailnesia: pencarian tag PEMBUKA kini sadar CDATA —
    literal tag di dalam CDATA tag lain (mis. isi email
    yang menyebut tag pubDate secara literal) tidak lagi
    dibaca sebagai tag sungguhan: jam tampil tidak kosong
    gara-gara literal, dan id pesan tidak tertukar ke
    literal link di subjek. CDATA tak tertutup pengaruhnya
    berhenti di tag penutup penampungnya, supaya title
    rusak tidak menelan tag-tag sehat sesudahnya (#298).

## [0.12.14] - 2026-11-29

### Fixed

- Hasil audit ronde 14 (2 temuan terverifikasi, issue
  #296–#297, keduanya Rendah kualitas tes — jaring pengaman
  diperkuat, tidak ada perubahan perilaku aplikasi. Area A
  bersih total empat ronde berturut-turut):
  - Tes baru mengunci separuh tagXml dari perbaikan #294:
    CDATA tak tertutup di title item tidak lagi bisa
    menelan penutup link tanpa ketahuan CI (#296).
  - Fixture tes #295 diperbaiki supaya sungguh berdaya
    beda: deretan angkanya kini diawali spasi (batas kata
    sungguhan), sehingga assertNull-nya gagal di kode lama
    dan lulus di kode baru (#297).

## [0.12.13] - 2026-11-29

### Fixed

- Hasil audit ronde 13 (2 temuan terverifikasi, issue
  #294–#295, semuanya Rendah — semuanya diperbaiki di rilis
  ini. Area A bersih total tiga ronde berturut-turut):
  - Mailnesia: pindai CDATA pada pencarian penutup tag dan
    pemindai item kini dibatasi ke wilayahnya sendiri —
    CDATA tak tertutup di luar wilayah itu (mis. judul
    kanal) tidak lagi menelan item/tag yang sehat (#294;
    regresi kecil dari perbaikan ronde 12). CDATA tak
    tertutup di DALAM item yang sama tetap membuat item
    itu gugur utuh, sama seperti versi-versi sebelumnya.
  - OtpExtractor: deretan angka yang menyeberangi titik
    potong batas pindai (20.000 karakter) dibuang utuh —
    ujung potongan tidak lagi menjadi batas kata palsu
    yang membaca 6 digit pertama nomor panjang sebagai
    kode verifikasi (#295).

## [0.12.12] - 2026-11-29

### Fixed

- Hasil audit ronde 12 (3 temuan terverifikasi, issue
  #291–#293, semuanya Rendah — semuanya diperbaiki di rilis
  ini. Area A bersih total dua ronde berturut-turut):
  - Mailnesia: ekstraksi isi kini merangkai per segmen —
    SEMUA seksi CDATA dibuka bungkusnya (termasuk enkode
    terbelah yang wajib dipakai generator RSS untuk isi
    ber-literal ]]>), dan teks di luar CDATA didekode
    entitasnya seperti jalur non-CDATA (#291, #292).
  - Tes CDATA #290 dilengkapi teks ekor sungguhan di
    fixture-nya, sesuai klaim komentarnya (#293).

## [0.12.11] - 2026-11-29

### Fixed

- Hasil audit ronde 11 (3 temuan terverifikasi, issue
  #288–#290, semuanya Rendah — semuanya diperbaiki di rilis
  ini; 1 dugaan dibatalkan: CDATA description tak tertutup
  yang kini menghasilkan isi kosong dinilai pertukaran
  yang dapat diterima, sejajar pembatalan ronde 10. Area A
  ronde ini bersih total tanpa temuan):
  - Catchmail: pengupas kutip nama pengirim diperketat —
    pasangan pembungkus hanya dikupas bila isinya tanpa
    kutip sama sekali (nama berlapis kutip dibiarkan apa
    adanya, bukan dimutilasi), dan kutip tunggal hanya
    dikupas bila berada di tepi nama (kutip di tengah
    dibiarkan) (#288, #289).
  - Mailnesia: CDATA kini dikenali di posisi mana pun di
    dalam tag — spasi sebelum CDATA atau teks ekor
    sesudahnya tidak lagi membocorkan markup CDATA mentah
    ke tampilan isi email (#290).

## [0.12.10] - 2026-11-29

### Fixed

- Hasil audit ronde 10 (8 temuan terverifikasi, issue
  #280–#287, semuanya Rendah — semuanya diperbaiki di rilis
  ini; 1 dugaan dibatalkan: CDATA tak tertutup yang menelan
  item dinilai pertukaran yang dapat diterima, tidak lebih
  buruk dari perilaku lama):
  - Konsistensi salinan-pemenang: di tempmail.now dedupe
    kini berjalan SEBELUM cache isi dibangun, dan di
    tempmail.is isi hanya dicatat untuk kemunculan pertama
    id — baris di daftar dan detail yang dibuka selalu
    salinan yang sama (#280, #281).
  - Parser RSS Mailnesia: ekstraksi tag kini sadar CDATA
    juga — literal "</description>" di dalam isi email
    tidak lagi memotong isi dan membocorkan prefix CDATA
    mentah (#286).
  - Catchmail: kutip tepi tunggal yang tak berpasangan
    pada nama pengirim kini dikupas (pasangan internal
    seperti Bank "BCA" tetap utuh) (#284); kurung kosong
    tanpa nama tidak lagi bocor sebagai teks "<>" (#285).
  - Penjaga nama-sama-dengan-alamat ThrowawayMail kini
    terkunci tes unit (#287).

### Changed

- Workflow Build: pemicu push dibatasi ke branch main —
  PR dari branch di repo sendiri (termasuk semua PR
  Dependabot) tidak lagi menjalankan build yang sama dua
  kali; PR tetap tercakup pemicu pull_request (#283).

### Removed

- DropMailProvider.waktuLokal yang yatim sejak #205
  dihapus beserta tesnya, menyusul kelas #261/#271 (#282).

## [0.12.9] - 2026-11-29

### Fixed

- Hasil audit ronde 9 (7 temuan terverifikasi, issue
  #273–#279, semuanya Rendah — semuanya diperbaiki di rilis
  ini; 1 dugaan dibatalkan: pertukaran risiko #266 dinilai
  ulang lewat port 1:1 dan keputusannya dipertahankan —
  manfaatnya pola instruksi 2FA yang lazim, biayanya butuh
  empat syarat sekaligus plus bentuk tunggal tak baku):
  - Jaminan "satu id satu baris" kini berlaku di SEMUA
    provider: tempmail.now, Mailcat, DropMail, dan
    tempmail.plus ikut didedupe menurut id (#273).
  - tempmail.is: id pesan yang hadir tapi non-numerik
    (mis. UUID) tidak lagi runtuh ke id "0" bersama yang
    saling menimpa — id string dipertahankan apa adanya,
    kursor delta tetap hanya maju untuk id numerik (#274).
  - Parser RSS Mailnesia sadar CDATA: literal "</item>"
    di dalam isi email tidak lagi memotong item di
    tengah (#278).
  - Catchmail: pengupas kutip nama pengirim kini hanya
    membuang pasangan kutip yang cocok — nama seperti
    Bank "BCA" tidak rusak lagi (#275); alamat kosong di
    dalam kurung tampil sebagai nama saja, bukan
    "Nama <>" (#276).
  - ThrowawayMail: pengirim tidak lagi tampil ganda
    "a@b.com <a@b.com>" bila nama sama dengan alamat
    (#277).
  - Tes dedupe Mailnesia kini membuktikan salinan yang
    menang adalah kemunculan pertama (kedua item fixture
    dibuat berbeda isi) (#279).

## [0.12.8] - 2026-11-29

### Fixed

- Hasil audit ronde 8 (7 temuan terverifikasi, issue
  #266–#272, semuanya Rendah — semuanya diperbaiki di rilis
  ini; 3 dugaan lain dibatalkan dengan bukti, termasuk pola
  waktu spasi yang berlaku global — format terverifikasi
  semua provider memang ISO ber-T/berzona):
  - Kata kerja Inggris "point" tidak lagi menelan kode OTP:
    kata dwifungsi itu dikeluarkan dari himpunan kata
    satuan (tetap "points"), sejajar keputusan #247 untuk
    "type"/"input" — "Enter 4455; point the scanner..." kini
    kodenya tertangkap (#266).
  - Dedupe daftar kini seragam di semua provider daftar:
    Catchmail dan ThrowawayMail ikut didedupe menurut id,
    menyusul #263 (#270); dedupe Mailnesia dipindah ke
    fungsi urai murni uraiRss supaya terkunci tes unit
    (#269).
  - Catchmail kini mempertahankan nama tampil pengirim
    ("Nama <a@b.com>") sesuai konvensi #182, bukan
    membuangnya (#272).
  - Tes waktu: tafsir lokal pola waktu berpisah spasi kini
    terkunci dengan tes berzona Asia/Jakarta — perubahan
    zona diam-diam akan menggagalkan CI (#268).

### Removed

- Konfigurasi mati pasca-migrasi AGP 9: deklarasi versi
  plugin Kotlin di build akar (tidak lagi diterapkan di
  mana pun — versi Kotlin ditentukan AGP sendiri; PR
  Dependabot untuknya sia-sia) dan baris kotlin.code.style
  yang tidak lagi dibaca (#267).
- RestmailProvider.waktuLokal yang yatim sejak #226
  dihapus beserta tesnya, menyusul kelas #261 (#271).

## [0.12.7] - 2026-11-29

### Changed

- Pembaruan dependensi (PR Dependabot #193–#199, dikerjakan
  atas perintah owner): Android Gradle Plugin 8.7.3 → 9.5.3
  (PR #194 diterapkan manual karena konflik dengan bump
  Kotlin; AGP 9 memakai Kotlin built-in — plugin
  kotlin.android dilepas dari modul dan kotlinOptions diganti
  kotlin.compilerOptions), Gradle wrapper 8.11.1 → 9.9.2,
  Kotlin 2.0.21 → 2.4.21, appcompat 1.7.0 → 1.8.0, dan
  actions checkout/setup-java/upload-artifact ke versi
  terbaru. Build CI hijau pada kombinasi baru ini.

### Fixed

- Hasil audit ronde 7 (6 temuan terverifikasi, issue
  #260–#265, semuanya Rendah — semuanya diperbaiki di rilis
  ini; 1 dugaan lain dibatalkan dengan bukti):
  - Pengurutan tempmail.plus (#257) kini sungguh bekerja:
    WaktuIso mempelajari pola waktu berpisah spasi
    ("yyyy-MM-dd HH:mm:ss") yang dipakai field time
    tempmail.plus — sebelumnya semua kunci urutannya
    Long.MIN_VALUE dan pengurutannya diam-diam tidak
    berpengaruh (#260).
  - tempmail.is: urutan di dalam satu batch delta kini
    dinormalkan menurut id numerik menurun, sejalan asumsi
    kursor monoton kode itu sendiri (#262).
  - Restmail/Mailnesia: daftar didedupe menurut id — satu
    id satu baris, menyusul InboxKitten (#263).
  - Sisa kelas #242: kata satuan yang terpisah satu tanda
    baca wajar dari angkanya (koma, titik dua, kurung,
    pisah) kini dikenali — titik kalimat tetap menghentikan
    (#264); spasi tak putus (NBSP) dari entitas numerik
    HTML kini dinormalkan jadi spasi biasa (#265).
  - Fungsi waktuTampil tempmail.now yang yatim sesudah
    #256 dihapus beserta tesnya — tes tidak lagi mengunci
    kode mati (#261).

## [0.12.6] - 2026-11-29

### Fixed

- Hasil audit ronde 6 (8 temuan terverifikasi, issue #252–#259:
  1 Sedang, 7 Rendah — semuanya diperbaiki di rilis ini):
  - **Regresi #242 diperbaiki tuntas:** kata satuan yang
    membatalkan penyelamatan perintah kini hanya dinilai pada
    baris yang sama dengan angkanya — kata "Poin" di baris
    berikutnya atau sesudah kalimat lain tidak lagi membuang
    OTP yang sah (#252); kata satuan bersufiks posesif
    ("poinnya", "diskonmu") kini dikenali sebagai satuan
    (#253).
  - Mailcat: pembeda penolakan API kini mensyaratkan penanda
    gabungan "mailcat.ai/errors" — nama host polos di body
    JSON gerbang tidak lagi lolos (#254); komentar basi yang
    bertentangan dengan aturan itu dicabut (#255).
  - tempmail.now: satu penguraian waktu untuk tampilan +
    kunci urutan (sebelumnya dua kali per pesan) (#256).
    tempmail.plus: daftar kini diurutkan terbaru-dulu dari
    sisi aplikasi — semua jalur daftar kini seragam (#257).
  - Detail InboxKitten/Restmail/Mailnesia: jalur fallback
    kini memakai data hasil ambilnya sendiri, bukan membaca
    ulang cache bersama — penekanan gerbang generasi di
    tengah rotasi tidak lagi menggagalkan detail yang
    datanya baru saja berhasil diambil (#258). Restmail
    menyusul pola validasi: nama lokal di-trim dan alamat
    kosong ditolak sebelum generasi disetel (#259).

## [0.12.5] - 2026-11-29

### Fixed

- Hasil audit ronde 5 (10 temuan terverifikasi, issue #242–#251:
  1 Sedang, 9 Rendah — semuanya diperbaiki di rilis ini; 1
  dugaan desain lain dibatalkan sebagai konservatisme yang
  disengaja):
  - **Regresi kata-perintah OTP:** penyelamatan perintah
    ("Gunakan 4455") kini batal bila angka diikuti kata satuan
    bukan-kode — "Pakai 4455 poin untuk diskon" tidak lagi
    tersalin sebagai kode verifikasi (#242). Kata dwifungsi
    kata benda "type"/"input" dikeluarkan dari daftar
    perintah (#247); kata perintah bertanda baca tempel
    ("Gunakan:") kini dikenali (#248).
  - Mailcat: pembeda penolakan API hanya menerima penanda
    khas Mailcat (tautan /errors/ atau mailcat.ai) — problem-
    details generik gerbang tidak lagi lolos sebagai
    penolakan token (#243).
  - Urutan daftar kini dijamin dari sisi aplikasi juga di
    Mailcat (menurut receivedAt) dan tempmail.now (menurut
    date/received_at) — semua provider daftar kini seragam
    terbaru-dulu (#244, #245). Sisa `arr!!` mubazir di
    tempmail.now dibuang (#246).
  - Jalur fallback detail InboxKitten/Restmail/Mailnesia:
    pembacaan cache/peta kedua kini di bawah kunci pasangan
    dengan penjaga alamat divalidasi ulang — pesan "tidak
    ditemukan" palsu dan salah-saji antar-alamat tertutup
    (#249, #250).
  - Gerbang generasi label disetel SESUDAH validasi alamat
    lokal di InboxKitten/Mailnesia — fetch beralamat kosong
    tidak lagi menekan penerbitan fetch yang sah (#251).

## [0.12.4] - 2026-11-29

### Fixed

- Hasil audit ronde 4 (11 temuan terverifikasi, issue #231–#241:
  2 Sedang, 9 Rendah — semuanya diperbaiki di rilis ini):
  - **Sisa regresi penjaga OTP:** kalimat perintah tunggal
    sesudah baris baru ("Gunakan 4455 untuk masuk") kini
    mengklaim kodenya lagi, dan SEMUA baris baru di jendela
    dinilai — pemutus yang lebih awal tidak lagi tertutup
    segmen label-nilai kosong di baris terakhir (#231, #233).
    Semua `lowercase()` di OtpExtractor memakai Locale.ROOT
    (#234).
  - **Penjaga alamat provider sesi (bentuk #201):** penjaga
    babak pertama dan kedua di tempmail.is, tempmail.now, dan
    DropMail kini melaporkan alamat aktif — pembuatan sesi
    diam-diam beralamat berbeda tidak lagi memacetkan inbox
    di alamat mati tanpa kabar (#232).
  - Mailcat: pembeda penolakan API diperkuat — 403 JSON saja
    tidak cukup, wajib ada tanda problem-details khas API
    (field status/title atau tautan /errors/) (#235).
  - Field daftar yang hilang dari respons 200 kini dianggap
    gangguan juga di tempmail.now (emails) dan tempmail.plus
    (mail_list), menyusul pola yang sama di layanan lain
    (#236, #237). Sisa `arr!!` mubazir di tempmail.is dibuang
    (#238).
  - Cache isi Restmail/Mailnesia dan peta wilayah InboxKitten:
    pasangan (isi, label alamat) kini ditulis dan dibaca di
    bawah satu kunci, dan hanya fetch untuk alamat yang
    terakhir diminta yang boleh menerbitkan labelnya — fetch
    basi yang selesai belakangan tidak memundurkan label
    (#239, #240).
  - ThrowawayMail: daftar kini diurutkan terbaru-dulu dari
    sisi aplikasi menurut received_at, tidak lagi percaya
    urutan mentah server (#241).

## [0.12.3] - 2026-11-29

### Fixed

- Hasil audit ronde 3 (12 temuan terverifikasi, issue #219–#230:
  3 Sedang, 9 Rendah — semuanya diperbaiki di rilis ini; 1
  dugaan lain gugur oleh bukti live):
  - **Dua regresi maraton v0.12.2 sendiri:** penjaga konteks
    OTP #216 terlalu luas — baris baru kini hanya pemutus bila
    ada kata nyata antara baris baru dan angka, jadi OTP sah
    berbentuk label-nilai ("Kode:\\n4455") dan gabungan
    subjek+isi tertangkap lagi (#219); kunci alamat cache
    Restmail/Mailnesia kini disetel HANYA sesudah fetch berhasil
    — fetch yang gagal tidak lagi melabeli cache alamat lama
    sebagai milik alamat baru (#220).
  - Mailcat: 403 dari gerbang bot/rate-limit (non-JSON) kini
    dibedakan dari penolakan token API (JSON) — kotak sehat
    tidak dibuang oleh blokir gerbang menyeluruh, baik di
    detail maupun inbox (#221). Kegagalan jaringan pada probe
    Throwaway/Mailcat dibungkus pesan ramah, bukan pengecualian
    mentah (#224).
  - Field daftar yang hilang dari respons 200 kini dianggap
    gangguan, bukan inbox kosong: DropMail tidak lagi
    mengosongkan cache isinya diam-diam (#222) dan inbox
    tempmail.is tidak membeku tanpa sinyal (#223).
  - InboxKitten: detail kini berpenjaga alamat pemilik peta
    wilayah (#227).
  - Efisiensi: stempel Catchmail dan Restmail diurai sekali
    per pesan lewat uraiDanEpoch (Restmail sebelumnya mengurai
    ulang pada setiap perbandingan sortir) (#225, #226).
  - Fallback domain alamat acak Catchmail kini acak dari
    daftar resmi, seragam dengan tempmail.plus (#228).
  - Tes: NowProviderTest mewarisi patok zona UTC bersama
    (#229); tes kontrak provider diperkuat dengan pemeriksaan
    instance segar dan kontrak domains() ditulis di interface
    (#230).

## [0.12.2] - 2026-11-29

### Fixed

- Hasil audit ronde 2 (19 temuan terverifikasi, issue #200–#218:
  1 Tinggi, 2 Sedang, 16 Rendah — semuanya diperbaiki di rilis
  ini):
  - **Regresi maraton v0.12.1 sendiri (#200, Tinggi):**
    `OtpExtractor` bisa crash IndexOutOfBounds untuk email yang
    kalimatnya berakhir tepat di ujung jendela konteks ("Gunakan
    kode ini. 445566") — scan inbox berulang gagal, salin
    otomatis mati, dan detail email pemicu tidak bisa dibuka
    selama email itu ada. Kini berhenti dengan benar di akhir
    teks; penjaga konteks juga memutus pada baris baru (#216).
  - Pemulihan detail ThrowawayMail/Mailcat yang gagal di tengah
    (pembuatan kotak pengganti ikut gagal) tidak lagi membuat
    inbox macet diam-diam di alamat mati — alamat aktif kini
    selalu dilaporkan ke UI (#201).
  - ThrowawayMail: 404 pada satu pesan tidak lagi selalu
    dianggap kotak mati — dibuktikan lewat probe daftar pesan;
    kotak sehat dan email lain di dalamnya tidak ikut terbuang
    (#202). Mailcat: 403 sesaat (gerbang bot) dibuktikan lewat
    probe inbox sebelum kotak dibuang (#209).
  - Waktu: stempel berformat offset tak lazim (+0000) tidak
    lagi terurai sebagian lalu terbaca sebagai waktu lokal
    (#203); tempmail.now menormalkan waktu server ke tampilan
    lokal (#206); Restmail dan Catchmail mengurutkan daftar
    menurut instan terurai, bukan string mentah/urutan server
    (#210, #215); DropMail mengurai stempel sekali saja (#205).
  - tempmail.is: jawaban domain kosong sesaat tidak lagi
    lengket seumur sesi (#204).
  - Cache isi Restmail/Mailnesia hanya dilayani untuk alamat
    pemiliknya (#213); sidik sintetis Mailnesia memakai sidik
    bersama dan memuat isi (#211); nama custom tidak lagi
    kehilangan huruf di locale Turki (#214).
  - HttpSesi: perbandingan host alihan tidak peka huruf (#207).
  - Alamat warisan tidak dibuang diam-diam bila daftar domain
    kosong; kontrak provider tanpa sesi dikunci tes (#217).
  - Kerangka: pemulihan inbox Throwaway/Mailcat pindah ke
    PemulihanSesi bersama (#212), parser WaktuIso disatukan
    (#208), blok patok zona tes disatukan ke kelas dasar (#218).

## [0.12.1] - 2026-11-29

### Fixed

- Hasil audit menyeluruh semua area (36 temuan terverifikasi,
  issue #157–#192: 12 Sedang, 24 Rendah; 33 diperbaiki di rilis
  ini, 3 ditutup sebagai batas desain layanan — #175, #180, #192):
  - Alamat warisan dari kunci simpanan lama tidak lagi terpasang
    ke layanan yang salah — domainnya kini dicocokkan dengan
    layanan aktif (#157), dan callback pembuatan alamat tidak
    lagi menulis prefs/clipboard dari Activity yang sudah mati
    (#168).
  - Macet permanen sesi terputus: token DropMail yang ditolak
    lewat HTTP 200 + errors GraphQL kini disembuhkan (#158), dan
    penolakan {error} tempmail.is ikut memicu pemulihan klien
    (#159); cache domain klien lama ikut dibuang saat reset
    (#160, #176).
  - Buka detail email di ThrowawayMail/Mailcat tidak lagi error
    mentah saat kotak/token kedaluwarsa — dipulihkan dan
    dilaporkan dengan jelas (#161, #162).
  - Id cadangan Restmail memakai sidik isi ganda — dua email
    tidak lagi tertukar isinya (#163); sidik yang sama kini
    dipakai tempmail.is/.now (#170) dan Restmail menampilkan nama
    pengirim (#182).
  - Parser waktu disatukan ke satu implementasi bersama
    (WaktuIso) untuk semua provider (#164, #169, #171); urutan
    DropMail menurut instan terurai, bukan leksikografis (#174).
  - Kerangka pemulihan sesi disatukan (PemulihanSesi) untuk
    tempmail.is, tempmail.now, dan DropMail (#165); sinyal pulih
    ThrowawayMail kini dari kode HTTP angka (#183).
  - HttpSesi: alihan manual meneruskan header pemanggil (#172)
    dan toples kuki dibatasi per host (#173).
  - Catchmail/Mailcat: field daftar yang hilang dari respons
    dilaporkan sebagai gangguan, bukan inbox kosong semu (#177);
    detail Mailcat punya cadangan HTML (#178); judul RSS
    Mailnesia di-trim (#179).
  - OTP: jendela konteks tidak lagi menyeberangi batas kalimat
    (nomor pesanan kalimat berikut tidak diklaim sebagai kode,
    #185) dan pemindaian dibatasi 20 ribu karakter awal (#186).
  - Tes: zona waktu dipatok UTC di semua tes waktu (sebelumnya
    gagal di mesin WIB, #166) dan tes baru untuk IsProvider,
    NowProvider, dan KotakIsi (#167).
  - Kebersihan: cabang `when` ganda digabung (#184), import mati
    dibuang (#181), buildConfig dimatikan (#187),
    contentDescription logo pindah ke strings.xml (#190).
  - CI: lintDebug kini berjalan di workflow Build (#189),
    Dependabot mingguan untuk Gradle + Actions (#188), dan kata
    sandi keystore diteruskan lewat environment, bukan argumen
    proses (#191).

## [0.12.0] - 2026-11-29

### Added

- Tiga layanan baru (total kini 10), semuanya dipilih owner dari
  kandidat yang diverifikasi langsung dan terbukti ujung-ke-ujung
  (email uji dari Gmail tiba <1 menit, isi terbaca, kode
  tertangkap):
  - **Restmail** (restmail.net) — API JSON tanpa sesi: alamat
    nama sendiri @restmail.net, daftar inbox sekalian memuat isi
    teks tiap email. Layanan uji publik lama; email bisa terhapus
    sewaktu-waktu oleh layanannya.
  - **ThrowawayMail** (throwawaymail.app) — kotak surat dibuat
    server (alamat tiga kata acak), berumur ±10 menit; kotak mati
    dipulihkan otomatis ke alamat baru dan UI diberi tahu lewat
    laporan alamat server. Tanpa nama sendiri.
  - **Mailcat** (mailcat.ai) — kotak bertoken per alamat (token
    diterbitkan sekali saat pembuatan); email dihapus server
    sesudah ±1 jam. Token ditolak dipulihkan otomatis seperti
    ThrowawayMail. Tanpa nama sendiri.
- Kandidat yang belum lolos bukti pada ronde ini: **tempinbox.xyz**
  — API hidup dan inbox kosong terbaca, tetapi email uji tidak
  tiba sesudah beberapa menit. Dicatat sebagai kandidat tertunda,
  bukan layanan aktif (menyusul inboxes.com + mailforspam.com
  dari ronde 2026-11-28).

### Tests

- RestmailProviderTest, ThrowawayProviderTest, MailcatProviderTest
  baru: komposisi alamat + penolakan domain asing/nama sendiri,
  tampilan pengirim, dan format waktu dari stempel persis email
  uji sungguhan (termasuk pecahan mikro 6 digit ThrowawayMail).

## [0.11.1] - 2026-11-28

### Fixed

- Waktu email Catchmail tampil kosong: API mengirim pecahan
  detik 6 digit (mikro, mis. "...49.753000+00:00") yang ditolak
  parser tanggal ketat sebagai milidetik di luar rentang 0-999,
  sehingga seluruh penguraian waktu gagal. Pecahan kini dipotong
  ke 3 digit milidetik sebelum diurai. Tag v0.11.0 gagal di CI
  tepat pada tes kasus ini dan tidak pernah terbit — rilis ini
  rilis pertama yang memuat layanan Catchmail.

## [0.11.0] - 2026-11-28

### Added

- Layanan ketujuh: **Catchmail** (catchmail.io) — dipilih owner
  dari saran yang diverifikasi langsung (ketiga kandidat disetujui,
  hanya Catchmail yang lolos bukti ujung-ke-ujung). API JSON tanpa
  sesi dan tanpa kunci: daftar kotak masuk dan isi email (teks,
  atau HTML yang diubah ke teks) lewat `api.catchmail.io/api/v1`.
  Alamat nama sendiri di 3 domain: catchmail.io, mailistry.com,
  zeppost.com. Pengirim berbentuk "<alamat>" dibersihkan ke alamat
  polos, waktu ISO 8601 ditampilkan sebagai tanggal + jam lokal.
- Kandidat lain yang disetujui owner tapi BELUM lolos bukti, jadi
  belum dirilis: **inboxes.com** dan **mailforspam.com** — API
  keduanya hidup dan inbox kosong terbaca, tetapi dua email uji
  dari Gmail tidak pernah tiba sesudah 48 kali pengecekan selama
  ±14 menit (tanpa pemberitahuan pantulan dari Gmail). Keduanya
  dicatat sebagai kandidat tertunda, bukan layanan aktif.

### Tests

- CatchmailProviderTest baru: daftar domain, komposisi alamat
  acak/custom + penolakan domain asing, pembersih pengirim kurung
  sudut (contoh persis email uji sungguhan), dan format waktu ISO
  berpecahan mikro (stempel persis email uji sungguhan).

## [0.10.2] - 2026-11-25

### Changed

- Kolom alamat email dipindah tepat ke bawah tombol Salin/Ganti
  Email; pemilih layanan kini sesudah kolom alamat (permintaan
  owner dari uji perangkat v0.10.1). Urutan kartu kini: tombol
  salin/ganti, alamat, layanan, lalu nama sendiri.

## [0.10.1] - 2026-11-25

### Changed

- Tombol **Salin Email** dan **Ganti Email** dipindah ke paling
  atas kartu alamat, di atas pemilih layanan (permintaan owner
  dari uji perangkat v0.10.0). Urutan kartu kini: tombol salin/
  ganti, layanan, alamat, lalu nama sendiri. Id tombol tidak
  berubah, jadi kabel klik di MainActivity tidak berubah.

## [0.10.0] - 2026-11-25

### Added

- Layanan kelima: **DropMail** (dropmail.me) — dipilih owner dari
  saran yang diverifikasi langsung. API GraphQL berbasis token +
  sesi: token gratis dibuat lewat API tanpa akun (umur 1 hari —
  umur panjang ditolak gerbang captcha/credits, jadi token mati
  dibuat ulang diam-diam), sesi ±10 menit yang diperpanjang tiap
  akses dan dipulihkan otomatis bila mati, dengan alamat baru
  dilaporkan ke UI. Nama alamat ditentukan server (domain
  berganti-ganti, mis. emlpro.com / dropmail.me / 10mail.org);
  isi email ikut di daftar sebagai teks polos. HttpSesi kini
  punya postJson — pembuat token dan GraphQL DropMail menolak
  body form (HTTP 400).
- Layanan keenam: **Mailnesia** (mailnesia.com) — dipilih owner
  dari saran yang diverifikasi langsung. Kotak masuk publik
  menurut nama yang dibaca lewat feed RSS: tiap item membawa
  subjek + pengirim, isi teks lengkap, tanggal, dan id pesan,
  jadi tidak ada panggilan detail terpisah. Alamat nama sendiri
  @mailnesia.com (satu domain).
- Keduanya terbukti ujung-ke-ujung sebelum dirilis: email uji
  berkode tiba, terbaca, dan kodenya terdeteksi dari subjek
  maupun isi.

### Tests

- DropMailProviderTest baru: daftar domain kosong, penolakan
  nama sendiri, dan format waktu ISO GraphQL (termasuk stempel
  email uji sungguhan).
- MailnesiaProviderTest baru: daftar domain, komposisi alamat
  acak/custom, penolakan domain asing, format waktu RSS, dan
  pengurai RSS atas salinan persis feed email uji sungguhan
  (termasuk subjek yang memuat pemisah dan id non-angka yang
  jatuh ke id sintetis).

## [0.9.0] - 2026-11-25

### Added

- Layanan keempat: **InboxKitten** (inboxkitten.com) — dipilih
  owner dari saran yang diverifikasi langsung. API JSON tanpa
  sesi dan tanpa kunci; alamat nama sendiri @inboxkitten.com
  (satu domain); daftar inbox membawa kepala email Mailgun
  (pengirim/subjek/waktu epoch), isi diambil per email lewat
  getHtml dan dibersihkan dengan htmlToText yang sama seperti
  jalur HTML tempmail.plus. Terbukti ujung-ke-ujung sebelum
  dirilis: email uji berkode tiba, terbaca, dan kodenya
  terdeteksi dari subjek maupun isi. Kandidat lain yang dicek
  hari yang sama: tempmail.lol kini mewajibkan kunci akun,
  mail.gw tidak terjangkau, 1secmail sudah mati.

### Tests

- KittenProviderTest baru: daftar domain, komposisi alamat
  acak/custom, penolakan domain asing, dan format waktu dari
  epoch detik (termasuk stempel email uji sungguhan).

## [0.8.10] - 2026-11-25

Hasil Maraton-16 (Audit-16: 4 temuan, issue #153–#156 — semuanya
Rendah: konstanta FNV yang keliru tulis dan sisa kalibrasi daftar
tertutup serta elipsis; Area B bersih empat ronde berturut-turut).

### Fixed

- tempmail.plus: konstanta basis fnv1a dibetulkan ke nilai
  FNV-1a standar 0x811C9DC5 — nilai awal sebelumnya salah tulis
  (0xE9A4CA31) sehingga klaim "FNV-1a" tidak cocok dengan
  rujukan mana pun, walau sifat pemisah tabrakannya tetap
  bekerja (issue #153).
- Penjaga OTP: "etc." masuk daftar singkatan bukan-batas —
  terekspos oleh ambang 3 huruf baru (issue #154); penghubung
  baris ditambah yaitu/yakni/namely (issue #155); penilaian
  batas kalimat kini melompati rentetan titik, jadi kalimat
  yang berakhir elipsis tetap memutus ikatan label
  (issue #156).

### Tests

- Tes baru: "etc." bukan batas; penghubung yaitu/yakni
  sesudah baris baru tidak memutus ikatan; elipsis sesudah kata
  penutup tetap batas kalimat.

## [0.8.9] - 2026-11-25

Hasil Maraton-15 (Audit-15: 5 temuan, issue #148–#152 — semuanya
Rendah: sidik ganda plus yang ternyata tidak merdeka, dan tepi
kalibrasi aturan batas kalimat struktural; Area B bersih tiga
ronde berturut-turut).

### Fixed

- tempmail.plus: komponen kedua sidik id sintetis diganti
  FNV-1a. Dua hashCode polinomial basis-31 atas susunan kolom
  berbeda ternyata tidak merdeka — tabrakan satu kolom
  berpanjang sama (subjek "Aa" vs "BB") menembus keduanya
  sekaligus; FNV-1a berstruktur beda sehingga kelas tabrakan
  itu tidak lolos (issue #148).
- Penjaga OTP: ambang kata penutup batas kalimat turun ke
  3 huruf — kalimat berakhir "ini"/"itu" yang sangat umum
  tidak lagi menelan OTP kalimat berikut (issue #149);
  singkatan alamat/administrasi prov, kec, kel, kab, yth, alm
  masuk daftar bukan-batas (issue #151); kalimat baru berhuruf
  kecil sesudah kata penutup panjang (>=5 huruf) ikut dianggap
  batas kalimat (issue #150); kata penghubung tunggal sesudah
  baris baru (adalah/is/ialah) adalah kelanjutan label, bukan
  kalimat baru (issue #152).

### Tests

- Tes baru: kata penutup 3 huruf umum adalah batas; singkatan
  prov/kec bukan batas; kalimat berhuruf kecil sesudah kata
  panjang adalah batas; penghubung tunggal sesudah baris baru
  tidak memutus ikatan label.

## [0.8.8] - 2026-11-25

Hasil Maraton-14 (Audit-14: 5 temuan, issue #143–#147 — semuanya
Rendah: tabrakan sidik id sintetis dan kalibrasi pemutus ikatan
label kode pos; Area B bersih dua ronde berturut-turut).

### Fixed

- tempmail.plus: sidik id sintetis digandakan — dua hash dari
  susunan kolom berbeda plus panjang tripel. Satu hashCode
  32-bit saja bisa bertabrakan antar email berbeda (subjek "Aa"
  vs "BB") dan email kedua lalu tidak pernah dipindai; kini
  tabrakan butuh kedua hash sekaligus (issue #143).
- Penjaga OTP: deteksi batas kalimat menjadi struktural — titik
  hanya batas kalimat bila kata sebelumnya minimal 4 huruf,
  bukan singkatan, dan diikuti huruf kapital/angka/akhir teks;
  singkatan di luar daftar (dsb./dll./tgl./PT.) tidak lagi
  memutus ikatan label secara keliru (issue #144). Titik tanpa
  kata sebelumnya ("Kode pos.", elipsis) bukan batas kalimat
  (issue #145). Penjaga konteks kini memakai pemutus ikatan
  yang sama dengan jalur cadangan termasuk aturan baris baru
  (issue #146), dan baris baru memutus ikatan juga bila kata
  nyata berada sesudahnya — label yang menutup barisnya sendiri
  tidak lagi mengikat kalimat OTP di baris berikut
  (issue #147).

### Tests

- Tes baru: singkatan di luar daftar bukan batas; titik
  menempel sesudah frasa bukan batas; frasa pos baris
  sebelumnya tidak menelan OTP konteks; label penutup baris
  tidak mengikat kalimat baris berikut.

## [0.8.7] - 2026-11-25

Hasil Maraton-13 (Audit-13: 4 temuan, issue #139–#142 — semuanya
Rendah: penyelesaian akar keluarga id sintetis, dan kalibrasi
pemutus batas kalimat di kedua penjaga OTP; Area B bersih).

### Fixed

- tempmail.plus: id sintetis email tanpa `mail_id` kini sidik
  isi saja — pembeda peringkat kembar dibuang. Dua email
  bertripel identik memang tidak bisa dibedakan secara stabil
  (tiga percobaan posisi/peringkat selalu bergeser pada mutasi
  daftar tertentu), dan tidak perlu: kode untuk item tanpa-id
  hanya berasal dari subjek yang menjadi bagian sidik itu
  sendiri. Id kini stabil terhadap semua mutasi daftar
  (issue #139).
- Penjaga OTP: deteksi batas kalimat kini sadar singkatan —
  titik pada "Jl."/"hal."/"No." dan inisial bukan lagi batas
  kalimat, jadi ikatan label kode pos tidak putus oleh singkatan
  (issue #140); baris baru tepat sesudah label ("Postal code:"
  lalu nilainya di baris berikut) bukan pemutus ikatan, hanya
  baris baru yang didahului kata nyata yang memutus
  (issue #141); penjaga jalur konteks kini ikut memutus ikatan
  pada batas kalimat, selaras jalur cadangan — OTP 4 digit
  tanpa pemicu sesudah kalimat kode pos tidak lagi tertelan
  (issue #142).

### Tests

- Tes baru: titik singkatan bukan batas kalimat; baris baru
  sesudah label bukan pemutus; frasa pos kalimat sebelumnya
  tidak menelan OTP konteks.

## [0.8.6] - 2026-11-25

Hasil Maraton-12 (Audit-12: 4 temuan, issue #135–#138 — semuanya
Rendah: identitas id sintetis, satu jalur refresh yang belum
tergerbang, dan dua celah tepi penjaga label kode pos).

### Fixed

- tempmail.plus: id sintetis email tanpa `mail_id` kini memakai
  peringkat di antara email berkembar-isi yang sama, bukan posisi
  daftar — posisi terbukti bukan identitas (indeks ekor ikut
  bergeser saat jendela 20 item meluncur atau item ekor terhapus).
  Item tanpa-id tunggal selalu berperingkat sama apa pun mutasi
  daftarnya (issue #135).
- `setEmail` hanya menyegarkan langsung saat layar aktif —
  penyelesaian latar (pembuatan alamat, rotasi alamat server)
  yang mendarat saat layar terjeda tidak lagi melahirkan
  pengambilan inbox di latar; penyegaran tertunda ke rantai poll
  saat layar kembali (issue #136).
- Penjaga OTP jalur cadangan: jendela pandang-balik label
  diperlebar 40 → 120 karakter (frasa kode pos berpenghubung
  panjang tidak lagi lolos sebagai OTP), dan batas kalimat kini
  memutus ikatan label (frasa kode pos di kalimat sebelumnya
  tidak lagi menelan OTP tanpa pemicu di kalimat ini)
  (issue #137, #138).

### Tests

- Tes baru: kode pos berpenghubung panjang dilewati; batas
  kalimat memutus ikatan label.

## [0.8.5] - 2026-11-25

Hasil Maraton-11 (Audit-11: 6 temuan, issue #129–#134 — semuanya
Rendah: sisa stabilitas id sintetis, satu cabang polling yang belum
tergerbang, dan penyempurnaan penjaga kode pos jalur cadangan).

### Fixed

- tempmail.plus: posisi pada id sintetis email tanpa `mail_id`
  kini dihitung dari EKOR daftar — email baru yang menumpuk di
  kepala tidak lagi menggeser id item lama, jadi kode lama tidak
  tersalin ulang menimpa kode yang lebih baru (issue #129).
- Cabang segera penjadwal refresh tertunda ikut digerbang keadaan
  polling — penyelesaian refresh yang tiba sesudah layar dijeda
  tidak lagi melahirkan satu pengambilan di latar (issue #130).
- Penjaga OTP jalur cadangan disempurnakan: semua kandidat
  ditelusuri (kandidat pertama yang ditolak penjaga tidak lagi
  membunuh kandidat sah berikutnya); label kode pos berbasis
  frasa — label berjarak ("kode pos anda adalah 123456") ikut
  dikenali, label milik angka lain tidak menelan kode berikutnya;
  kata "zip" di dalam unzip/gzip atau sebagai kata biasa bukan
  lagi label, label telanjang ZIP/Postal wajib titik dua; sufiks
  posesif Sunda "-na" ikut dikenali (issue #131, #132, #133,
  #134).

### Tests

- Tes baru: kandidat sah sesudah kode pos tetap ketemu; kode pos
  berjarak dilewati di jalur cadangan; "unzip"/"file zip" tidak
  menelan kode; "kode posna" dilewati.

## [0.8.4] - 2026-11-25

Hasil Maraton-10 (Audit-10: 4 temuan, issue #125–#128 — semuanya
Rendah: sisa id sintetis plus, gerbang lifecycle jadwal refresh,
dan kelengkapan penjaga kode pos).

### Fixed

- tempmail.plus: id sintetis email tanpa `mail_id` dibedakan per
  posisi daftar (dua email kembar tidak lagi tertelan penanda yang
  sama), dan membuka email tanpa id kini memberi pesan jujur
  "tidak memberi id — isinya tidak tersedia", bukan "sudah
  terhapus" (issue #125).
- Jadwal refresh tertunda digerbang keadaan polling di titik
  penjadwalan DAN titik nyala — penyelesaian refresh yang terlambat
  sesudah layar dijeda tidak lagi melahirkan pengambilan di latar
  (issue #126).
- Penjaga OTP: sufiks posesif "-kau/-anda" ikut dikenali, dan
  penjaga label kode pos kini berlaku juga di jalur cadangan
  (angka 6 digit dan angka terpencar) — "Kode pos: 123456" tidak
  lagi tampil sebagai kode verifikasi (issue #127, #128).

### Tests

- Tes baru: "kode poskau/posanda" dilewati; "Kode pos: 123456",
  "Kode pos: 123 456", dan "ZIP code: 123 456" dilewati.

## [0.8.3] - 2026-11-25

Hasil Maraton-9 (Audit-9: 6 temuan, issue #119–#124 — semuanya
Rendah: konsistensi antarlaysan dan celah tepi penjaga OTP/teks).

### Fixed

- tempmail.is: satu elemen `messages[]` yang bukan objek dilewati,
  bukan menggagalkan seluruh pengambilan inbox dengan pesan JSON
  mentah (issue #119).
- tempmail.plus: item tanpa `mail_id` memakai kunci sidik isi,
  bukan id kosong bersama yang membuka email yang salah (issue #120).
- Refresh tertunda terjadwal menjadi Runnable bernama: dibatalkan
  saat layar dijeda/ditutup dan tidak bertumpuk (issue #121).
- Penjaga OTP: frasa "zip code" yang mendahului pemicu lain tidak
  lagi menelan kode yang sah, dan sufiks posesif "kode posku/posmu"
  ikut dikenali sebagai kode pos (issue #122, #124).

### Changed

- `htmlToText` menerjemahkan entitas dalam SATU lintasan (regex
  gabungan numerik/hex/bernama): hasil decode tidak dipindai ulang,
  jadi teks berkode ganda tetap tampil sebagai teks, dan skema
  karakter penanda yang tertukar di karakter langka dibuang total
  (issue #123).

### Tests

- Tes baru: kode sesudah "zip code" tetap terdeteksi, "kode
  posku/posmu" dilewati, dan decode satu lintasan tidak menukar
  karakter U+E000/U+FFFE milik pengirim maupun hasil decode-nya.

## [0.8.2] - 2026-11-25

Hasil Maraton-8 (Audit-8: 13 temuan, issue #106–#118 — self-review
Maraton-7: cabang gagal pemulihan sesi, kebersihan laporan alamat,
dan penajaman tepi penjaga OTP).

### Fixed

- Pemulihan sesi/klien yang ikut gagal kini tetap melaporkan alamat
  barunya, jadi polling tidak terbungkam permanen oleh penjaga alamat
  basi (issue #106).
- Laporan alamat hasil pemulihan tempmail.is dibersihkan saat alamat
  dicatat lewat jalur biasa — ganti alamat manual tidak lagi ditarik
  kembali ke alamat pemulihan (issue #107).
- Pemicu pemulihan klien tempmail.is dipersempit ke HTTP 401/403/404;
  5xx/429 tidak lagi membuang alamat yang sehat (issue #108).
- Satu elemen `emails[]` tempmail.now yang bukan objek dilewati,
  bukan menggagalkan seluruh pengambilan inbox (issue #109).
- Sisa pesan JSONException mentah di tempmail.is (daftar domain,
  alamat acak/custom) dibungkus pesan yang bisa dipahami (issue #110).
- Pesan tempmail.is tanpa kolom id memakai kunci sidik isi, bukan
  runtuh ke id "0" bersama (issue #111).
- Penilaian kematian kuki: Max-Age mendahului Expires sesuai
  RFC 6265 (issue #112).
- Refresh tertunda sesudah kegagalan menunggu jeda backoff polling —
  tidak lagi beruntun tanpa jeda saat jaringan mati (issue #113).
- Percobaan ulang pembuatan alamat menjadi Runnable bernama yang
  dibatalkan saat ganti layanan/destroy, dan berjalan diam-diam
  tanpa toast berulang (issue #114, #115).
- Penjaga OTP: frasa "kode posnya" ikut dikenali sebagai kode pos,
  dan kata berakhiran "zip" (unzip/gzip) tidak lagi menolak kode
  yang sah (issue #116, #117).
- Karakter U+E000 asli di isi email tidak lagi berubah menjadi "&"
  saat ditampilkan (issue #118).

### Tests

- Tes baru: "kode posnya" dilewati, "unzip code" tetap terdeteksi,
  dan karakter penanda asli pengirim utuh sesudah htmlToText.

## [0.8.1] - 2026-11-25

Hasil Maraton-7 (Audit-7: 26 temuan, issue #80–#105 — self-review
Maraton-6: pemulihan sesi yang aman, penjaga OTP yang lebih ketat,
pemulihan pembuatan alamat, dan penguncian tes).

### Fixed

- tempmail.now: pemulihan sesi hanya jalan untuk penolakan sesi oleh
  server (HTTP 401/403/404) — timeout jaringan biasa tidak lagi
  membuang alamat yang sehat, dan alamat hasil pemulihan kini
  dilaporkan ke layar (issue #80).
- tempmail.is: klien yang uuid-nya ditolak server kini dipulihkan
  dengan klien baru dan alamatnya dilaporkan ke layar (issue #82);
  delta kotak masuk dua fase — kursor hanya maju sesudah seluruh
  batch teruraikan, satu pesan rusak tidak lagi menghilangkan pesan
  lain (issue #83); daftar delta dibatasi 100 pesan dengan dedupe
  O(1) (issue #86).
- Penjaga alamat basi babak kedua di kedua provider sesi: sesi baru
  yang beralamat berbeda tidak diserahkan untuk label alamat lama
  (issue #91); cache isi tempmail.now dibersihkan saat ganti alamat
  (issue #92).
- OTP: penjaga "kode pos" tidak lagi bisa dilewati pemicu lain yang
  mendahului, varian "Kode-pos", maupun "ZIP code"/"postal code";
  pola terpencar menolak nomor telepon berpemisah spasi (issue #85,
  #99, #100, #101).
- UI: ketukan Pakai/Ganti saat pembuatan alamat berjalan memberi
  umpan balik dan nama yang diketik tidak terhapus (issue #84);
  refresh yang tertelan refresh lain kini diingat dan dijalankan
  sesudahnya (issue #94); domain layanan lama dikosongkan saat ganti
  layanan (issue #95); baris status dibersihkan saat ganti
  layanan/alamat (issue #96); handler gagal refresh memeriksa
  provider (issue #97); pembuatan alamat awal yang gagal dicoba
  ulang otomatis sampai 3 kali dan tombol Segarkan memicu pembuatan
  alamat (issue #98); eviksi penanda email yang sudah dicek memakai
  kunci yang sama dengan penandaan (issue #93).
- tempmail.plus: polling dan buka detail tidak lagi saling menunggu
  di satu kunci HTTP (issue #87).
- Sisa jalur JSONException mentah dibungkus pesan yang bisa dipahami
  (issue #88); Expires kuki diuraikan sungguhan (issue #89);
  KotakIsi sepenuhnya tersinkron (issue #90); htmlToText tidak lagi
  men-decode ampersand numerik dua kali (issue #102).

### Changed

- Entri changelog [0.8.0] yang tertinggal dari commit rilis kini
  masuk riwayat, dan catatan rilis v0.8.0 di GitHub diperbarui
  (issue #81).
- Workflow Release tidak lagi bisa di-dispatch manual dari ref lain
  (mencegah APK rilis terbit tertimpa build commit lain) (issue #105).

### Tests

- Tes komposisi PlusProvider sungguhan menggantikan tes tautologi;
  perilaku encPath terkunci tes unit (issue #103, #104).

## [0.8.0] - 2026-11-25

Hasil Maraton-6 (Audit-6: 44 temuan, issue #36–#79 — kestabilan
layanan berbasis sesi, keamanan pasangan alamat+layanan, efisiensi).

### Fixed

- tempmail.is: pembuatan klien kini dikunci — dua thread tidak lagi
  bisa membuat dua klien berbeda (alamat tampil selalu cocok dengan
  inbox yang dicek); respons sukses-sebagian tidak lagi merusak
  keadaan provider secara permanen.
- tempmail.now: sesi yang mati di server kini dibuang dan dibuat baru
  secara otomatis (dulu macet permanen sampai aplikasi dipaksa
  berhenti); token CSRF disegarkan saat ganti alamat ditolak 403.
- Ganti layanan tidak lagi mencampur layanan baru dengan alamat lama:
  kode OTP layanan baru tidak tersalin di bawah alamat lama, dan
  dialog email alamat lama tidak muncul di atas alamat baru.
- Polling tempmail.is memakai delta (known_message_id): isi email
  lama tidak diunduh ulang tiap 8 detik.
- Cache isi email diganti atomik dan disatukan (KotakIsi): tidak ada
  lagi "email tidak ditemukan" palsu atau isi tertukar antar email.
- Ekstraktor OTP tidak lagi menelan kode pos ("Kode pos: 40286") dan
  potongan nomor telepon (0812-345-678) sebagai kode verifikasi.
- Waktu email tempmail.is ditampilkan dalam zona waktu perangkat
  (dulu UTC mentah, meleset 7 jam untuk WIB).
- Tombol Ganti Email/Pakai tidak mengantre di belakang pindaian OTP
  polling (executor aksi terpisah) dan dijaga dari ketukan beruntun.
- Keadaan alamat kosong dijaga: tombol Salin tidak menyalin string
  kosong, polling tidak membuat sesi yatim.
- Kuki penghapusan dari server dihormati; alihan HTTP hanya diikuti
  untuk GET satu host; permintaan per sesi diserialkan.
- Respons non-JSON dari server dilaporkan dengan pesan yang jelas.

### Changed

- TempMailApi kini memakai HttpSesi: satu tumpukan HTTP untuk semua
  layanan (kebijakan timeout/batas body/tampang permintaan seragam).
- Semua teks statis layout dipindah ke strings.xml.
- CI: unit test tidak lagi jalan dua kali tiap rilis; artefak debug
  beretensi 7 hari; langkah terbit rilis idempoten; semua action
  GitHub di-pin ke SHA commit.

### Removed

- Kode mati: AddressGenerator.randomAddress() dan sisa komentar basi
  pasca-pencabutan layanan net.

## [0.7.2] - 2026-11-25

### Removed

- Layanan tempmail.net dan tempail.com dicabut atas keputusan owner.
  Gerbang bot Cloudflare keduanya tetap menolak aplikasi dari
  perangkat (HTTP 403) walau header sudah disamarkan seperti
  peramban di v0.7.1, dan email uji ke tempmail.net tidak pernah
  tiba. Layanan yang tersisa: tempmail.plus, tempmail.is,
  tempmail.now.

## [0.7.1] - 2026-11-25

### Fixed

- tempail.com menolak aplikasi dengan HTTP 403 (gerbang bot
  Cloudflare) sehingga alamat gagal dibuat di perangkat. Header
  permintaan layanan berbasis sesi kini menyerupai peramban Android
  beneran (User-Agent Chrome + Accept + Accept-Language), bukan
  lagi identitas aplikasi polos.

## [0.7.0] - 2026-11-25

### Added

- Multi-layanan: kini ada 5 layanan email sekali pakai yang bisa
  dipilih di kartu alamat — tempmail.plus (bawaan), tempmail.is,
  tempmail.now, tempmail.net, dan tempail.com. Semua API dipetakan
  dan diuji langsung dengan email uji beneran sebelum dibangun.
- tempmail.is mendukung alamat nama sendiri (domain vgmale.com,
  ogzmail.com, ozvmail.com) seperti tempmail.plus.
- Layanan berbasis sesi (tempmail.now, tempmail.net, tempail.com)
  memakai alamat acak dari server; blok "Pakai nama sendiri"
  disembunyikan untuk layanan yang tidak mendukungnya.
- Alamat tempmail.now yang kedaluwarsa (±30 menit) otomatis
  mengikuti alamat baru yang dilaporkan server.

### Notes

- Keluarga tempmail.net/tempail.com tidak menampilkan judul email
  sama sekali dari servernya; deteksi kode verifikasi tetap jalan
  dari isi email.
- Kedatangan email uji ke tempmail.now dan tempmail.net belum
  terkonfirmasi saat rilis (inbox tetap kosong selama pengujian);
  parser keduanya dibangun dari format yang terbukti di situs
  yang sama/keluarga yang sama dan perlu verifikasi pemakaian nyata.

## [0.6.3] - 2026-11-25

### Fixed

- Tepian layar dibuat lebih lega atas masukan uji perangkat
  v0.6.2 ("tepian terlalu mepet"): jarak tepi luar 16dp → 24dp,
  jarak tepi dalam kartu alamat 14dp → 18dp, dan jarak kartu dari
  kepala layar ikut dilonggarkan.

## [0.6.2] - 2026-11-25

### Fixed

- Ikon status bar (jam, sinyal, baterai) kini gelap sehingga terbaca
  jelas di atas latar terang aplikasi — sebelumnya putih dan nyaris
  tidak terlihat (terlihat pada screenshot uji perangkat v0.6.1).

## [0.6.1] - 2026-11-25

### Fixed

- Perbaikan kosmetik dari uji perangkat di HP (screenshot 2026-11-25):
- Kepala layar tidak lagi tertutup jam status bar di Android 15
  (jarak aman sistem di tata letak akar).
- Baris "Pakai nama sendiri" ditumpuk vertikal: pilihan domain
  selebar kartu, kolom nama lega di baris bawahnya — hint
  "nama sendiri" tidak terpotong lagi.
- Tombol Segarkan kini biru dengan teks putih, seragam dengan
  tombol lain (sebelumnya abu-abu bawaan).

## [0.6.0] - 2026-11-25

### Fixed

- Maraton Audit-4: 1 temuan diperbaiki (issue #35).
- Nomor urut kunci email tanpa mail_id kini dihitung dari ekor daftar,
  jadi kedatangan email identik baru tidak menggeser kunci email lama —
  email lama tidak diperiksa ulang dan kodenya tidak tampil lagi
  seolah baru (#35).

## [0.5.0] - 2026-11-25

### Fixed

- Maraton Audit-3: 2 temuan diperbaiki (issue #33–#34).
- Kode verifikasi salin-otomatis kini hanya untuk kode yang tiba sesudah
  sapuan awal inbox lama tuntas seluruhnya — kode lama dari putaran
  lanjutan sapuan awal tidak lagi tersalin seolah baru tiba (#33).
- Kunci penanda email tanpa mail_id ditambah nomor urut kemunculan,
  sehingga dua email identik tanpa id pun masing-masing diperiksa (#34).

## [0.4.0] - 2026-11-25

### Fixed

- Maraton Audit-2: 8 temuan diperbaiki (issue #25–#32).
- Daftar inbox kini tampil segera; pemindaian kode menyusul di belakang
  dan dibatasi 5 pengambilan isi per putaran (#25). Ambil isi yang gagal
  menyerah sesudah 3x percobaan, tidak dicoba ulang selamanya (#26).
- htmlToText: entitas numerik diterjemahkan per titik kode penuh (emoji
  utuh) dan nilai mustahil tidak lagi membuat email gagal dibuka (#27).
- Baca email satu pada satu waktu — ketukan beruntun tidak menumpuk
  dialog (#28). fetchDetail memeriksa field result seperti fetchInbox
  (#29). Email tanpa mail_id memakai kunci gabungan (#30). Rantai
  polling tidak bisa ganda dari onResume (#31). Catatan rilis kini
  diambil dari CHANGELOG versi bersangkutan (#32).

## [0.3.0] - 2026-11-25

### Fixed

- Maraton Audit-1: 24 temuan diperbaiki (issue #1–#24).
- Kode verifikasi tidak hilang permanen bila ambil isi email gagal sesaat
  (#1); deteksi kode memeriksa semua email, bukan cuma teratas (#2);
  dialog baca email aman dari crash saat Activity berakhir (#3); angka
  4 digit acak tidak lagi dianggap kode dan tersalin otomatis (#4); kode
  lebih dari 8 digit tidak terpotong (#5); tahun sesudah kata pemicu
  bukan kode (#6).
- Keadaan polling disinkronkan antar-thread + penanda generasi alamat
  (#7); baca email memakai executor sendiri (#8); koneksi API selalu
  dilepas lewat finally (#9); jawaban result=false dilaporkan sebagai
  gagal, bukan "0 email" (#10); jeda polling mundur saat gagal (#11);
  workflow rilis: versi manual dari versionName + tag wajib cocok (#12);
  htmlToText membuang isi script/style + entitas numerik diterjemahkan
  (#13); body respons dibatasi 2 juta karakter (#14).
- Dependensi tak terpakai dibuang (#15); rilis memakai minify + shrink
  (#16); izin ACCESS_NETWORK_STATE dibuang (#17); User-Agent mengikuti
  versi aplikasi (#18); drawable merujuk @color (#19); daftar inbox hanya
  dibangun ulang bila berubah (#20); nama lokal dirapatkan + dibatasi
  64 karakter (#21); asersi tes hampa dibuang (#22); allowBackup dimatikan
  (#23); panggilan executor dilindungi sesudah shutdown (#24).

## [0.2.0] - 2026-11-25

### Added

- Logo aplikasi: ikon adaptif amplop putih di atas gradasi biru
  (layar utama HP + kepala layar di dalam aplikasi).

### Changed

- Tampilan dipoles: latar biru pucat, alamat dan kotak masuk kini di
  dalam kartu putih sudut membulat, tombol biru berteks putih, spanduk
  kode verifikasi jadi blok biru dengan kode putih besar di tengah,
  kepala layar berisi logo + nama + keterangan layanan.

## [0.1.2] - 2026-11-25

### Added

- Kode verifikasi yang BARU tiba langsung tersalin otomatis ke clipboard
  (toast "Kode tiba & tersalin") — tinggal tempel, tanpa ketuk apa pun.
  Kode lama yang baru terbaca saat aplikasi dibuka tidak ikut tersalin.

## [0.1.1] - 2026-11-25

### Changed

- Tombol "Ganti Email" (rotasi) dan "Pakai" kini langsung menyalin alamat
  baru ke clipboard — tidak perlu menekan tombol Salin lagi.

## [0.1.0] - 2026-11-25

### Added

- Rilis pertama Tasirin TempMail: klien Android untuk tempmail.plus.
- Alamat acak + tombol Salin Email dan Ganti Email (rotasi), pilihan
  7 domain resmi tempmail.plus, dan nama lokal ketikan sendiri.
- Kotak masuk otomatis dicek tiap 8 detik selama aplikasi terbuka,
  daftar email, dan layar baca isi email.
- Deteksi kode verifikasi (OTP) otomatis dari judul/isi email dengan
  spanduk kode besar + tombol Salin Kode, termasuk di layar baca.
- Logika murni AddressGenerator dan OtpExtractor dengan unit test JVM.
