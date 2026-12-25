package ba.dejan.postonosa

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import ba.dejan.postonosa.ui.theme.GlavnaBoja
import ba.dejan.postonosa.ui.theme.SporednaBoja
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

// Ekran kamere, zaključan uspravno (vidi AndroidManifest.xml)
class QrSkenerActivity : CaptureActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15+ crta ispod sistemskih traka, pa bi uputstvo na dnu bilo prekriveno
        ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(android.R.id.content)) { view, insets ->
            val trake = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(trake.left, trake.top, trake.right, trake.bottom)
            insets
        }
        dodajDugmeZatvori()
    }
    private fun dodajDugmeZatvori() {
        fun px(dp: Int) = (dp * resources.displayMetrics.density).toInt()
        val visina = px(60)
        val razmak = px(16)
        val pozadina = GradientDrawable().apply {
            setColor(GlavnaBoja.toArgb())
            cornerRadius = px(16).toFloat()
        }
        val dugme = android.widget.Button(this).apply {
            text = "ZATVORI"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(SporednaBoja.toArgb())
            background = RippleDrawable(ColorStateList.valueOf(0x33000000), pozadina, null)
            setOnClickListener { finish() }
        }
        addContentView(
            dugme,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, visina, Gravity.BOTTOM).apply {
                setMargins(razmak, razmak, razmak, razmak)
            }
        )
        findViewById<View>(com.google.zxing.client.android.R.id.zxing_status_view)
            .updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = visina + 2 * razmak }
    }
}
// Dugme skenera koje stoji desno od glavnog dugmeta
@Composable
fun QrDugme(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = GlavnaBoja),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.qr_skener),
            contentDescription = "Skeniraj račun",
            tint = SporednaBoja,
            modifier = Modifier.size(36.dp)
        )
    }
}
// Vraća akciju koja otvara kameru. Prepoznat račun se odmah snima, bez potvrde.
@Composable
fun rememberQrSkener(dao: RacunDao, prefs: SharedPreferences, nakonUnosa: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    var dupliRacun by remember { mutableStateOf<SkeniraniRacun?>(null) }
    val snimi = { racun: SkeniraniRacun ->
        snimiSkeniraniRacun(context, dao, prefs, racun)
        nakonUnosa()
    }
    val launcher = rememberLauncherForActivityResult(ScanContract()) { rezultat ->
        val sadrzaj = rezultat.contents
        if (sadrzaj == null) {
            // Nazad iz kamere ne traži poruku, odbijena dozvola traži
            if (rezultat.originalIntent?.getBooleanExtra(Intents.Scan.MISSING_CAMERA_PERMISSION, false) == true) {
                Toast.makeText(context, "Skener traži dozvolu za kameru. Uključi je u podešavanjima telefona.", Toast.LENGTH_LONG).show()
            }
        } else {
            val racun = RacunSkener.procitaj(sadrzaj)
            when {
                racun == null -> Toast.makeText(context, "Račun nije prepoznat i NIJE unesen. Unesi iznos ručno.", Toast.LENGTH_LONG).show()
                SkeniraniRacuni.vecSkeniran(prefs, racun) -> dupliRacun = racun
                else -> snimi(racun)
            }
        }
    }
    dupliRacun?.let { racun ->
        AlertDialog(
            onDismissRequest = { dupliRacun = null },
            containerColor = Color.White,
            title = { Text("Račun je već skeniran", fontWeight = FontWeight.Bold, color = Color.Black) },
            text = {
                Text(
                    "${racun.usluga}: ${String.format("%.2f", racun.iznos)} KM\nPoziv na broj: ${racun.pozivNaBroj}\n\nUnesi ponovo?",
                    fontSize = 16.sp,
                    color = Color.Black
                )
            },
            confirmButton = {
                Button(
                    onClick = { dupliRacun = null },
                    colors = ButtonDefaults.buttonColors(containerColor = GlavnaBoja),
                    shape = RoundedCornerShape(16.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                ) {
                    Text("ODUSTANI", color = SporednaBoja, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    dupliRacun = null
                    snimi(racun)
                }) {
                    Text("UNESI", color = Color.Gray)
                }
            }
        )
    }
    return {
        launcher.launch(
            ScanOptions()
                .setCaptureActivity(QrSkenerActivity::class.java)
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Upravljaj blicom pomoću tipki za jačinu zvuka.")
                .setBeepEnabled(false)
                .setOrientationLocked(true)
                .addExtra(Intents.Scan.SHOW_MISSING_CAMERA_PERMISSION_DIALOG, false)
        )
    }
}

private fun snimiSkeniraniRacun(context: Context, dao: RacunDao, prefs: SharedPreferences, racun: SkeniraniRacun) {
    val provizija = Kalkulator.izracunaj(context, racun.iznos)
    val idUplate = dao.dodajRacun(Racun(tipUsluge = racun.usluga, iznos = racun.iznos, provizija = provizija))
    SkeniraniRacuni.zapamti(prefs, idUplate, racun)
    Sesija.osvjeziBazu.value += 1
    val iznosi = "${String.format("%.2f", racun.iznos)} + ${String.format("%.2f", provizija)} KM"
    Toast.makeText(context, "${racun.usluga}: $iznosi\nUplata snimljena!", Toast.LENGTH_LONG).show()
}
