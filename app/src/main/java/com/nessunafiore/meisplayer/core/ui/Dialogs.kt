package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.model.Playlist

@Composable
fun NameDialog(title: String, initial: String = "", onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var missing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val p = Meis.palette
    val confirm = { if (text.isBlank()) missing = true else onConfirm(text.trim()) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text, textContentColor = p.text,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it; missing = false }, Modifier.focusRequester(focus), singleLine = true, isError = missing, label = { Text(stringResource(R.string.playlists_name)) },
                supportingText = if (missing) ({ Text(stringResource(R.string.playlists_nameMissing)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { confirm() }),
            )
        },
        confirmButton = { TextButton(confirm) { Text(stringResource(R.string.common_save), color = p.accent) } },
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

/** Elegir una lista para añadir canciones; permite crear una nueva. */
@Composable
fun PlaylistPicker(lists: List<Playlist>, onPick: (Playlist) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val p = Meis.palette
    if (creating) { NameDialog(stringResource(R.string.playlists_create), onConfirm = { onCreate(it); onDismiss() }, onDismiss = { creating = false }); return }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text,
        title = { Text(stringResource(R.string.menu_addToPlaylist)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                for (l in lists.filterNot { it.isAlbum }) {
                    Text(
                        if (l.isFavorites) stringResource(R.string.playlists_favorites) else l.name, color = p.text,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(l); onDismiss() }.padding(vertical = Space.s3),
                    )
                }
            }
        },
        confirmButton = { TextButton({ creating = true }) { Text(stringResource(R.string.playlists_create), color = p.accent) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), color = p.textMuted) } },
    )
}
