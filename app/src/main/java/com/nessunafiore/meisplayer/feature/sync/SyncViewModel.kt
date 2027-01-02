package com.nessunafiore.meisplayer.feature.sync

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
import com.nessunafiore.meisplayer.sync.SyncEngine
import kotlinx.coroutines.launch

class SyncViewModel(private val sync: SyncEngine) : ViewModel() {
    val state = sync.state
    var typed by mutableStateOf("")
    var badLink by mutableStateOf(false)
        private set
    var noScanner by mutableStateOf(false)
        private set

    fun link() = sync.link().orEmpty()
    fun create() = sync.create()
    fun leave() = sync.leave()
    /** Clashes left for another time, until the app is opened again. */
    var later by mutableStateOf(emptySet<String>())
        private set

    fun choose(key: String, option: Int) = sync.choose(key, option)
    fun postpone(key: String) { later = later + key }
    fun now() { viewModelScope.launch { sync.sync(asked = true) } }
    fun understood() = sync.understood()
    fun answer(play: Boolean) = sync.answer(play)

    fun join(text: String = typed) {
        noScanner = false
        badLink = !sync.join(text)
        if (!badLink) typed = ""
    }

    fun scan(context: Context) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { join(it.rawValue.orEmpty()) }
            .addOnFailureListener { noScanner = true }
    }
}

@Composable
fun syncViewModel(): SyncViewModel = graphViewModel { SyncViewModel(sync) }
