package com.example.meisplayerandroid.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.meisplayerandroid.model.Cancion
import com.example.meisplayerandroid.model.HistorialItem
import kotlin.math.min

@Composable
fun AppPrincipal(viewModel: MainViewModel) {
    val context = LocalContext.current

    if (viewModel.mostrarDialogoBorrar) {
        AlertDialog(
            onDismissRequest = { viewModel.mostrarDialogoBorrar = false },
            title = { Text("Borrar Historial") },
            text = { Text("¿Estás seguro de que deseas eliminar todo el historial de búsquedas?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.guardarHistorialEnMemoria(emptyList())
                    viewModel.mostrarDialogoBorrar = false
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.mostrarDialogoBorrar = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Home, contentDescription = "Inicio") },
                    label = { Text("Inicio") },
                    selected = viewModel.pantallaActual == "inicio",
                    onClick = { viewModel.pantallaActual = "inicio" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Historial") },
                    label = { Text("Historial") },
                    selected = viewModel.pantallaActual == "historial",
                    onClick = { viewModel.pantallaActual = "historial" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Settings, contentDescription = "Ajustes") },
                    label = { Text("Ajustes") },
                    selected = viewModel.pantallaActual == "ajustes",
                    onClick = { viewModel.pantallaActual = "ajustes" }
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            if (viewModel.pantallaActual == "inicio") {
                item {
                    Text(
                        text = "Mei's Player",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = viewModel.url,
                        onValueChange = { viewModel.url = it },
                        label = { Text("Enlace de Spotify o YouTube") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        trailingIcon = {
                            if (viewModel.url.isNotEmpty()) {
                                IconButton(onClick = { viewModel.url = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Limpiar")
                                }
                            }
                        }
                    )
                    Button(
                        onClick = { viewModel.ejecutarBusqueda() },
                        enabled = !viewModel.cargando && viewModel.url.isNotBlank() && !viewModel.descargandoGlobal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text(if (viewModel.cargando) "Buscando..." else "Buscar Música")
                    }
                    if (viewModel.cargando) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (viewModel.descargandoGlobal) {
                        Spacer(modifier = Modifier.height(16.dp))
                        val dots = ".".repeat(viewModel.animacionPuntos)
                        Text(
                            text = viewModel.cancionActual,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(text = "${viewModel.textoDescarga}$dots", fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (viewModel.progresoTotal > 0) viewModel.progresoActual.toFloat() / viewModel.progresoTotal.toFloat() else 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                        )
                        Text(
                            text = "Canción ${min(viewModel.progresoActual + 1, viewModel.progresoTotal)} de ${viewModel.progresoTotal} · Exitosas: ${viewModel.exitos} · Fallos: ${viewModel.fallos}",
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.pausado = !viewModel.pausado },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                Text(if (viewModel.pausado) "Reanudar" else "Pausar")
                            }
                            Button(
                                onClick = { viewModel.descargandoGlobal = false },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Detener")
                            }
                        }
                    }

                    if (viewModel.mensajeError.isNotEmpty()) {
                        Text(
                            text = viewModel.mensajeError,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    if (viewModel.mensajeEstado.isNotEmpty()) {
                        Text(
                            text = viewModel.mensajeEstado,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    if (viewModel.cancionesState.isNotEmpty() && !viewModel.descargandoGlobal) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = viewModel.tituloLista, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(text = "${viewModel.cancionesState.size} canciones", fontSize = 14.sp)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val allSelected = viewModel.cancionesState.all { it.isSelected }
                                    val nuevaLista = viewModel.cancionesState.map { it.copy(isSelected = !allSelected) }
                                    viewModel.cancionesState.clear()
                                    viewModel.cancionesState.addAll(nuevaLista)
                                    viewModel.guardarListaEnArchivo()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Marcar/Desmarcar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { viewModel.iniciarDescargaMasiva() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Descargar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                itemsIndexed(viewModel.cancionesState) { index, cancion ->
                    ItemCancionCard(
                        cancion = cancion,
                        descargandoGlobal = viewModel.descargandoGlobal,
                        onSelectionChanged = { isChecked ->
                            viewModel.cancionesState[index] = cancion.copy(isSelected = isChecked)
                            viewModel.guardarListaEnArchivo()
                        }
                    )
                }
            }

            if (viewModel.pantallaActual == "historial") {
                item {
                    Text(
                        text = "Historial de Búsquedas",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
                val historialList = viewModel.obtenerHistorial()
                itemsIndexed(historialList) { _, item ->
                    ItemHistorialCard(
                        item = item,
                        onAbrir = {
                            viewModel.url = item.url
                            viewModel.pantallaActual = "inicio"
                            viewModel.ejecutarBusqueda(esDesdeHistorial = true)
                        }
                    )
                }
            }

            if (viewModel.pantallaActual == "ajustes") {
                item {
                    Text(text = "Configuración", fontSize = 24.sp, fontWeight = FontWeight.Bold)

                    // Card de Apariencia y Tema (Solo RadioButtons)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Apariencia y Tema", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = viewModel.modoTema == "oscuro",
                                    onClick = { viewModel.cambiarTema("oscuro") }
                                )
                                Text("Oscuro")
                                Spacer(modifier = Modifier.width(16.dp))
                                RadioButton(
                                    selected = viewModel.modoTema == "claro",
                                    onClick = { viewModel.cambiarTema("claro") }
                                )
                                Text("Claro")
                                Spacer(modifier = Modifier.width(16.dp))
                                RadioButton(
                                    selected = viewModel.modoTema == "sistema",
                                    onClick = { viewModel.cambiarTema("sistema") }
                                )
                                Text("Sistema")
                            }
                        }
                    }

                    // Card de Spotify
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Modo de Spotify", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = viewModel.modoSeleccionado == "scraping",
                                    onClick = { viewModel.modoSeleccionado = "scraping" }
                                )
                                Text("Sin API (Público)")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = viewModel.modoSeleccionado == "api",
                                    onClick = { viewModel.modoSeleccionado = "api" }
                                )
                                Text("Con API (Requiere llaves)")
                            }

                            if (viewModel.modoSeleccionado == "api") {
                                OutlinedTextField(
                                    value = viewModel.clientId,
                                    onValueChange = { viewModel.clientId = it },
                                    label = { Text("Client ID") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                )
                                OutlinedTextField(
                                    value = viewModel.clientSecret,
                                    onValueChange = { viewModel.clientSecret = it },
                                    label = { Text("Client Secret (opcional)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (viewModel.spotifyAutorizado) "Estado: autorizado en Spotify" else "Estado: sin autorizar en Spotify",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "La primera vez se abre Spotify en el navegador para dar permiso a la app. " +
                                            "En el panel de Spotify for Developers debe estar registrada la URL de retorno " +
                                            "http://127.0.0.1:8080/callback",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.autorizarDesdeAjustes() },
                                        enabled = !viewModel.autorizando && viewModel.clientId.isNotBlank(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            if (viewModel.autorizando) "Esperando..." else if (viewModel.spotifyAutorizado) "Reautorizar" else "Autorizar",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.cerrarSesionSpotify() },
                                        enabled = viewModel.spotifyAutorizado && !viewModel.autorizando,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cerrar sesión", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (viewModel.mensajeAjustes.isNotEmpty()) {
                                    Text(
                                        text = viewModel.mensajeAjustes,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.guardarConfig() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp)
                            ) {
                                Text("Guardar Configuración")
                            }
                        }
                    }

                    // Card de Soporte y Apoyo (Ko-fi)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Soporte y Apoyo", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "¿Te gusta Mei's Player? Puedes apoyar el desarrollo en Ko-fi.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/xannystar"))
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5E5B))
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Apoyar en Ko-fi", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Card de Gestión de Datos (Borrar Historial separado)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Gestión de Datos", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Elimina el historial de búsquedas guardado en el dispositivo.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = { viewModel.mostrarDialogoBorrar = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Borrar Historial")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemCancionCard(
    cancion: Cancion,
    descargandoGlobal: Boolean,
    onSelectionChanged: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = cancion.isSelected,
                onCheckedChange = onSelectionChanged,
                enabled = !descargandoGlobal
            )
            if (cancion.coverUrl != null) {
                Image(
                    painter = rememberAsyncImagePainter(cancion.coverUrl),
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = cancion.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${cancion.artist} • ${cancion.durationStr}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ItemHistorialCard(
    item: HistorialItem,
    onAbrir: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.portada != null) {
                Image(
                    painter = rememberAsyncImagePainter(item.portada),
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.nombre, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = item.tipo.uppercase(), fontSize = 12.sp)
            }
            TextButton(onClick = onAbrir) {
                Text("Abrir")
            }
        }
    }
}
