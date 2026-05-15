package com.smartvideo.summarization.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smartvideo.summarization.presentation.viewmodel.MainViewModel

/**
 * Manage Face Database screen. Lists all registered persons, each row shows
 * the name and a delete (cross) icon that removes the embedding + person row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceDbScreen(viewModel: MainViewModel, navController: NavController) {
    val state by viewModel.faceDb.collectAsState()
    var confirmDeleteId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Face Database (${state.people.size})") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            if (state.people.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No people registered yet.\nUnknown faces detected by the pipeline will prompt you to register them.",
                        color = Color.Gray
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.people, key = { it.id }) { person ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    person.name,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            supportingContent = {
                                Text(
                                    "Registered ${java.text.SimpleDateFormat(
                                        "yyyy-MM-dd HH:mm",
                                        java.util.Locale.getDefault()
                                    ).format(java.util.Date(person.createdAt))}",
                                    color = Color.Gray
                                )
                            },
                            trailingContent = {
                                IconButton(onClick = { confirmDeleteId = person.id }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        )
                        Divider()
                    }
                }
            }
        }
    }

    confirmDeleteId?.let { id ->
        val person = state.people.firstOrNull { it.id == id }
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text("Remove person?") },
            text = { Text("This will delete ${person?.name ?: "this person"} and their face embedding.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onDeletePerson(id)
                    confirmDeleteId = null
                }) { Text("DELETE", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteId = null }) { Text("CANCEL") }
            }
        )
    }
}
