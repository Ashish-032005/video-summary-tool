package com.smartvideo.summarization.data.mqtt

import com.smartvideo.summarization.utils.AppConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/** Status of the MQTT connection — surfaced to UI. */
enum class MqttStatus { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, ERROR }

/** Incoming MQTT payload (we don't try to decode here — the pipeline does it). */
data class IncomingMqttMessage(val topic: String, val payload: ByteArray)

/**
 * MQTT Manager.
 *
 *  - Uses the *plain* Paho v3 client (no Android Service).
 *  - Auto-reconnect with capped exponential backoff.
 *  - Background-safe: all blocking client calls run on Dispatchers.IO.
 *  - Exposes state and incoming messages as cold-stream-friendly flows.
 */
@Singleton
class MqttManager @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(MqttStatus.DISCONNECTED)
    val status: StateFlow<MqttStatus> = _status.asStateFlow()

    private val _incoming = MutableSharedFlow<IncomingMqttMessage>(
        extraBufferCapacity = 64
    )
    val incoming: SharedFlow<IncomingMqttMessage> = _incoming.asSharedFlow()

    @Volatile private var client: MqttClient? = null
    @Volatile private var manualDisconnect = false

    private val brokerUri: String
        get() = "${AppConstants.MQTT_PROTOCOL}://${AppConstants.MQTT_BROKER_HOST}:${AppConstants.MQTT_BROKER_PORT}"

    /** Connect (or reconnect) to broker. Safe to call multiple times. */
    fun connect() {
        if (AppConstants.MQTT_BROKER_HOST.isBlank()) {
            Timber.w("MQTT broker host is blank — skipping connect")
            _status.value = MqttStatus.ERROR
            return
        }
        manualDisconnect = false
        if (_status.value == MqttStatus.CONNECTED || _status.value == MqttStatus.CONNECTING) return
        scope.launch { doConnect() }
    }

    private suspend fun doConnect() {
        _status.value = MqttStatus.CONNECTING
        try {
            val clientId = AppConstants.MQTT_CLIENT_ID_PREFIX + UUID.randomUUID().toString().take(8)
            val c = MqttClient(brokerUri, clientId, MemoryPersistence())
            c.setCallback(callback)
            val options = MqttConnectOptions().apply {
                isCleanSession = true
                isAutomaticReconnect = true
                keepAliveInterval = AppConstants.MQTT_KEEPALIVE_SECONDS
                connectionTimeout = 15
                if (AppConstants.MQTT_USERNAME.isNotBlank()) {
                    userName = AppConstants.MQTT_USERNAME
                    password = AppConstants.MQTT_PASSWORD.toCharArray()
                }
            }
            c.connect(options)
            client = c
            _status.value = MqttStatus.CONNECTED
            Timber.i("MQTT connected to $brokerUri")
            subscribeToFrames()
        } catch (t: Throwable) {
            Timber.e(t, "MQTT connect failed")
            _status.value = MqttStatus.ERROR
            scheduleReconnect()
        }
    }

    private val callback = object : MqttCallbackExtended {
        override fun connectComplete(reconnect: Boolean, serverURI: String?) {
            _status.value = MqttStatus.CONNECTED
            Timber.i("MQTT connectComplete (reconnect=$reconnect)")
            // Re-subscribe on reconnect.
            subscribeToFrames()
        }

        override fun connectionLost(cause: Throwable?) {
            Timber.w(cause, "MQTT connection lost")
            _status.value = if (manualDisconnect) MqttStatus.DISCONNECTED else MqttStatus.RECONNECTING
            if (!manualDisconnect) scheduleReconnect()
        }

        override fun messageArrived(topic: String, message: MqttMessage) {
            val payload = message.payload ?: return
            val ok = _incoming.tryEmit(IncomingMqttMessage(topic, payload))
            if (!ok) Timber.w("Dropping MQTT message — buffer full")
        }

        override fun deliveryComplete(token: IMqttDeliveryToken?) { /* no-op */ }
    }

    private fun subscribeToFrames() {
        val topic = AppConstants.MQTT_TOPIC_FRAMES_IN
        if (topic.isBlank()) {
            Timber.w("Frames topic is blank — skipping subscribe")
            return
        }
        try {
            client?.subscribe(topic, AppConstants.MQTT_QOS)
            Timber.i("Subscribed to $topic")
        } catch (t: Throwable) {
            Timber.e(t, "subscribe failed")
        }
    }

    /** Publish a UTF-8 string payload to the summary topic. */
    fun publishSummary(summary: String): Boolean {
        val topic = AppConstants.MQTT_TOPIC_SUMMARY_OUT
        if (topic.isBlank()) {
            Timber.w("Summary topic is blank — cannot publish")
            return false
        }
        return try {
            val msg = MqttMessage(summary.toByteArray(Charsets.UTF_8)).apply {
                qos = AppConstants.MQTT_QOS
                isRetained = false
            }
            client?.publish(topic, msg) ?: run {
                Timber.w("Cannot publish — client not connected")
                return false
            }
            true
        } catch (t: Throwable) {
            Timber.e(t, "publish failed")
            false
        }
    }

    private var reconnectAttempts = 0
    private fun scheduleReconnect() {
        if (manualDisconnect) return
        scope.launch {
            val delayMs = min(
                AppConstants.MQTT_RECONNECT_DELAY_MS * (1L shl reconnectAttempts.coerceAtMost(4)),
                AppConstants.MQTT_MAX_RECONNECT_DELAY_MS
            )
            reconnectAttempts++
            Timber.i("Scheduling MQTT reconnect in ${delayMs}ms (attempt $reconnectAttempts)")
            delay(delayMs)
            try { client?.close() } catch (_: Throwable) {}
            client = null
            doConnect()
        }
    }

    /** Disconnect cleanly. */
    fun disconnect() {
        manualDisconnect = true
        scope.launch {
            try {
                client?.disconnectForcibly(1000, 3000)
                client?.close()
            } catch (t: Throwable) {
                Timber.w(t, "Error during disconnect")
            } finally {
                client = null
                _status.value = MqttStatus.DISCONNECTED
            }
        }
    }
}
