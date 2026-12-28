package com.nessunafiore.meisplayer.feature.party

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.nessunafiore.meisplayer.account.AccountRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.RoomOver
import com.nessunafiore.meisplayer.party.PartyHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Crear una party online o entrar en la de alguien. */
class OnlineViewModel(private val online: OnlineParty, private val home: PartyHost, private val account: AccountRepository, private val settings: SettingsStore) : ViewModel() {
    val accountState = account.state

    enum class Problem { BAD_CODE, OTHER_QR, NO_SCANNER, NETWORK }

    var name by mutableStateOf(settings.getString(NAME) ?: account.state.value.profile?.name.orEmpty())
    var photo by mutableStateOf(settings.getString(PHOTO) != "no")
    var code by mutableStateOf("")
    var busy by mutableStateOf(false); private set
    var problem by mutableStateOf<Problem?>(null); private set

    fun create() = work { online.create(name.trim(), shownPhoto()) }
    fun join() = work { online.join(code, name.trim(), shownPhoto()) }

    /** Abre el lector de Google y entra con lo que diga el QR. */
    fun scan(context: Context) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { found ->
                val read = OnlineParty.cleanCode(found.rawValue.orEmpty())
                if (read == null) problem = Problem.OTHER_QR else { code = read; join() }
            }
            .addOnFailureListener { problem = Problem.NO_SCANNER }
    }

    private fun shownPhoto() = account.state.value.profile?.photo?.takeIf { photo }

    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true; problem = null
        settings.putString(NAME, name.trim()); settings.putString(PHOTO, if (photo) "yes" else "no")
        viewModelScope.launch {
            try { home.stop(); block(); code = "" } catch (e: CancellationException) { throw e } catch (_: RoomOver) { problem = Problem.BAD_CODE } catch (_: Exception) { problem = Problem.NETWORK } finally { busy = false }
        }
    }

    private companion object { const val NAME = "partyName"; const val PHOTO = "partyPhoto" }
}
