package com.smartvideo.summarization.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartvideo.summarization.data.mqtt.MqttStatus

@Composable
fun MqttStatusIndicator(status: MqttStatus, modifier: Modifier = Modifier) {
    val (color, label) = when (status) {
        MqttStatus.CONNECTED    -> Color(0xFF2E7D32) to "MQTT Connected"
        MqttStatus.CONNECTING   -> Color(0xFFFFA000) to "MQTT Connecting…"
        MqttStatus.RECONNECTING -> Color(0xFFFFA000) to "MQTT Reconnecting…"
        MqttStatus.DISCONNECTED -> Color(0xFFC62828) to "MQTT Disconnected"
        MqttStatus.ERROR        -> Color(0xFFC62828) to "MQTT Error"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Medium)
    }
}
