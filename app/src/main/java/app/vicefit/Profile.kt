package app.vicefit

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

enum class Sex(val labelText: Localized) {
    MALE(t("Masculino", "Male", "Masculino")),
    FEMALE(t("Feminino", "Female", "Femenino")),
    ;

    val label: String get() = labelText.text
}

/** One profile change: when (epoch ms), which field and the new value. */
data class Entry(val at: Long, val field: String, val value: String)

/** Local text history: one "at;field;value" line per change, append only. */
object History {
    fun line(e: Entry): String = "${e.at};${e.field};${e.value.replace(";", ",").replace("\n", " ")}"

    fun parse(text: String): List<Entry> = text.lines().mapNotNull { l ->
        val p = l.split(";", limit = 3)
        val at = p.getOrNull(0)?.toLongOrNull()
        if (p.size < 3 || at == null) {
            return@mapNotNull null
        }

        Entry(at, p[1], p[2])
    }

    /** Series of a numeric field in time order (for the progress chart). */
    fun series(entries: List<Entry>, field: String): List<Pair<Long, Float>> =
        entries.filter { it.field == field }.mapNotNull { e -> e.value.toFloatOrNull()?.let { e.at to it } }.sortedBy { it.first }
}

/** Health math. Weight in kg, height in cm. */
object Health {
    fun bmi(weight: Float, heightCm: Int): Float? {
        if (weight <= 0f || heightCm <= 0) {
            return null
        }
        val m = heightCm / 100f

        return weight / (m * m)
    }

    /** WHO classes for adults, in the current language. */
    fun bmiClass(bmi: Float): String = when {
        bmi < 18.5f -> tr("Abaixo do peso", "Underweight", "Bajo peso")
        bmi < 25f -> tr("Peso normal", "Normal weight", "Peso normal")
        bmi < 30f -> tr("Sobrepeso", "Overweight", "Sobrepeso")
        bmi < 35f -> tr("Obesidade grau 1", "Obesity class 1", "Obesidad grado 1")
        bmi < 40f -> tr("Obesidade grau 2", "Obesity class 2", "Obesidad grado 2")
        else -> tr("Obesidade grau 3", "Obesity class 3", "Obesidad grado 3")
    }

    /**
     * Body fat estimated with the Deurenberg, Weststrate and Seidell formula (1991, Br J Nutr 65:105): %BF = 1.20 x BMI + 0.23 x age - 10.8 x sex (1 = male, 0 = female) - 5.4. Adults only.
     */
    fun bodyFat(bmi: Float, age: Int, sex: Sex?): Float? {
        if (sex == null || age < 18) {
            return null
        }
        val s = if (sex == Sex.MALE) 1f else 0f

        return 1.2f * bmi + 0.23f * age - 10.8f * s - 5.4f
    }

    /** Number with the decimal separator of the current language. */
    fun num(v: Float, decimals: Int = 1): String = "%.${decimals}f".format(I18n.current.locale, v)
}

/**
 * Player's weight, height, age and sex (SharedPreferences "profile") and the history of every change ([historyFile], in the app's internal folder). 0 / null = not set yet.
 */
class Profile(private val sp: SharedPreferences, private val historyFile: File) {
    var weight by mutableFloatStateOf(sp.getFloat("weight", 0f))
        private set
    var height by mutableIntStateOf(sp.getInt("height", 0))
        private set
    var age by mutableIntStateOf(sp.getInt("age", 0))
        private set
    var sex by mutableStateOf(sp.getString("sex", null)?.let { s -> Sex.entries.firstOrNull { it.name == s } })
        private set
    var history by mutableStateOf(if (historyFile.exists()) History.parse(historyFile.readText()) else emptyList())
        private set

    val bmi: Float? get() = Health.bmi(weight, height)

    fun saveWeight(v: Float) {
        weight = v
        sp.edit().putFloat("weight", v).apply()
        record("weight", "%.1f".format(java.util.Locale.US, v))
    }

    fun saveHeight(v: Int) {
        height = v
        sp.edit().putInt("height", v).apply()
        record("height", "$v")
    }

    fun saveAge(v: Int) {
        age = v
        sp.edit().putInt("age", v).apply()
        record("age", "$v")
    }

    fun saveSex(v: Sex) {
        sex = v
        sp.edit().putString("sex", v.name).apply()
        record("sex", v.name)
    }

    /** Every change goes to the history (the name too, called by the settings screen). */
    fun record(field: String, value: String) {
        val e = Entry(System.currentTimeMillis(), field, value)
        history = history + e
        runCatching { historyFile.appendText(History.line(e) + "\n") }
    }

    companion object {
        const val PREFS = "profile"
        const val HISTORY_FILE = "profile-history.txt"
    }
}
