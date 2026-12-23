package com.example.ui.calls

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.webrtc.WebRtcCallManager
import com.example.data.model.CallRecord
import com.example.data.model.CallType
import com.example.ui.UiState
import com.example.ui.components.PremiumEmptyState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalAatifExtras
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import kotlin.math.sin

@Composable
fun CallsTabScreen(
    currentUserId: String,
    callsState: UiState<List<CallRecord>>,
    turnConfigured: Boolean,
    onStartCallFromHistory: (targetUid: String, targetName: String, CallType) -> Unit,
    onOpenNewChat: () -> Unit
) {
    val extras = LocalAatifExtras.current
    Column(modifier = Modifier.fillMaxSize()) {
        if (!turnConfigured) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extras.goldAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    "WebRTC uses Google STUN servers. Add your TURN credentials in Settings for reliable calling across strict cellular NATs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        when (callsState) {
            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> PremiumEmptyState(Icons.Default.Call, "Unable to load calls", callsState.message)
            is UiState.Success -> {
                if (callsState.data.isEmpty()) {
                    PremiumEmptyState(
                        icon = Icons.Default.Call,
                        title = "No call history yet",
                        subtitle = "Place real internet HD voice or video calls using WebRTC from any private chat.",
                        primaryLabel = "Find Someone by @username",
                        onPrimaryClick = onOpenNewChat
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(callsState.data, key = { it.id }) { rec ->
                            val outgoing = rec.callerId == currentUserId
                            val otherUid = if (outgoing) rec.calleeId else rec.callerId
                            val otherName = if (outgoing) rec.calleeName else rec.callerName
                            val isVideo = rec.callType == CallType.VIDEO.name
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extras.cardStroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    UserAvatar(otherName, "", 46.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(otherName, style = MaterialTheme.typography.titleMedium)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(
                                                if (outgoing) Icons.Default.CallMade else Icons.Default.CallReceived,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "${rec.state} · ${formatDuration(rec.durationSeconds)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onStartCallFromHistory(otherUid, otherName, CallType.VOICE) }) {
                                        Icon(Icons.Default.Call, contentDescription = "Voice call $otherName", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onStartCallFromHistory(otherUid, otherName, CallType.VIDEO) }) {
                                        Icon(Icons.Default.Videocam, contentDescription = "Video call $otherName", tint = extras.softCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    call: CallRecord,
    currentUserId: String,
    durationSeconds: Long,
    webRtcManager: WebRtcCallManager,
    onHangUp: () -> Unit
) {
    val isVideo = call.callType == CallType.VIDEO.name
    val peerName = if (call.callerId == currentUserId) call.calleeName else call.callerName
    val connectionState by webRtcManager.connectionState.collectAsStateWithLifecycle()
    val isMuted by webRtcManager.isMuted.collectAsStateWithLifecycle()
    val isSpeaker by webRtcManager.isSpeakerOn.collectAsStateWithLifecycle()
    val isCameraOn by webRtcManager.isCameraEnabled.collectAsStateWithLifecycle()
    val localVideo by webRtcManager.localVideoTrackFlow.collectAsStateWithLifecycle()
    val remoteVideo by webRtcManager.remoteVideoTrackFlow.collectAsStateWithLifecycle()
    val extras = LocalAatifExtras.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF040914), Color(0xFF081A2A), Color(0xFF040914))))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isVideo && remoteVideo != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(webRtcManager.eglBase.eglBaseContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        remoteVideo?.addSink(this)
                    }
                },
                onRelease = { renderer ->
                    remoteVideo?.removeSink(renderer)
                    renderer.release()
                }
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                UserAvatar(peerName, "", size = 128.dp, online = true)
                Spacer(Modifier.height(22.dp))
                Text(peerName, style = MaterialTheme.typography.headlineLarge, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    "$connectionState · ${formatDuration(durationSeconds)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = extras.softCyan
                )
                Spacer(Modifier.height(28.dp))
                AnimatedVoiceWaveform(color = MaterialTheme.colorScheme.primary)
                if (isVideo) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Waiting for peer video stream via WebRTC ICE/SDP…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Local video preview PiP
        if (isVideo && localVideo != null && isCameraOn) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(width = 104.dp, height = 148.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(webRtcManager.eglBase.eglBaseContext, null)
                            setMirror(true)
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            localVideo?.addSink(this)
                        }
                    },
                    onRelease = { renderer ->
                        localVideo?.removeSink(renderer)
                        renderer.release()
                    }
                )
            }
        }

        // Bottom Controls
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0A1424).copy(alpha = 0.88f),
            border = BorderStroke(1.dp, extras.cardStroke),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(20.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlCircle(
                    active = isMuted,
                    icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    desc = "Mute microphone",
                    onClick = { webRtcManager.toggleMute() }
                )
                CallControlCircle(
                    active = isSpeaker,
                    icon = Icons.Default.VolumeUp,
                    desc = "Toggle speaker",
                    onClick = { webRtcManager.setSpeakerphone(!isSpeaker) }
                )
                if (isVideo) {
                    CallControlCircle(
                        active = !isCameraOn,
                        icon = if (isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        desc = "Toggle camera",
                        onClick = { webRtcManager.toggleCamera() }
                    )
                    CallControlCircle(
                        active = false,
                        icon = Icons.Default.Cameraswitch,
                        desc = "Switch camera",
                        onClick = { webRtcManager.switchCamera() }
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp)) {
                    IconButton(onClick = onHangUp, modifier = Modifier.testTag("end_call_button")) {
                        Icon(Icons.Default.CallEnd, contentDescription = "End call", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingCallBanner(
    call: CallRecord,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0A1F30),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(call.callerName, "", 48.dp, online = true)
            Column(modifier = Modifier.weight(1f)) {
                Text(call.callerName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text("Incoming ${call.callType.lowercase()} call…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Button(onClick = onReject, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), shape = CircleShape, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.CallEnd, contentDescription = "Reject")
            }
            Button(onClick = onAccept, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary), shape = CircleShape, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color(0xFF041016))
            }
        }
    }
}

@Composable
private fun CallControlCircle(active: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
        modifier = Modifier.size(50.dp)
    ) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = desc, tint = if (active) Color(0xFF041016) else Color.White)
        }
    }
}

@Composable
private fun AnimatedVoiceWaveform(color: Color) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "wavePhase"
    )
    Canvas(modifier = Modifier.fillMaxWidth(0.75f).height(52.dp)) {
        val count = 24
        val step = size.width / count
        for (i in 0 until count) {
            val amp = ((sin(phase + i * 0.55f) + 1f) * 0.5f) * (size.height * 0.72f) + 8f
            val x = i * step + step / 2f
            drawLine(
                color = color.copy(alpha = 0.45f + (amp / size.height) * 0.5f),
                start = Offset(x, size.height / 2f - amp / 2f),
                end = Offset(x, size.height / 2f + amp / 2f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun formatDuration(sec: Long): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}
