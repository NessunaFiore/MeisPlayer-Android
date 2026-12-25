package com.nessunafiore.meisplayer.account

import com.nessunafiore.meisplayer.core.security.SecretVault
import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Account(
    val connected: Boolean = false,
    val profile: Profile? = null,
    val profiles: List<Profile> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    /** Hay varios canales y todavía no se eligió uno. */
    val mustChoose get() = connected && profile == null && profiles.size > 1
}

/** Sesión de YouTube Music y canal elegido. Cookies y perfil quedan cifrados con el Keystore. */
class AccountRepository(
    private val scope: CoroutineScope, private val vault: SecretVault, private val client: InnerTubeClient,
    private val onChanged: () -> Unit,
) {
    private val _state = MutableStateFlow(Account())
    val state: StateFlow<Account> = _state.asStateFlow()
    private var job: Job? = null

    init {
        scope.launch(Dispatchers.IO) {
            if (!client.hasSession()) return@launch
            _state.value = Account(connected = true, profile = vault.get(SecretVault.PROFILE)?.let(Profile::fromJson))
            loadProfiles()
        }
    }

    fun signIn(cookies: String) {
        vault.remove(SecretVault.PROFILE)
        vault.put(SecretVault.COOKIES, cookies)
        client.pageId = null
        _state.value = Account(connected = true)
        onChanged()
        loadProfiles()
    }

    fun signOut() {
        job?.cancel()
        vault.remove(SecretVault.COOKIES); vault.remove(SecretVault.PROFILE)
        client.pageId = null
        _state.value = Account()
        onChanged()
    }

    fun loadProfiles() {
        job?.cancel()
        _state.update { it.copy(loading = true, failed = false) }
        job = scope.launch {
            val found = try { client.profiles() } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
            _state.update { it.copy(profiles = found, loading = false, failed = found.isEmpty()) }
            val current = _state.value.profile
            // Con un solo canal no hay nada que preguntar; si ya había uno, se refresca su nombre y su foto.
            val match = if (current == null) found.singleOrNull() else found.firstOrNull { it.id == current.id }
            if (match != null && match.copy(selected = false) != current) store(match, changed = current == null)
        }
    }

    fun select(profile: Profile) { scope.launch { store(profile, changed = true) } }

    private fun store(profile: Profile, changed: Boolean) {
        val clean = profile.copy(selected = false)
        vault.put(SecretVault.PROFILE, clean.toJson())
        client.pageId = clean.id.ifEmpty { null }
        _state.update { it.copy(profile = clean) }
        if (changed) onChanged()
    }
}
