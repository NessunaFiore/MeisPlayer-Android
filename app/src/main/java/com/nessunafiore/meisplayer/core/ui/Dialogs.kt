package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis

/** Pide un nombre, que no puede quedar vacío. [busy]: se está guardando; [error]: por qué no se pudo. */
@Composable
fun NameDialog(title: String, initial: String = "", onConfirm: (String) -> Unit, onDismiss: () -> Unit, busy: Boolean = false, error: String? = null) {
    var text by remember { mutableStateOf(initial) }
    var missing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val p = Meis.palette
    val confirm = { if (busy) Unit else if (text.isBlank()) missing = true else onConfirm(text.trim()) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text, textContentColor = p.text,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it; missing = false }, Modifier.focusRequester(focus), singleLine = true, enabled = !busy, isError = missing || error != null, label = { Text(stringResource(R.string.playlists_name)) },
                supportingText = (if (missing) stringResource(R.string.playlists_nameMissing) else error)?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { confirm() }),
            )
        },
        confirmButton = { TextButton(confirm, enabled = !busy) { Text(stringResource(if (busy) R.string.state_loading else R.string.common_save), color = p.accent) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), color = p.textMuted) } },
    )
}

@Composable
fun ConfirmDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit, confirmLabel: String? = null) {
    val p = Meis.palette
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text,
        title = { Text(title) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirmLabel ?: stringResource(R.string.common_delete), color = if (confirmLabel == null) p.danger else p.accent) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), color = p.textMuted) } },
    )
}
