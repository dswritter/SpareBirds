package app.sparebirds.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.store by preferencesDataStore(name = "sparebirds_local")

/**
 * Small device-local state (not secrets; the session lives in encrypted prefs):
 * first-run flags, guest preferences, saved slots and the WhatsApp toggle.
 */
@Singleton
class LocalStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val prefs = stringPreferencesKey("explore_prefs")
        val saved = stringSetPreferencesKey("saved_slots")
        val whatsapp = booleanPreferencesKey("whatsapp_updates")
        val askedLocation = booleanPreferencesKey("asked_location")
    }

    val onboarded: Flow<Boolean> = context.store.data.map { it[K.onboarded] ?: false }
    suspend fun setOnboarded() { context.store.edit { it[K.onboarded] = true } }

    val preferences: Flow<Preferences> = context.store.data.map { p ->
        p[K.prefs]?.let { runCatching { json.decodeFromString<Preferences>(it) }.getOrNull() } ?: Preferences()
    }
    suspend fun preferencesNow(): Preferences = preferences.first()
    suspend fun setPreferences(prefs: Preferences) {
        context.store.edit { it[K.prefs] = json.encodeToString(Preferences.serializer(), prefs) }
    }

    val savedSlots: Flow<Set<String>> = context.store.data.map { it[K.saved] ?: emptySet() }
    suspend fun toggleSaved(slotId: String): Boolean {
        var nowSaved = false
        context.store.edit {
            val cur = it[K.saved] ?: emptySet()
            nowSaved = slotId !in cur
            it[K.saved] = if (nowSaved) cur + slotId else cur - slotId
        }
        return nowSaved
    }

    val whatsappUpdates: Flow<Boolean> = context.store.data.map { it[K.whatsapp] ?: true }
    suspend fun setWhatsapp(on: Boolean) { context.store.edit { it[K.whatsapp] = on } }

    val askedLocation: Flow<Boolean> = context.store.data.map { it[K.askedLocation] ?: false }
    suspend fun setAskedLocation() { context.store.edit { it[K.askedLocation] = true } }
}
