package com.smartvideo.summarization.presentation.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.smartvideo.summarization.domain.usecase.TimeoutDecision
import com.smartvideo.summarization.domain.usecase.UnknownFaceInfo
import com.smartvideo.summarization.presentation.state.UiEvent
import com.smartvideo.summarization.presentation.ui.components.FrameRow
import com.smartvideo.summarization.presentation.ui.components.MqttStatusIndicator
import com.smartvideo.summarization.presentation.ui.components.UnknownFaceDialog
import com.smartvideo.summarization.presentation.viewmodel.MainViewModel
import kotlinx.coroutines.launch

/**
 * Main screen.
 *
 *  - Row 1: Upload Image / Capture Video / Manage Face Database
 *  - Row 2: MQTT status indicator
 *  - Row 3: Received | Processed counters
 *  - "Processed X / Y" text
 *  - Scrollable frame status list (thumbnail + caption / Processing... / Skipped)
 *  - Generate Daily Summary button
 *  - Summary preview
 *  - Compact Skipped section at the bottom
 */
@Composable
fun HomeScreen(viewModel: MainViewModel, navController: NavController) {
    val state by viewModel.home.collectAsState()
    val snackHost = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Pending UI dialogs.
    val unknownFaceQueue = remember { mutableStateListOf<UnknownFaceInfo>() }
    val timeoutQueue = remember { mutableStateListOf<String>() }

    // Collect one-shot events.
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is UiEvent.UnknownFace -> unknownFaceQueue.add(ev.info)
                is UiEvent.Timeout     -> timeoutQueue.add(ev.jobId)
                is UiEvent.Toast       -> coroutineScope.launch { snackHost.showSnackbar(ev.text) }
            }
        }
    }

    // Gallery picker.
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onImagePicked(it) }
    }

    val listState = rememberLazyListState()
    // Auto-scroll to latest captioned frame.
    LaunchedEffect(state.frames.size) {
        if (state.frames.isNotEmpty()) listState.animateScrollToItem(state.frames.size - 1)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackHost) }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(12.dp)
        ) {
            // ─── Top: 3 buttons ────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { pickImage.launch("image/*") },
                    modifier = Modifier.weight(1f)
                ) { Text("Upload Image", fontSize = 12.sp) }

                Button(
                    onClick = { navController.navigate(Routes.CAMERA) },
                    modifier = Modifier.weight(1f)
                ) { Text("Capture Video", fontSize = 12.sp) }

                Button(
                    onClick = { navController.navigate(Routes.FACE_DB) },
                    modifier = Modifier.weight(1f)
                ) { Text("Face DB", fontSize = 12.sp) }
            }

            Spacer(Modifier.height(12.dp))

            // ─── MQTT status with reconnect ────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MqttStatusIndicator(state.mqttStatus)
                TextButton(onClick = { viewModel.reconnectMqtt() }) { Text("Reconnect") }
            }

            Spacer(Modifier.height(8.dp))

            // ─── Counters ──────────────────────────────────────────────────
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Frames Received", fontSize = 12.sp, color = Color.Gray)
                        Text(
                            "${state.totalReceived}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Frames Processed", fontSize = 12.sp, color = Color.Gray)
                        Text(
                            "${state.totalProcessed}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "Processed ${state.totalProcessed}/${state.totalReceived}",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Divider()

            // ─── Frame list (scrollable, takes remaining space) ────────────
            Box(modifier = Modifier.weight(1f)) {
                if (state.frames.isEmpty()) {
                    Text(
                        "No frames yet — upload an image, capture video, or wait for MQTT.",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        color = Color.Gray
                    )
                } else {
                    LazyColumn(state = listState) {
                        items(state.frames, key = { it.id }) { frame ->
                            FrameRow(frame)
                            Divider()
                        }
                    }
                }
            }

            // ─── Generate summary ──────────────────────────────────────────
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.onGenerateDailySummary() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isGeneratingSummary
            ) {
                if (state.isGeneratingSummary) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Generating...")
                } else {
                    Text("Generate Daily Summary")
                }
            }

            state.summary?.let { summary ->
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("Daily Summary", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(summary)
                    }
                }
            }

            state.errorMessage?.let { err ->
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // ─── Skipped section (compact) ─────────────────────────────────
            if (state.skipped.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Skipped (${state.skipped.size})",
                    fontWeight = FontWeight.Bold
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 100.dp)
                ) {
                    items(state.skipped, key = { it.id }) { s ->
                        Text(
                            "• ${s.reason}",
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }

    // ─── Unknown face dialog (one at a time) ────────────────────────────────
    if (unknownFaceQueue.isNotEmpty()) {
        val current = unknownFaceQueue.first()
        UnknownFaceDialog(
            info = current,
            onDismiss = { unknownFaceQueue.removeAt(0) },
            onRegister = { name, emb ->
                viewModel.onRegisterUnknownFace(name, emb)
            }
        )
    }

    // ─── Timeout dialog ─────────────────────────────────────────────────────
    if (timeoutQueue.isNotEmpty()) {
        val jobId = timeoutQueue.first()
        AlertDialog(
            onDismissRequest = { /* mandatory choice */ },
            title = { Text("This image is taking too long.") },
            text = { Text("Would you like to retry (give it another minute) or skip this frame?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onTimeoutDecision(jobId, TimeoutDecision.RETRY)
                    timeoutQueue.removeAt(0)
                }) { Text("RETRY") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.onTimeoutDecision(jobId, TimeoutDecision.SKIP)
                    timeoutQueue.removeAt(0)
                }) { Text("SKIP") }
            }
        )
    }
}
