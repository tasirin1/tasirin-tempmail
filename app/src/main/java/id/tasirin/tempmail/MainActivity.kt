package id.tasirin.tempmail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SimpleAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

// Layar utama: alamat email sekali pakai (bisa pilih layanan) + kotak
// masuk yang dicek otomatis + deteksi kode verifikasi siap salin.
class MainActivity : AppCompatActivity() {

    private lateinit var tvEmail: TextView
    private lateinit var tvSubjudul: TextView
    private lateinit var llNamaSendiri: LinearLayout
    private lateinit var spinnerDomain: Spinner
    private lateinit var etNama: EditText
    private lateinit var llKode: LinearLayout
    private lateinit var tvKode: TextView
    private lateinit var tvStatus: TextView
    private lateinit var lvInbox: ListView
    private lateinit var tvKosong: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    // Executor khusus baca email: ketukan pengguna tidak mengantre di
    // belakang polling yang bisa makan 2x timeout (issue #8).
    private val executorDetail = Executors.newSingleThreadExecutor()

    // Executor khusus aksi pengguna (buat alamat + muat domain): tidak
    // boleh mengantre di belakang polling yang fase-2-nya bisa lama
    // (issue #48). Polling tetap di executor sendiri.
    private val executorAksi = Executors.newSingleThreadExecutor()
    private val sedangCek = AtomicBoolean(false)
    private val sedangBuka = AtomicBoolean(false)
    // Permintaan refresh yang tiba saat refresh lain sedang terbang
    // diingat di sini, bukan ditelan CAS sedangCek (issue #94).
    private val mintaRefreshLagi = AtomicBoolean(false)
    // Refresh tertunda terjadwal (sesudah gagal, #113) sebagai Runnable
    // bernama + bendera: bisa dibatalkan di onPause/onDestroy dan
    // tidak bertumpuk — lambda anonim kemarin bertahan melewati jeda
    // layar dan menyala di latar (issue #121).
    private var refreshTertundaTerjadwal = false
    private val refreshTertundaRunnable = Runnable {
        refreshTertundaTerjadwal = false
        // Penjaga lifecycle di titik nyala (issue #126): jadwal yang
        // lahir dari penyelesaian refresh yang terlambat — sesudah
        // onPause membatalkan jadwal lama — tidak boleh mengambil
        // jaringan di latar.
        if (polling && !isFinishing && !isDestroyed) refreshInbox()
    }

    private fun batalkanRefreshTertunda() {
        handler.removeCallbacks(refreshTertundaRunnable)
        refreshTertundaTerjadwal = false
    }

    // Dialog isi email yang sedang tampil (ditutup di onDestroy).
    private var dialogDetail: AlertDialog? = null

    // Pemformat jam status — dipakai hanya di thread UI, dibuat sekali
    // (dulu dialokasi ulang tiap putaran polling, issue #69).
    private val formatJam = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var alamatSekarang: String = ""
    private var spinnerSiap = false
    private var polling = false

    // Layanan aktif + daftar domainnya (untuk pemilih domain).
    private var providerAktif: MailProvider = Layanan.semua[0]
    private var domainDaftar: List<String> = emptyList()
    private var layananSiap = false

    // Penanda generasi pembuatan alamat: hasil latar yang basi (layanan
    // atau permintaan sudah berganti) tidak boleh menimpa yang baru.
    @Volatile
    private var generasiBuat = 0

    // Id semua email yang isinya sudah tuntas diperiksa untuk kode
    // verifikasi. Semua email diperiksa, bukan cuma yang teratas (issue #2).
    // Himpunan ini disentuh thread UI dan thread latar — wajib sinkron,
    // dan penanda generasi memastikan hasil pengambilan untuk alamat lama
    // tidak mencemari keadaan alamat baru (issue #7).
    private val idSudahDicek = Collections.synchronizedSet(LinkedHashSet<String>())

    // Hitungan gagal ambil isi per email: sesudah 3x gagal, email dianggap
    // tuntas (menyerah) supaya tidak dicoba ulang selamanya (issue #26).
    private val gagalAmbilIsi = Collections.synchronizedMap(HashMap<String, Int>())

    @Volatile
    private var generasiAlamat = 0

    // Salin otomatis hanya boleh untuk kode yang tiba SESUDAH sapuan awal
    // inbox lama tuntas seluruhnya — bukan sekadar daftar pernah dimuat,
    // karena sapuan awal bisa menyebar ke beberapa putaran (issue #33).
    @Volatile
    private var sapuAwalSelesai = false

    private val dataInbox = ArrayList<HashMap<String, String>>()
    private var itemInbox: List<MailItem> = emptyList()
    private lateinit var adapterInbox: SimpleAdapter

    // Jeda polling berjalan: 8 detik saat sehat, mundur berlipat sampai
    // 60 detik saat gagal supaya tidak memukul server terus (issue #11).
    @Volatile
    private var jedaPollingMs = 8000L

    private val pollRunnable = object : Runnable {
        override fun run() {
            refreshInbox()
            if (polling) handler.postDelayed(this, jedaPollingMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvEmail = findViewById(R.id.tvEmail)
        tvSubjudul = findViewById(R.id.tvSubjudul)
        val spinnerLayanan = findViewById<Spinner>(R.id.spinnerLayanan)
        llNamaSendiri = findViewById(R.id.llNamaSendiri)
        spinnerDomain = findViewById(R.id.spinnerDomain)
        etNama = findViewById(R.id.etNama)
        llKode = findViewById(R.id.llKode)
        tvKode = findViewById(R.id.tvKode)
        tvStatus = findViewById(R.id.tvStatus)
        lvInbox = findViewById(R.id.lvInbox)
        tvKosong = findViewById(R.id.tvKosong)

        adapterInbox = SimpleAdapter(
            this,
            dataInbox,
            android.R.layout.simple_list_item_2,
            arrayOf("judul", "dari"),
            intArrayOf(android.R.id.text1, android.R.id.text2)
        )
        lvInbox.adapter = adapterInbox
        lvInbox.setOnItemClickListener { _, _, posisi, _ ->
            val item = itemInbox.getOrNull(posisi) ?: return@setOnItemClickListener
            bukaDetail(item)
        }

        spinnerDomain.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, posisi: Int, id: Long) {
                if (!spinnerSiap || alamatSekarang.isBlank()) return
                // Tukar domain di tempat hanya masuk akal untuk layanan
                // tanpa sesi (alamat bebas disusun ulang). Di layanan
                // berbasis sesi, domain hanya berlaku saat membuat
                // alamat baru.
                if (!providerAktif.tanpaSesi) return
                val domain = domainDaftar.getOrNull(posisi) ?: return
                if (alamatSekarang.substringAfter("@", "") != domain) {
                    setEmail(alamatSekarang.substringBefore("@") + "@" + domain)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Pemilih layanan: ganti provider = ganti alamat + muat ulang.
        val prefsAwal = getSharedPreferences("tempmail", Context.MODE_PRIVATE)
        providerAktif = Layanan.cari(prefsAwal.getString("layanan", "plus") ?: "plus")
        val adapterLayanan = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            Layanan.semua.map { it.nama }
        )
        adapterLayanan.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerLayanan.adapter = adapterLayanan
        spinnerLayanan.setSelection(Layanan.semua.indexOf(providerAktif))
        spinnerLayanan.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, posisi: Int, id: Long) {
                if (!layananSiap) return
                val dipilih = Layanan.semua[posisi]
                if (dipilih !== providerAktif) gantiLayanan(dipilih)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        layananSiap = true

        findViewById<Button>(R.id.btnSalin).setOnClickListener {
            // Alamat kosong (pembuatan awal gagal) tidak boleh disalin
            // dengan toast sukses (issue #49).
            if (alamatSekarang.isBlank()) {
                toast("Alamat belum siap")
            } else {
                salin(alamatSekarang, "Email tersalin")
            }
        }
        findViewById<Button>(R.id.btnGanti).setOnClickListener {
            // Pembuatan alamat bisa lewat jaringan (layanan berbasis
            // sesi) — selalu lewat thread latar.
            if (!buatAlamatBaru(acak = true, pesanSalin = "Email baru tersalin")) {
                toast("Sedang membuat alamat…")
            }
        }
        findViewById<Button>(R.id.btnPakai).setOnClickListener {
            val bersih = AddressGenerator.sanitizeLocalPart(etNama.text.toString())
            if (bersih.isEmpty()) {
                toast("Nama tidak sah")
            } else if (buatAlamatBaru(acak = false, namaBersih = bersih, pesanSalin = "Email tersalin")) {
                // Nama hanya dibersihkan bila permintaan benar-benar
                // jalan — ditelan penjaga = nama tetap utuh (issue #84).
                etNama.text.clear()
            } else {
                toast("Sedang membuat alamat…")
            }
        }
        findViewById<Button>(R.id.btnSalinKode).setOnClickListener {
            salin(tvKode.text.toString(), "Kode tersalin")
        }
        findViewById<Button>(R.id.btnSegarkan).setOnClickListener {
            // Alamat belum ada (pembuatan awal gagal): Segarkan berarti
            // coba buat alamat lagi — refreshInbox tanpa alamat hanya
            // no-op diam-diam (issue #98).
            if (alamatSekarang.isBlank()) {
                if (!buatAlamatBaru(acak = true, pesanSalin = null)) {
                    toast("Sedang membuat alamat…")
                }
            } else {
                refreshInbox()
            }
        }

        // Siapkan tampilan sesuai layanan aktif, lalu alamat awal:
        // sesi yang masih hidup dipakai lagi; alamat tersimpan hanya
        // untuk layanan tanpa sesi; selain itu buat alamat baru.
        terapkanLayananKeTampilan()
        val p = providerAktif
        val dariSesi = p.alamatAktif()
        val tersimpan = if (p.tanpaSesi) {
            val prefs = getSharedPreferences("tempmail", Context.MODE_PRIVATE)
            prefs.getString("email_" + p.id, null)
                ?: warisanSesuaiDomain(prefs.getString("email", null), p)
        } else null
        when {
            dariSesi != null -> {
                sesuaikanPilihanDomain(dariSesi)
                spinnerSiap = true
                setEmail(dariSesi)
            }
            !tersimpan.isNullOrBlank() -> {
                sesuaikanPilihanDomain(tersimpan)
                spinnerSiap = true
                setEmail(tersimpan)
            }
            else -> {
                // Pembuatan alamat selalu di thread latar (issue #65):
                // kontrak provider tidak menjamin alamatAcak bebas
                // jaringan, jadi jangan panggil dari thread UI.
                // Cabang tanpaSesi dan sesi isinya sama — dulu
                // terduplikasi dua kali (issue #184).
                spinnerSiap = true
                tvEmail.text = "Menyiapkan alamat…"
                buatAlamatBaru(acak = true, pesanSalin = null)
            }
        }
    }

    // Samakan subjudul + visibilitas blok nama sendiri dengan layanan
    // aktif, dan muat daftar domainnya (jaringan bila dinamis).
    private fun terapkanLayananKeTampilan() {
        val p = providerAktif
        tvSubjudul.text = "Email sekali pakai • ${p.nama}"
        llNamaSendiri.visibility = if (p.bisaCustom) View.VISIBLE else View.GONE
        if (!p.bisaCustom) return
        if (p.tanpaSesi) {
            muatDomain(p.domains())
        } else {
            // Domain dinamis (tempmail.is): ambil dari server di latar.
            try {
                executorAksi.execute {
                    try {
                        val d = p.domains()
                        runOnUiThread {
                            // Activity lama (sesudah rotasi) tidak
                            // disentuh lagi (issue #67).
                            if (!isFinishing && !isDestroyed && p === providerAktif) muatDomain(d)
                        }
                    } catch (e: Exception) {
                        // Domain gagal dimuat bukan keadaan fatal: tombol
                        // Pakai akan memuatnya lagi saat dipakai.
                    }
                }
            } catch (e: RejectedExecutionException) {
            }
        }
    }

    private fun muatDomain(daftar: List<String>) {
        domainDaftar = daftar
        val adapterDomain = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            daftar
        )
        adapterDomain.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        val siapSebelum = spinnerSiap
        spinnerSiap = false
        spinnerDomain.adapter = adapterDomain
        if (alamatSekarang.isNotBlank()) sesuaikanPilihanDomain(alamatSekarang)
        spinnerSiap = siapSebelum
    }

    private fun sesuaikanPilihanDomain(alamat: String) {
        val idx = domainDaftar.indexOf(alamat.substringAfter("@", ""))
        if (idx >= 0 && idx != spinnerDomain.selectedItemPosition) {
            spinnerDomain.setSelection(idx)
        }
    }

    // Ganti layanan aktif: simpan pilihan, sesuaikan tampilan, lalu
    // pakai alamat sesi yang masih hidup atau buat alamat baru.
    private fun gantiLayanan(p: MailProvider) {
        // Putuskan pasangan provider+alamat LAMA lebih dulu (issue #46):
        // naikkan generasi alamat (hasil refresh yang sedang terbang
        // gugur) dan kosongkan alamat aktif, supaya tidak ada polling
        // yang memasangkan provider baru dengan alamat lama — inbox dan
        // OTP layanan baru tidak boleh tampil/ tersalin di bawah alamat
        // lama.
        generasiAlamat++
        alamatSekarang = ""
        // Pembuatan alamat layanan lama yang masih terbang ditinggalkan:
        // penanda dilepas dan tokennya digugurkan (issue #64).
        tokenBuat++
        sedangBuat = false
        cobaBuatLagi = 0
        // Retry pembuatan milik layanan lama dibatalkan (issue #114).
        batalkanRetryBuat()
        synchronized(idSudahDicek) { idSudahDicek.clear() }
        synchronized(gagalAmbilIsi) { gagalAmbilIsi.clear() }
        sapuAwalSelesai = false
        // Domain layanan lama juga diputus: spinner dan domainDaftar
        // dikosongkan sekarang, bukan menunggu muatan domain layanan
        // baru — selama jendela muat (atau selamanya bila muat gagal),
        // domain lama bisa terpakai untuk alamat layanan baru
        // (issue #95).
        domainDaftar = emptyList()
        spinnerDomain.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            emptyList<String>()
        )
        itemInbox = emptyList()
        dataInbox.clear()
        adapterInbox.notifyDataSetChanged()
        tvKosong.visibility = View.VISIBLE
        sembunyikanKode()
        tvStatus.text = ""
        providerAktif = p
        generasiBuat++
        getSharedPreferences("tempmail", Context.MODE_PRIVATE)
            .edit().putString("layanan", p.id).apply()
        terapkanLayananKeTampilan()
        val dariSesi = p.alamatAktif()
        val tersimpan = if (p.tanpaSesi) {
            getSharedPreferences("tempmail", Context.MODE_PRIVATE).getString("email_" + p.id, null)
        } else null
        when {
            dariSesi != null -> setEmail(dariSesi)
            !tersimpan.isNullOrBlank() -> setEmail(tersimpan)
            else -> {
                tvEmail.text = "Menyiapkan alamat…"
                buatAlamatBaru(acak = true, pesanSalin = null)
            }
        }
    }

    // Penjaga pembuatan alamat yang sedang berjalan (issue #64):
    // ketukan beruntun tidak menumpuk panggilan jaringan; token
    // memastikan callback lama tidak melepaskan penanda milik
    // permintaan yang lebih baru.
    private var sedangBuat = false
    private var tokenBuat = 0
    // Jumlah percobaan ulang otomatis pembuatan alamat awal (issue #98).
    private var cobaBuatLagi = 0
    // Percobaan ulang sebagai Runnable bernama (bukan lambda anonim)
    // supaya bisa DIBATALKAN saat layanan berganti / Activity hancur —
    // lambda anonim kemarin bisa menyala untuk layanan yang salah
    // (issue #114). Bendera terjadwal mencegah antrean ganda.
    private var retryBuatTerjadwal = false
    private val retryBuatRunnable = Runnable {
        retryBuatTerjadwal = false
        if (alamatSekarang.isBlank() && !isFinishing && !isDestroyed) {
            buatAlamatBaru(acak = true, pesanSalin = null, otomatis = true)
        }
    }

    private fun jadwalkanRetryBuat() {
        if (cobaBuatLagi >= 3 || retryBuatTerjadwal) return
        cobaBuatLagi++
        retryBuatTerjadwal = true
        handler.postDelayed(retryBuatRunnable, 5000L)
    }

    private fun batalkanRetryBuat() {
        handler.removeCallbacks(retryBuatRunnable)
        retryBuatTerjadwal = false
    }

    // Buat alamat (acak/custom) di thread latar — layanan berbasis sesi
    // butuh jaringan. Hasil basi (sudah ada permintaan lebih baru atau
    // layanan berganti) dibuang. Mengembalikan false bila permintaan
    // ditolak penjaga (pembuatan lain sedang berjalan) supaya pemanggil
    // bisa memberi umpan balik — penolakan diam-diam membuat ketukan
    // Pakai menelan nama yang diketik pengguna (issue #84).
    private fun buatAlamatBaru(
        acak: Boolean,
        namaBersih: String? = null,
        pesanSalin: String?,
        otomatis: Boolean = false
    ): Boolean {
        if (sedangBuat) return false
        sedangBuat = true
        val token = ++tokenBuat
        val p = providerAktif
        val gen = ++generasiBuat
        val domain = domainDaftar.getOrNull(spinnerDomain.selectedItemPosition)
        try {
            executorAksi.execute {
                try {
                    val baru = if (acak) {
                        p.alamatAcak(domain)
                    } else {
                        val d = domain ?: p.domains().firstOrNull()
                        ?: throw IllegalStateException("Daftar domain kosong")
                        p.alamatCustom(namaBersih ?: "", d)
                    }
                    runOnUiThread {
                        if (token == tokenBuat) sedangBuat = false
                        if (gen != generasiBuat || p !== providerAktif) return@runOnUiThread
                        // Activity yang sudah mati (rotasi) tidak
                        // menulis prefs/clipboard lagi (issue #168) —
                        // penjaga yang sama seperti callback domain
                        // (issue #67) dan callback detail (issue #3).
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        cobaBuatLagi = 0
                        setEmail(baru)
                        // Rotasi langsung menyalin alamat baru — tidak
                        // perlu tombol Salin lagi.
                        if (pesanSalin != null) salin(baru, pesanSalin)
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        if (token == tokenBuat) sedangBuat = false
                        if (gen != generasiBuat || p !== providerAktif) return@runOnUiThread
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (alamatSekarang.isBlank()) {
                            tvEmail.text = "(gagal menyiapkan alamat)"
                            // Pemulihan otomatis terbatas (issue #98):
                            // tanpa ini, satu kegagalan jaringan sesaat
                            // saat aplikasi dibuka mematikan polling
                            // selamanya sampai pengguna bertindak —
                            // penjaga alamat kosong membuat pollRunnable
                            // tidak melakukan apa pun.
                            jadwalkanRetryBuat()
                        }
                        // Toast hanya untuk percobaan yang diminta
                        // pengguna — retry otomatis berjalan diam-diam,
                        // bukan toast yang sama sampai 4 kali (issue
                        // #115). Status kegagalan tetap terlihat di
                        // label alamat "(gagal menyiapkan alamat)".
                        if (!otomatis) {
                            toast("Gagal membuat alamat: ${e.message ?: "jaringan bermasalah"}")
                        }
                    }
                }
            }
        } catch (e: RejectedExecutionException) {
            // Activity sedang dihancurkan — abaikan dengan aman.
            if (token == tokenBuat) sedangBuat = false
        }
        return true
    }

    override fun onResume() {
        super.onResume()
        polling = true
        // Cabut dulu supaya tidak pernah ada dua rantai polling (issue #31).
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
    }

    override fun onPause() {
        polling = false
        handler.removeCallbacks(pollRunnable)
        // Refresh tertunda terjadwal ikut berhenti di latar (issue
        // #121) — onResume memulai rantai polling dari awal, jadi
        // tidak ada penyegaran yang hilang.
        batalkanRefreshTertunda()
        super.onPause()
    }

    override fun onDestroy() {
        batalkanRetryBuat()
        batalkanRefreshTertunda()
        dialogDetail?.dismiss()
        dialogDetail = null
        executor.shutdownNow()
        executorDetail.shutdownNow()
        executorAksi.shutdownNow()
        super.onDestroy()
    }

    // Alamat warisan dari kunci bersama lama "email" (issue #157):
    // hanya diterima bila domainnya memang milik layanan ini —
    // tanpa cek ini alamat layanan A terpasang sebagai alamat
    // layanan B, dan inbox yang dicek tidak akan pernah berisi.
    // domains() provider tanpa sesi adalah daftar lokal konstan
    // (kontrak MailProvider), aman dipanggil dari thread UI.
    private fun warisanSesuaiDomain(alamat: String?, p: MailProvider): String? {
        if (alamat.isNullOrBlank()) return null
        val domain = alamat.substringAfter("@", "")
        if (domain.isBlank()) return null
        val daftar = p.domains()
        // Daftar kosong = kepemilikan tidak bisa diverifikasi
        // (issue #217): alamat JANGAN dibuang diam-diam — kontrak
        // provider tanpa sesi (domains() konstan tak-kosong)
        // dikunci MailProviderKontrakTest supaya pelanggaran
        // gagal di CI, bukan memakan alamat pengguna.
        if (daftar.isEmpty()) return alamat
        return alamat.takeIf {
            daftar.any { d -> d.equals(domain, ignoreCase = true) }
        }
    }

    // Ganti alamat aktif: simpan, kosongkan tampilan, langsung cek inbox.
    private fun setEmail(alamat: String) {
        generasiAlamat++
        alamatSekarang = alamat
        tvEmail.text = alamat
        // Simpanan per layanan saja (issue #157): kunci bersama
        // "email" tidak ditulis lagi — alamat dari kunci itu pernah
        // terpasang ke layanan yang salah karena dibaca tanpa cek
        // domain (lihat warisanSesuaiDomain).
        val editor = getSharedPreferences("tempmail", Context.MODE_PRIVATE).edit()
            .putString("email_" + providerAktif.id, alamat)
        editor.apply()
        synchronized(idSudahDicek) { idSudahDicek.clear() }
        synchronized(gagalAmbilIsi) { gagalAmbilIsi.clear() }
        sapuAwalSelesai = false
        itemInbox = emptyList()
        dataInbox.clear()
        adapterInbox.notifyDataSetChanged()
        tvKosong.visibility = View.VISIBLE
        sembunyikanKode()
        // Baris status milik alamat lama tidak boleh bertahan di atas
        // daftar kosong alamat baru (issue #96).
        tvStatus.text = ""
        // Selaraskan spinner domain dengan alamat yang baru dipasang,
        // dengan penjaga yang sama seperti muatDomain — alur ganti
        // layanan dulu melewatkan ini (issue #63).
        val siapSebelum = spinnerSiap
        spinnerSiap = false
        sesuaikanPilihanDomain(alamat)
        spinnerSiap = siapSebelum
        // Refresh langsung hanya saat layar aktif (issue #136):
        // setEmail juga dipanggil penyelesaian latar (pembuatan
        // alamat, rotasi alamat server) yang bisa mendarat saat
        // layar terjeda — di sana pengambilan ditunda ke rantai
        // poll onResume, selaras gerbang #126/#130. Panggilan dari
        // onCreate (polling belum menyala) tertutup oleh onResume
        // yang selalu menyusul dan langsung menyegarkan.
        if (polling) refreshInbox()
    }

    // Ambil daftar inbox dari API di thread latar, lalu perbarui tampilan.
    private fun refreshInbox() {
        // Tanpa alamat aktif tidak ada yang dicek — memanggil provider
        // dengan alamat kosong hanya membuat sesi yatim di sisi
        // provider yang tidak pernah ditampilkan (issue #49).
        if (alamatSekarang.isBlank()) return
        if (!sedangCek.compareAndSet(false, true)) {
            // Sedang ada refresh terbang (kemungkinan untuk alamat
            // lama): ingat permintaan ini supaya refresh alamat
            // sekarang jalan begitu yang terbang selesai (issue #94).
            mintaRefreshLagi.set(true)
            return
        }
        val email = alamatSekarang
        val gen = generasiAlamat
        val p = providerAktif
        try {
            executor.execute { jalankanRefresh(email, gen, p) }
        } catch (e: RejectedExecutionException) {
            // Activity sedang dihancurkan — jangan crash, bebaskan penanda.
            sedangCek.set(false)
        }
    }

    // Jalankan refresh yang tertunda selama refresh sebelumnya terbang
    // (issue #94). Dipanggil sesudah sedangCek dibebaskan. Sesudah
    // KEGAGALAN, pemanggil memberi jedaMs = jeda polling yang berlaku:
    // rantai tertunda tidak boleh menembus backoff — dulu refresh gagal
    // (±15 detik timeout) langsung disambung refresh berikutnya tanpa
    // jeda, jadi polling tidak pernah melambat saat jaringan mati
    // (issue #113).
    private fun teruskanRefreshTertunda(jedaMs: Long = 0L) {
        if (!mintaRefreshLagi.getAndSet(false)) return
        if (jedaMs <= 0L) {
            // Cabang segera ikut digerbang polling (issue #130):
            // penyelesaian sukses/Throwable yang tiba sesudah onPause
            // tidak boleh melahirkan refresh di latar — flag yang
            // terkonsumsi di sini terserap rantai poll onResume.
            if (polling) refreshInbox()
        } else if (!refreshTertundaTerjadwal && polling) {
            // Satu jadwal saja: permintaan tertunda berikutnya selama
            // jadwal ini menunggu terserap oleh penyegaran yang sama.
            // Gerbang polling: penyelesaian refresh yang terlambat
            // (sesudah onPause) tidak boleh melahirkan jadwal baru
            // (issue #126) — onResume memulai rantai dari awal.
            refreshTertundaTerjadwal = true
            handler.postDelayed(refreshTertundaRunnable, jedaMs)
        }
    }

    private fun jalankanRefresh(email: String, gen: Int, p: MailProvider) {
            try {
                val items = p.fetchInbox(email)
                val bolehSalin = sapuAwalSelesai
                // Fase 1: tampilkan daftar SEGERA — jangan menunggu pemindaian
                // isi email yang bisa lama (issue #25).
                runOnUiThread {
                    if (email != alamatSekarang || p !== providerAktif) return@runOnUiThread
                    jedaPollingMs = 8000L
                    // Daftar hanya dibangun ulang bila isinya benar-benar
                    // berubah — mayoritas polling isinya sama (issue #20).
                    if (items != itemInbox) {
                        itemInbox = items
                        dataInbox.clear()
                        for (m in items) {
                            val baris = HashMap<String, String>()
                            baris["judul"] = m.subject.ifBlank { "(tanpa judul)" }
                            baris["dari"] = listOf(m.from, m.time).filter { it.isNotBlank() }.joinToString(" · ")
                            dataInbox.add(baris)
                        }
                        adapterInbox.notifyDataSetChanged()
                        tvKosong.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    }
                    val jam = formatJam.format(Date())
                    tvStatus.text = "Dicek terakhir $jam — ${items.size} email"
                }
                // Fase 2: pindai kode dari email yang belum tuntas dicek
                // (issue #2), paling banyak 5 pengambilan isi per putaran —
                // sisanya putaran berikutnya (issue #25).
                var kodeBaru: String? = null
                var ambilIsi = 0
                var sisaBelum = false
                // Kunci email tanpa id (gabungan isi, issue #30/#34) diberi
                // nomor urut yang dihitung dari EKOR daftar: email baru
                // menumpuk di kepala, jadi kunci email lama tidak bergeser
                // dan tidak diperiksa ulang (issue #35).
                val kunciPerIndeks = HashMap<Int, String>()
                // Peta hanya dibangun bila memang ada email tanpa id —
                // kasus umum (semua ber-id) melewatinya (issue #69).
                if (items.any { it.id.isBlank() }) {
                val hitungEkor = HashMap<String, Int>()
                for (i in items.indices.reversed()) {
                    val m = items[i]
                    if (m.id.isBlank()) {
                        val dasar = "tanpa-id:" + m.subject + "|" + m.from + "|" + m.time
                        val urut = hitungEkor[dasar] ?: 0
                        hitungEkor[dasar] = urut + 1
                        kunciPerIndeks[i] = "$dasar#$urut"
                    }
                }
                }
                for ((indeks, m) in items.withIndex()) {
                    if (gen != generasiAlamat) break
                    val kunci = if (m.id.isNotBlank()) m.id else kunciPerIndeks[indeks]!!
                    if (kunci in idSudahDicek) continue
                    var kode = OtpExtractor.extract(m.subject)
                    var tuntas = kode != null
                    if (kode == null) {
                        if (ambilIsi >= 5) {
                            sisaBelum = true
                            continue
                        }
                        ambilIsi++
                        // Gagal ambil isi email tidak boleh menggagalkan daftar inbox,
                        // tapi emailnya juga BELUM tuntas dicek: jangan ditandai,
                        // supaya dicoba lagi pada polling berikutnya (issue #1).
                        try {
                            val detail = p.fetchDetail(email, m)
                            kode = OtpExtractor.extract(m.subject + "\n" + detail.text)
                            tuntas = true
                            synchronized(gagalAmbilIsi) { gagalAmbilIsi.remove(kunci) }
                        } catch (e: Exception) {
                            kode = null
                            // Gagal sesaat dicoba lagi (issue #1), tapi dibatasi:
                            // 3x gagal berturut = menyerah, tandai tuntas (issue #26).
                            val kali = synchronized(gagalAmbilIsi) {
                                val n = (gagalAmbilIsi[kunci] ?: 0) + 1
                                gagalAmbilIsi[kunci] = n
                                n
                            }
                            if (kali >= 3) tuntas = true
                        }
                    }
                    // Alamat berganti di tengah pengambilan: hasil ini basi,
                    // jangan tandai apa pun untuk alamat baru (issue #7).
                    if (tuntas && gen == generasiAlamat) {
                        synchronized(idSudahDicek) {
                            idSudahDicek.add(kunci)
                            // Jaga ukuran penanda (issue #66): batas 50
                            // terlalu kecil untuk inbox ramai — id lama
                            // yang masih tampil terlempar lalu diperiksa
                            // ulang dan menghabiskan kuota ambil isi.
                            // Kini batas 200, dan yang dibuang lebih dulu
                            // adalah id yang sudah tidak ada di daftar.
                            if (idSudahDicek.size > 200) {
                                // Himpunan hidup memakai KUNCI YANG SAMA
                                // dengan penandaan: pola lama memakai id
                                // mentah, jadi kunci gabungan email
                                // tanpa-id tidak pernah cocok dan selalu
                                // terbuang lebih dulu — termasuk yang
                                // masih tampil (issue #93).
                                val hidup = items.withIndex().map { (i, m) ->
                                    if (m.id.isNotBlank()) m.id else kunciPerIndeks[i]!!
                                }.toSet()
                                idSudahDicek.removeAll { it !in hidup }
                                while (idSudahDicek.size > 200) {
                                    idSudahDicek.remove(idSudahDicek.first())
                                }
                            }
                        }
                        if (kode != null && kodeBaru == null) kodeBaru = kode
                    }
                    if (!tuntas) sisaBelum = true
                }
                // Sapuan awal dinyatakan selesai hanya bila tak ada sisa.
                if (!sisaBelum && gen == generasiAlamat) sapuAwalSelesai = true
                val kodeFinal = kodeBaru
                runOnUiThread {
                    sedangCek.set(false)
                    teruskanRefreshTertunda()
                    if (email != alamatSekarang || p !== providerAktif) return@runOnUiThread
                    // Server melaporkan alamat lain (mis. alamat lama
                    // kedaluwarsa dan diputar server): ikuti server.
                    val alamatServer = p.alamatServer()
                    if (alamatServer != null && alamatServer != alamatSekarang) {
                        setEmail(alamatServer)
                        return@runOnUiThread
                    }
                    if (kodeFinal != null) {
                        tampilkanKode(kodeFinal)
                        if (bolehSalin) {
                            // Kode BARU tiba: langsung salin supaya tinggal tempel.
                            // (Hanya saat aplikasi terbuka — Android memblokir
                            // tulisan clipboard dari aplikasi latar.)
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("kode verifikasi", kodeFinal))
                            toast("Kode tiba & tersalin: $kodeFinal")
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    sedangCek.set(false)
                    // Pemeriksaan provider disamakan dengan callback
                    // sukses/detail: kegagalan layanan lama (alamatnya
                    // kebetulan sama) tidak boleh menimpa status dan
                    // jeda polling layanan baru (issue #97). Refresh
                    // tertunda diteruskan DENGAN jeda backoff (issue
                    // #113): yang basi memakai jeda yang berlaku, yang
                    // segar memakai jeda sesudah digandakan.
                    if (email != alamatSekarang || p !== providerAktif) {
                        teruskanRefreshTertunda(jedaPollingMs)
                        return@runOnUiThread
                    }
                    jedaPollingMs = (jedaPollingMs * 2).coerceAtMost(60000L)
                    teruskanRefreshTertunda(jedaPollingMs)
                    tvStatus.text = "Gagal cek inbox: ${e.message ?: "jaringan bermasalah"}"
                }
            } catch (e: Throwable) {
                // Error (bukan Exception — mis. kehabisan memori saat
                // membaca respons raksasa) tidak boleh membuat penanda
                // macet true dan polling mati diam-diam (issue #68).
                runOnUiThread {
                    sedangCek.set(false)
                    teruskanRefreshTertunda()
                }
            }
    }

    // Ambil isi lengkap satu email lalu tampilkan sebagai dialog.
    private fun bukaDetail(item: MailItem) {
        // Satu bacaan pada satu waktu — ketukan beruntun tidak menumpuk
        // dialog (issue #28).
        if (!sedangBuka.compareAndSet(false, true)) return
        val email = alamatSekarang
        val p = providerAktif
        toast("Membuka email…")
        try {
            executorDetail.execute { jalankanBukaDetail(email, item, p) }
        } catch (e: RejectedExecutionException) {
            // Activity sedang dihancurkan — abaikan dengan aman (issue #24).
            sedangBuka.set(false)
        }
    }

    private fun jalankanBukaDetail(email: String, item: MailItem, p: MailProvider) {
            try {
                val detail = p.fetchDetail(email, item)
                val kode = OtpExtractor.extract(detail.subject + "\n" + detail.text)
                runOnUiThread {
                    sedangBuka.set(false)
                    // Activity bisa sudah berakhir/berputar selama isi email
                    // diambil — dialog pada Activity mati = crash (issue #3).
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    // Alamat/layanan sudah berganti selama pengambilan:
                    // dialog email lama tidak boleh muncul di atas alamat
                    // baru (issue #47).
                    if (email != alamatSekarang || p !== providerAktif) return@runOnUiThread
                    val isi = StringBuilder()
                    isi.append("Dari: ").append(detail.from.ifBlank { item.from }).append("\n")
                    isi.append("Waktu: ").append(detail.date.ifBlank { item.time }).append("\n\n")
                    isi.append(detail.text.ifBlank { "(isi kosong)" })
                    val teks = if (isi.length > 6000) isi.substring(0, 6000) + "\n…(dipotong)" else isi.toString()
                    val builder = AlertDialog.Builder(this)
                        .setTitle(detail.subject.ifBlank { item.subject.ifBlank { "(tanpa judul)" } })
                        .setMessage(teks)
                        .setNegativeButton("Tutup", null)
                    if (kode != null) {
                        builder.setPositiveButton("Salin Kode $kode") { _, _ ->
                            salin(kode, "Kode tersalin")
                            tampilkanKode(kode)
                        }
                    }
                    // Simpan rujukan dialog supaya bisa ditutup bersih
                    // saat Activity dihancurkan (issue #67).
                    dialogDetail = builder.show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    sedangBuka.set(false)
                    if (email == alamatSekarang && p === providerAktif) {
                        toast("Gagal membuka: ${e.message ?: "jaringan bermasalah"}")
                    }
                }
            } catch (e: Throwable) {
                // Sama seperti polling: penanda tidak boleh macet true
                // oleh Error (issue #68).
                runOnUiThread { sedangBuka.set(false) }
            }
    }

    private fun tampilkanKode(kode: String) {
        tvKode.text = kode
        llKode.visibility = View.VISIBLE
    }

    private fun sembunyikanKode() {
        llKode.visibility = View.GONE
        tvKode.text = ""
    }

    private fun salin(teks: String, pesan: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("tempmail", teks))
        toast(pesan)
    }

    private fun toast(pesan: String) {
        Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()
    }
}
