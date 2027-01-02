package com.nessunafiore.meisplayer.feature.link

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.FoundPc
import com.nessunafiore.meisplayer.link.LinkQr
import com.nessunafiore.meisplayer.link.LinkRejected
import com.nessunafiore.meisplayer.link.LinkRepository
import kotlinx.coroutines.launch

/** Buscar la PC en la red y vincularla con su código. */
class LinkViewModel(private val link: LinkRepository, private val forgotten: () -> Unit) : ViewModel() {
    val state = link.state
    val refused = link.refused

    enum class Problem { NOT_FOUND, BAD_CODE, FAILED, NO_SCANNER, OTHER_QR }

    var found by mutableStateOf<List<FoundPc>>(emptyList()); private set
    var chosen by mutableStateOf<FoundPc?>(null)
    var address by mutableStateOf("")
    var code by mutableStateOf("")
    var busy by mutableStateOf(false); private set
    var problem by mutableStateOf<Problem?>(null); private set

    fun search() = work {
        found = link.discover()
        chosen = found.firstOrNull()
        if (found.isEmpty()) problem = Problem.NOT_FOUND
    }

    /** Abre el lector de Google y vincula con lo que diga el QR. */
    fun scan(context: Context) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { found ->
                val qr = LinkQr.parse(found.rawValue.orEmpty())
                if (qr == null) problem = Problem.OTHER_QR else { address = qr.address; code = qr.code; pair() }
            }
            .addOnFailureListener { problem = Problem.NO_SCANNER }
    }

    fun pair() = work {
        try {
            val cleanAddress = address.trim()
            if (cleanAddress.isNotBlank() && !cleanAddress.equals("online", ignoreCase = true)) {
                val lan = runCatching { link.at(cleanAddress) }.getOrNull()
                if (lan != null) link.pair(lan, code) else link.pairOnline(code)
            } else if (chosen != null) {
                link.pair(chosen!!, code)
            } else {
                link.pairOnline(code)
            }
            code = ""; address = ""
        } catch (_: LinkRejected) { problem = Problem.BAD_CODE }
    }

    fun forget() { link.forget(); forgotten() }
    fun command(action: Action, value: Double? = null) { link.command(action, value) }
    /** Trae la música de la PC a este teléfono. */
    fun pull() { link.pull() }
    /** Pasa a la PC lo que suena aquí. */
    fun push() { link.push() }

    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true; problem = null
        viewModelScope.launch {
            try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { problem = Problem.FAILED } finally { busy = false }
        }
    }
}

@Composable
fun linkViewModel() = graphViewModel { LinkViewModel(link, sync::unlinked) }
