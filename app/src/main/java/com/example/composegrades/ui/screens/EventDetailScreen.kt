@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.composegrades.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import kotlin.math.roundToInt

@Composable
fun EventDetailScreen(
    state: EventDetailState,
    onBack: () -> Unit,
    onToggleRsvp: () -> Unit,
    onCommentChange: (String) -> Unit,
    onRatingChange: (Int) -> Unit,
    onSendComment: () -> Unit
) {
    val event = state.event
    val context = LocalContext.current

    if (event == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Detalle del evento") },
                    navigationIcon = {
                        TextButton(onClick = onBack) { Text("< Volver") }
                    }
                )
            }
        ) { pad ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(event.title) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("< Volver") }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val text =
                                "Te invito al evento \"${event.title}\" en ${event.location} el ${event.dateTime}."
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    intent,
                                    "Compartir evento"
                                )
                            )
                        }
                    ) {
                        Text("Compartir")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(event.description.ifBlank { "Sin descripción" })
            Text("Lugar: ${event.location}")
            Text("Fecha y hora: ${event.dateTime}")

            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error)
            }

            Divider()

            Text(
                "Asistencia",
                style = MaterialTheme.typography.titleMedium
            )
            Text("Personas que asistirán: ${state.attendeesCount}")

            Button(
                onClick = onToggleRsvp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (state.isGoing) "Cancelar asistencia"
                    else "Confirmar asistencia"
                )
            }

            Divider()

            Text(
                "Comentarios y calificación",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Calificación promedio: " +
                    if (state.avgRating > 0) "%.1f".format(state.avgRating)
                    else "Sin calificaciones"
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.comments) { c ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "⭐".repeat(c.rating.coerceIn(1, 5)),
                                fontWeight = FontWeight.Bold
                            )
                            Text(c.text)
                        }
                    }
                }
            }

            ElevatedCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Tu calificación:")
                    Slider(
                        value = state.newRating.toFloat(),
                        onValueChange = { v -> onRatingChange(v.roundToInt()) },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                    Text("Valor: ${state.newRating} ⭐")

                    OutlinedTextField(
                        value = state.newComment,
                        onValueChange = onCommentChange,
                        label = { Text("Escribe un comentario") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = onSendComment,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enviar comentario")
                    }
                }
            }
        }
    }
}
