@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.composegrades.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.compose.material3.ExperimentalMaterial3Api

@Composable
fun HomeScreen(
    state: EventsState,
    userEmail: String?,
    onAddClick: () -> Unit,
    onEventClick: (Event) -> Unit,
    onEditClick: (Event) -> Unit,
    onDeleteClick: (Event) -> Unit,
    onSave: () -> Unit,
    onFieldChange: (title: String?, description: String?, location: String?, dateTime: String?) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var showEditor by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Eventos comunitarios")
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = "Sesión: $userEmail",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Filled.Info, contentDescription = "Acerca de")
                    }
                    TextButton(onClick = onLogout) {
                        Text("Cerrar sesión")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onAddClick()
                    showEditor = true
                }
            ) {
                Text("+")
            }
        }
    ) { pad ->
        val nowMillis = System.currentTimeMillis()
        val activeCount = state.items.count { it.dateMillis >= nowMillis }
        val pastCount = state.items.size - activeCount

        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Activos: $activeCount • Pasados: $pastCount",
                style = MaterialTheme.typography.titleMedium
            )

            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error)
            }

            // Lista de eventos
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.items) { e ->
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEventClick(e) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(e.title, style = MaterialTheme.typography.titleMedium)
                            Text("${e.location} • ${e.dateTime}")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        onEditClick(e)
                                        showEditor = true
                                    }
                                ) {
                                    Text("Editar")
                                }
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = { onDeleteClick(e) }) {
                                    Text("Borrar")
                                }
                            }
                        }
                    }
                }
            }
        }


        // Diálogo Acerca de / Licencia
        if (showAbout) {
            AlertDialog(
                onDismissRequest = { showAbout = false },
                title = { Text("Acerca de este proyecto") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Aplicación desarrollada como proyecto universitario para gestionar eventos comunitarios.")
                        Text(
                            "El contenido creado en esta app (textos, descripciones e información original) " +
                            "está licenciado bajo Creative Commons Atribución–No Comercial 4.0 Internacional (CC BY-NC 4.0)."
                        )
                        Text("Esto permite compartir y adaptar el contenido siempre que se dé crédito al autor y no se use con fines comerciales.")
                        Text("Más información: https://creativecommons.org/licenses/by-nc/4.0/")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAbout = false }) {
                        Text("Cerrar")
                    }
                }
            )
        }

        // Diálogo para crear / editar evento
        if (showEditor) {
            AlertDialog(
                onDismissRequest = { showEditor = false },
                title = {
                    Text(
                        if (state.current.id.isBlank())
                            "Nuevo evento"
                        else
                            "Editar evento"
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.current.title,
                            onValueChange = { onFieldChange(it, null, null, null) },
                            label = { Text("Título del evento") }
                        )
                        OutlinedTextField(
                            value = state.current.description,
                            onValueChange = { onFieldChange(null, it, null, null) },
                            label = { Text("Descripción") }
                        )
                        OutlinedTextField(
                            value = state.current.location,
                            onValueChange = { onFieldChange(null, null, it, null) },
                            label = { Text("Lugar") }
                        )

                        // Selector de fecha y hora dentro del diálogo
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val cal = Calendar.getInstance()

                                    val datePicker = DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            val timePicker = TimePickerDialog(
                                                context,
                                                { _, hourOfDay, minute ->
                                                    cal.set(Calendar.YEAR, year)
                                                    cal.set(Calendar.MONTH, month)
                                                    cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                                    cal.set(Calendar.MINUTE, minute)
                                                    cal.set(Calendar.SECOND, 0)
                                                    cal.set(Calendar.MILLISECOND, 0)

                                                    val fmt = SimpleDateFormat(
                                                        "dd/MM/yyyy HH:mm",
                                                        Locale.getDefault()
                                                    )
                                                    val text = fmt.format(cal.time)

                                                    onFieldChange(null, null, null, text)
                                                },
                                                cal.get(Calendar.HOUR_OF_DAY),
                                                cal.get(Calendar.MINUTE),
                                                true
                                            )
                                            timePicker.show()
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    )
                                    datePicker.show()
                                }
                        ) {
                            OutlinedTextField(
                                value = state.current.dateTime,
                                onValueChange = { /* sin escritura manual */ },
                                label = { Text("Fecha y hora") },
                                enabled = false,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Toca para elegir fecha y hora") }
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSave()
                            showEditor = false
                        }
                    ) {
                        Text("Guardar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditor = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}
