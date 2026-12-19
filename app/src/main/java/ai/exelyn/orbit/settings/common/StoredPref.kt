package ai.exelyn.orbit.settings.common

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import ai.exelyn.orbit.util.BoolPref
import ai.exelyn.orbit.util.IntPref
import ai.exelyn.orbit.util.StringPref
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.util.set
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class StoredPref<T>(
    initial: T,
    private val write: (T) -> Unit,
    private val onChange: (T) -> Unit = {}
) : ReadWriteProperty<Any?, T> {
    private val state = mutableStateOf(initial)

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        if (value == state.value) return
        write(value)
        state.value = value
        onChange(value)
    }
}

fun SharedPreferences.stored(pref: BoolPref, onChange: (Boolean) -> Unit = {}) =
    StoredPref(this[pref], { this[pref] = it }, onChange)

fun SharedPreferences.stored(pref: IntPref, onChange: (Int) -> Unit = {}) =
    StoredPref(this[pref], { this[pref] = it }, onChange)

fun SharedPreferences.stored(pref: StringPref, onChange: (String) -> Unit = {}) =
    StoredPref(this[pref], { this[pref] = it }, onChange)
