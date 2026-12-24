package ba.dejan.postonosa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Podaci o kupcima su izmišljeni, format je sa stvarnih računa
class RacunSkenerTest {
    private val mtel = "M1234567;MARKO MARKOVIC;0123456789;30.11.2026.;77,08"
    private val elektro = "1234567;МАРКОВИЋ МАРКО (ПЕТАР);УЛИЦА 1, 74000 Добој;90.47;1234567116;"

    @Test
    fun mtelRacun() {
        assertEquals(SkeniraniRacun("Mtel", 77.08, "0123456789"), RacunSkener.procitaj(mtel))
    }

    @Test
    fun elektroRacun() {
        assertEquals(SkeniraniRacun("Elektroprivreda", 90.47, "1234567116"), RacunSkener.procitaj(elektro))
    }

    @Test
    fun razmaciINoviRedNaKrajuNeSmetaju() {
        assertEquals(77.08, RacunSkener.procitaj(" $mtel;\r\n")!!.iznos, 0.0)
        assertEquals(90.47, RacunSkener.procitaj("$elektro\n")!!.iznos, 0.0)
    }

    @Test
    fun iznosiPrekoHiljaduIBezDecimala() {
        assertEquals(1234.56, RacunSkener.procitaj(mtel.replace("77,08", "1234,56"))!!.iznos, 0.0)
        assertEquals(1234.56, RacunSkener.procitaj(mtel.replace("77,08", "1.234,56"))!!.iznos, 0.0)
        assertEquals(1234.56, RacunSkener.procitaj(elektro.replace("90.47", "1,234.56"))!!.iznos, 0.0)
        assertEquals(90.5, RacunSkener.procitaj(elektro.replace("90.47", "90.5"))!!.iznos, 0.0)
        assertEquals(90.0, RacunSkener.procitaj(elektro.replace("90.47", "90"))!!.iznos, 0.0)
    }

    @Test
    fun neispravanIznosSeOdbija() {
        listOf("0,00", "-5,00", "", "abc", "77.08", "1.234", "1000000,00").forEach {
            assertNull("Mtel iznos '$it'", RacunSkener.procitaj(mtel.replace("77,08", it)))
        }
        listOf("0.00", "-5.00", "", "abc", "90,47", "1,234", "1000000.00").forEach {
            assertNull("Elektro iznos '$it'", RacunSkener.procitaj(elektro.replace("90.47", it)))
        }
    }

    @Test
    fun nepoznatiKodoviSeOdbijaju() {
        listOf("", ";;;;;", "https://example.com/?a=1;b=2", "BCD;002;1;SCT;X;Y", "00M1234567012345678900007708").forEach {
            assertNull(it, RacunSkener.procitaj(it))
        }
    }

    @Test
    fun dupliRacunSePamtiDoKrajaRada() {
        val prefs = FakeSharedPreferences()
        val prvi = RacunSkener.procitaj(mtel)!!
        val drugi = RacunSkener.procitaj(elektro)!!
        assertFalse(SkeniraniRacuni.vecSkeniran(prefs, prvi))
        SkeniraniRacuni.zapamti(prefs, 1, prvi)
        SkeniraniRacuni.zapamti(prefs, 2, drugi)
        assertTrue(SkeniraniRacuni.vecSkeniran(prefs, prvi))
        assertTrue(SkeniraniRacuni.vecSkeniran(prefs, drugi))
        SkeniraniRacuni.obrisi(prefs)
        assertFalse(SkeniraniRacuni.vecSkeniran(prefs, prvi))
    }

    @Test
    fun obrisanaUplataSeMozePonovoSkenirati() {
        val prefs = FakeSharedPreferences()
        val prvi = RacunSkener.procitaj(mtel)!!
        val drugi = RacunSkener.procitaj(elektro)!!
        SkeniraniRacuni.zapamti(prefs, 1, prvi)
        SkeniraniRacuni.zapamti(prefs, 11, drugi)
        SkeniraniRacuni.zaboravi(prefs, 1)
        assertFalse(SkeniraniRacuni.vecSkeniran(prefs, prvi))
        assertTrue(SkeniraniRacuni.vecSkeniran(prefs, drugi))
    }

    @Test
    fun racunUnesenDvaPutaOstajeZapamcenDokSeNeObrisuObjeUplate() {
        val prefs = FakeSharedPreferences()
        val racun = RacunSkener.procitaj(mtel)!!
        SkeniraniRacuni.zapamti(prefs, 1, racun)
        SkeniraniRacuni.zapamti(prefs, 2, racun)
        SkeniraniRacuni.zaboravi(prefs, 1)
        assertTrue(SkeniraniRacuni.vecSkeniran(prefs, racun))
        SkeniraniRacuni.zaboravi(prefs, 2)
        assertFalse(SkeniraniRacuni.vecSkeniran(prefs, racun))
    }
}
