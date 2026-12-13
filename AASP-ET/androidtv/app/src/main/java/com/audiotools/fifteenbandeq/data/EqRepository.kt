package com.audiotools.fifteenbandeq.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.audiotools.fifteenbandeq.audio.Biquad
import com.audiotools.fifteenbandeq.audio.EqSettings
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.eqDataStore by preferencesDataStore(name = "eq_state")

data class PersistedEq(
    val settings: EqSettings,
    val presetId: String?
)

class EqRepository(context: Context) {

    private val appContext = context.applicationContext
    private val stateKey = stringPreferencesKey("eq_state_json")

    suspend fun load(): PersistedEq? {
        val preferences = appContext.eqDataStore.data.first()
        val json = preferences[stateKey] ?: return null
        return runCatching { decode(json) }.getOrNull()
    }

    suspend fun save(state: PersistedEq) {
        val json = encode(state)
        appContext.eqDataStore.edit { preferences ->
            preferences[stateKey] = json
        }
    }

    private fun encode(state: PersistedEq): String {
        val gains = JSONArray()
        state.settings.gains.forEach { gains.put(it.toDouble()) }

        val bypassed = JSONArray()
        state.settings.bypassed.forEach { bypassed.put(it) }

        return JSONObject().apply {
            put("gains", gains)
            put("bypassed", bypassed)
            put("globalBypass", state.settings.globalBypass)
            put("presetId", state.presetId ?: JSONObject.NULL)
        }.toString()
    }

    private fun decode(json: String): PersistedEq {
        val root = JSONObject(json)
        val gainsJson = root.optJSONArray("gains")
        val bypassedJson = root.optJSONArray("bypassed")

        val gains = List(Biquad.BAND_COUNT) { band ->
            gainsJson?.optDouble(band, 0.0)?.toFloat()?.coerceIn(-12f, 12f) ?: 0f
        }
        val bypassed = List(Biquad.BAND_COUNT) { band ->
            bypassedJson?.optBoolean(band, false) ?: false
        }
        val presetId = if (root.isNull("presetId")) {
            null
        } else {
            root.optString("presetId").takeIf { it.isNotBlank() }
        }

        return PersistedEq(
            settings = EqSettings(
                gains = gains,
                bypassed = bypassed,
                globalBypass = root.optBoolean("globalBypass", false)
            ),
            presetId = presetId
        )
    }
}
