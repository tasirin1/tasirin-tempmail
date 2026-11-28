package id.tasirin.tempmail

// Kelas dasar tes yang perlu zona waktu terpatok (issue #218):
// waktuLokal memformat ke zona perangkat, sedangkan nilai yang
// ditegaskan tes dihitung dalam UTC — tanpa patok ini tes gagal
// di mesin WIB (issue #166). Blok patok ini sebelumnya disalin
// ke 9 berkas tes; kini satu di sini, berkas tes cukup mewarisi.
abstract class TesZonaUtc {

    private var zonaAsal: java.util.TimeZone? = null

    @org.junit.Before
    fun patokZonaUtc() {
        zonaAsal = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
    }

    @org.junit.After
    fun kembalikanZona() {
        zonaAsal?.let { java.util.TimeZone.setDefault(it) }
    }
}
