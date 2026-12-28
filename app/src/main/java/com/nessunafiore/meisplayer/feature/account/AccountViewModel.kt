package com.nessunafiore.meisplayer.feature.account

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.account.AccountRepository
import com.nessunafiore.meisplayer.account.Profile
import com.nessunafiore.meisplayer.core.ui.graphViewModel

/** La cuenta de YouTube Music y sus perfiles. */
class AccountViewModel(private val accounts: AccountRepository) : ViewModel() {
    val state = accounts.state

    /** [cookies] en formato Netscape; se guardan cifradas. */
    fun signIn(cookies: String) = accounts.signIn(cookies)
    fun signOut() = accounts.signOut()
    fun loadProfiles() = accounts.loadProfiles()
    fun select(profile: Profile) = accounts.select(profile)
}

@Composable
fun accountViewModel() = graphViewModel { AccountViewModel(account) }
