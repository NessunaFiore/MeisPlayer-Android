package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

data class SheetAction(val icon: ImageVector, val label: String, val danger: Boolean = false, val onClick: () -> Unit)

/** Hoja inferior con una lista de acciones (menú contextual de una lista, orden, etc.). */
@Composable
fun ActionSheet(title: String?, subtitle: String? = null, actions: List<SheetAction>, onDismiss: () -> Unit) {
    ActionSheet(actions, onDismiss) {
        if (title != null) Column(Modifier.padding(start = Space.s5, end = Space.s5, top = Space.s2, bottom = Space.s4)) {
            Ellipsis(title, bold = true)
            if (subtitle != null) Ellipsis(subtitle, color = Meis.palette.textMuted)
        }
    }
}

/** La misma hoja con un encabezado propio. */
@Composable
fun ActionSheet(actions: List<SheetAction>, onDismiss: () -> Unit, header: @Composable ColumnScope.() -> Unit) = Sheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        header()
        SheetActions(actions, onDismiss)
    }
}

/** La hoja inferior de la app, con lo que haga falta dentro. [tall]: se abre entera, sin parar a media altura. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onDismiss: () -> Unit, tall: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = tall), containerColor = Meis.palette.surfaceRaised, shape = Radius.lg,
    ) { Column(Modifier.navigationBarsPadding(), content = content) }
}

/** Las acciones de una hoja, una por fila; elegir una la cierra. */
@Composable
fun SheetActions(actions: List<SheetAction>, onDismiss: () -> Unit) {
    val p = Meis.palette
    for (a in actions) Row(
        Modifier.fillMaxWidth().clickable { onDismiss(); a.onClick() }.padding(horizontal = Space.s5, vertical = Space.s3 + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(a.icon, null, tint = if (a.danger) p.danger else p.textMuted, modifier = Modifier.size(22.dp))
        Text(a.label, color = if (a.danger) p.danger else p.text, modifier = Modifier.padding(start = Space.s4))
    }
    Spacer(Modifier.height(Space.s5))
}
