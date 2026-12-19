package ai.exelyn.orbit.settings.datasaver

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import ai.exelyn.orbit.util.BoolPref
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.util.set

class DataSaverUiState(private val prefs: SharedPreferences) {
    private val values = mutableStateMapOf<BoolPref, Boolean>().apply {
        DataSaverMode.SETTINGS.forEach { put(it, prefs[it]) }
    }

    operator fun get(pref: BoolPref): Boolean = values[pref] ?: prefs[pref]

    fun toggle(pref: BoolPref) {
        if (pref != DataSaverMode.ENABLED && !this[DataSaverMode.ENABLED]) return
        val newValue = !this[pref]
        prefs[pref] = newValue
        values[pref] = newValue
    }
}
