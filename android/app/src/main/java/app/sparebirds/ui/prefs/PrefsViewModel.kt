package app.sparebirds.ui.prefs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sparebirds.core.AppException
import app.sparebirds.data.AuthRepository
import app.sparebirds.data.LocalStore
import app.sparebirds.data.Preferences
import app.sparebirds.data.ProfileRepository
import app.sparebirds.ui.common.UserMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PrefsUiState(
    val prefs: Preferences = Preferences(),
    val page: Int = 0,
    val place: String = "your area",
    val profileCity: String? = null,
    val saving: Boolean = false,
    val done: Boolean = false,
)

@HiltViewModel
class PrefsViewModel @Inject constructor(
    private val local: LocalStore,
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(PrefsUiState())
    val state: StateFlow<PrefsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val localPrefs = local.preferencesNow()
            val server = if (auth.isSignedIn) runCatching { profiles.preferences() }.getOrNull() else null
            val me = profiles.me.value
            val prefs = server ?: localPrefs
            _state.update {
                it.copy(
                    prefs = prefs.copy(city = prefs.city ?: me?.city),
                    place = me?.homeArea ?: me?.city ?: app.sparebirds.core.BackendConfig.DEFAULT_CITY,
                    profileCity = me?.city,
                )
            }
        }
    }

    fun update(f: (Preferences) -> Preferences) = _state.update { it.copy(prefs = f(it.prefs)) }
    fun toggleCell(day: Int, part: Int) = update { p ->
        val i = day * 3 + part
        val chars = p.availability.padEnd(21, '0').toCharArray()
        chars[i] = if (chars[i] == '1') '0' else '1'
        p.copy(availability = String(chars))
    }
    fun toggleCategory(cat: String) = update { p ->
        val next = if (cat in p.categories) p.categories - cat else p.categories + cat
        p.copy(categories = next.ifEmpty { p.categories })
    }
    fun next() = _state.update { it.copy(page = 1) }
    fun back(): Boolean = if (_state.value.page == 1) { _state.update { it.copy(page = 0) }; true } else false

    /** Saves to the device (guests) and to `preferences` when signed in. */
    fun save() {
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val st = _state.value
            // Blank or the profile's own city means "use the profile city", stored as null.
            val city = st.prefs.city?.trim()?.take(60)?.takeIf { it.length >= 2 && !it.equals(st.profileCity, ignoreCase = true) }
            val p = st.prefs.copy(city = city)
            local.setPreferences(p)
            if (auth.isSignedIn) {
                try { profiles.savePreferences(p, markOnboarded = true) } catch (e: AppException) { messages.show(e.copy) }
            }
            local.setOnboarded()
            _state.update { it.copy(saving = false, done = true) }
        }
    }

    fun skip() {
        viewModelScope.launch {
            if (auth.isSignedIn) {
                try { profiles.markOnboarded() } catch (e: AppException) { messages.show(e.copy) }
            }
            local.setOnboarded()
            _state.update { it.copy(done = true) }
        }
    }
}
