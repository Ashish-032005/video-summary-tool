package com.smartvideo.summarization.presentation.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.smartvideo.summarization.domain.usecase.UnknownFaceInfo
import java.io.File

/**
 * Two-step dialog:
 *  - Yes/No: "Unknown face detected. Register this person?"
 *  - If Yes: ask for name and save.
 */
@Composable
fun UnknownFaceDialog(
    info: UnknownFaceInfo,
    onDismiss: () -> Unit,
    onRegister: (name: String, embedding: FloatArray) -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (step == 0) "Unknown face detected" else "Register person") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(
                    model = File(info.faceThumbnailPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(12.dp))
                if (step == 0) {
                    Text("Register this person?")
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Person name") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            if (step == 0) {
                TextButton(onClick = { step = 1 }) { Text("YES") }
            } else {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onRegister(name.trim(), info.embedding)
                            onDismiss()
                        }
                    }
                ) { Text("SAVE") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (step == 0) "NO" else "CANCEL") }
        }
    )
}
