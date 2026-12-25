package com.nessunafiore.meisplayer.core.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.nessunafiore.meisplayer.AppGraph

/** ViewModel de una pantalla: vive tanto como la actividad y recibe del grafo solo lo que necesita. */
@Composable
inline fun <reified VM : ViewModel> graphViewModel(noinline create: AppGraph.() -> VM): VM {
    val graph = LocalGraph.current
    val activity = LocalContext.current.activity()
    return remember(activity) { ViewModelProvider(activity, GraphFactory(graph, create))[VM::class.java] }
}

class GraphFactory(private val graph: AppGraph, private val create: AppGraph.() -> ViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = graph.create() as T
}

tailrec fun Context.activity(): ComponentActivity = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.activity()
    else -> error("Sin actividad")
}
