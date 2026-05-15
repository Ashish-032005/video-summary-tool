package com.smartvideo.summarization.presentation.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.smartvideo.summarization.presentation.ui.components.MqttStatusIndicator
import com.smartvideo.summarization.presentation.viewmodel.MainViewModel
import com.smartvideo.summarization.utils.CameraController

/**
 * Live CameraX preview. Every analyzed frame is pushed into [MainViewModel.onCameraFrame],
 * which enqueues it into the processing pipeline (with the frame-difference filter active).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(viewModel: MainViewModel, navController: NavController) {
    val state by viewModel.home.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember { CameraController() }

    DisposableEffect(Unit) {
        onDispose { controller.stop() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Capture Video") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { inner ->
        Box(modifier = Modifier
            .fillMaxSize()
            .padding(inner)
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { pv ->
                        controller.start(
                            context = ctx,
                            lifecycleOwner = lifecycleOwner,
                            previewView = pv
                        ) { bitmap ->
                            viewModel.onCameraFrame(bitmap)
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Overlay: counters + MQTT status
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xCC000000),
                    contentColor = Color.White
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    MqttStatusIndicator(state.mqttStatus)
                    Spacer(Modifier.height(4.dp))
                    Text("Received: ${state.totalReceived}   Processed: ${state.totalProcessed}")
                }
            }
        }
    }
}
