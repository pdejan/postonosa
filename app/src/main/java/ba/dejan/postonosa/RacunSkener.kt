package ba.dejan.postonosa

import android.content.SharedPreferences

data class SkeniraniRacun(val usluga: String, val iznos: Double, val pozivNaBroj: String)

object RacunSkener {
    private const val MAKS_IZNOS = 999999.99 // Isto ograničenje kao i kod ručnog unosa
    private val SAMO_CIFRE = Regex("\\d+")
    private val MTEL_SIFRA = Regex("[A-Za-z]*\\d+")
    private val DATUM = Regex("\\d{1,2}\\.\\d{1,2}\\.\\d{4}\\.?")
    private val IZNOS_SA_ZAREZOM = Regex("\\d+(,\\d{1,2})?|\\d{1,3}(\\.\\d{3})+,\\d{2}")
    private val IZNOS_SA_TACKOM = Regex("\\d+(\\.\\d{1,2})?|\\d{1,3}(,\\d{3})+\\.\\d{2}")

    // Vraća null ako kod nije prepoznat ili iznos nije ispravan
    fun procitaj(sadrzaj: String): SkeniraniRacun? {
        val polja = sadrzaj.trim().trimEnd(';').split(";").map { it.trim() }
        if (polja.size < 5) return null
        return procitajMtel(polja) ?: procitajElektro(polja)
    }
    private fun procitajMtel(polja: List<String>): SkeniraniRacun? {
        val (poziv, datum, iznosTekst) = polja.takeLast(3)
        if (!polja.first().matches(MTEL_SIFRA) || !poziv.matches(SAMO_CIFRE) || !datum.matches(DATUM)) return null
        if (!iznosTekst.matches(IZNOS_SA_ZAREZOM)) return null
        return napravi(USLUGA_MTEL, iznosTekst.replace(".", "").replace(',', '.'), poziv)
    }
    private fun procitajElektro(polja: List<String>): SkeniraniRacun? {
        val (iznosTekst, poziv) = polja.takeLast(2)
        if (!polja.first().matches(SAMO_CIFRE) || !poziv.matches(SAMO_CIFRE)) return null
        if (!iznosTekst.matches(IZNOS_SA_TACKOM)) return null
        return napravi(USLUGA_ELEKTRO, iznosTekst.replace(",", ""), poziv)
    }

    private fun napravi(usluga: String, iznosTekst: String, poziv: String): SkeniraniRacun? {
        val iznos = iznosTekst.toDoubleOrNull() ?: return null
        return if (iznos > 0.0 && iznos <= MAKS_IZNOS) SkeniraniRacun(usluga, iznos, poziv) else null
    }
}
object SkeniraniRacuni {
    private const val KLJUC = "skenirani_racuni"

    private fun ucitaj(prefs: SharedPreferences): List<String> =
        prefs.getString(KLJUC, "").orEmpty().split(";").filter { it.isNotEmpty() }

    private fun oznaka(racun: SkeniraniRacun) = "${racun.usluga}:${racun.pozivNaBroj}"

    private fun spasi(prefs: SharedPreferences, zapisi: List<String>) {
        prefs.edit().putString(KLJUC, zapisi.joinToString(";")).apply()
    }

    fun vecSkeniran(prefs: SharedPreferences, racun: SkeniraniRacun): Boolean =
        ucitaj(prefs).any { it.substringAfter(":") == oznaka(racun) }

    fun zapamti(prefs: SharedPreferences, idUplate: Long, racun: SkeniraniRacun) {
        spasi(prefs, ucitaj(prefs) + "$idUplate:${oznaka(racun)}")
    }

    fun zaboravi(prefs: SharedPreferences, idUplate: Long) {
        spasi(prefs, ucitaj(prefs).filter { it.substringBefore(":") != idUplate.toString() })
    }

    fun obrisi(prefs: SharedPreferences) {
        prefs.edit().remove(KLJUC).apply()
    }
}
