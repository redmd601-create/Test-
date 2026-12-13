package com.example.ui.components

import android.view.Choreographer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberStar
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite
import kotlin.math.roundToInt

data class PerfSnapshot(
    val liveFps: Int = 60,
    val minFps5s: Int = 60,
    val longTaskCount: Int = 0,
    val maxFrameMs: Int = 0,
    val heapUsedMb: Int = 0,
    val heapMaxMb: Int = 0
)

data class PerfStepResult(
    val actionName: String,
    val minFps: Int,
    val avgFps: Int,
    val maxFrameMs: Int,
    val longTaskCount: Int
)

/**
 * Pure, unit-testable FPS & frame-stall accumulator.
 * Updates live FPS every 500ms, tracks sliding 5-second min FPS, and counts >100ms stalls.
 */
class PerfMetricsTracker {
    private data class FpsSample(val timestampNs: Long, val fps: Int)

    private val recentSamples = ArrayDeque<FpsSample>()
    private var windowFrames = 0
    private var windowStartNs = 0L
    private var prevFrameNs = 0L

    var liveFps: Int = 60
        private set
    var minFps5s: Int = 60
        private set
    var longTaskCount: Int = 0
        private set
    var maxFrameMs: Int = 0
        private set

    fun onFrame(frameTimeNanos: Long, onSnapshotUpdated: (() -> Unit)? = null) {
        if (prevFrameNs > 0L) {
            val deltaMs = (frameTimeNanos - prevFrameNs) / 1_000_000f
            recordFrameDeltaMs(deltaMs)
        }
        prevFrameNs = frameTimeNanos

        if (windowStartNs == 0L) {
            windowStartNs = frameTimeNanos
        }
        windowFrames++
        val elapsedNs = frameTimeNanos - windowStartNs
        if (elapsedNs >= 500_000_000L) {
            val fps = computeFps(windowFrames, elapsedNs)
            liveFps = fps
            recentSamples.addLast(FpsSample(frameTimeNanos, fps))
            val cutoffNs = frameTimeNanos - 5_000_000_000L
            while (recentSamples.isNotEmpty() && recentSamples.first().timestampNs < cutoffNs) {
                recentSamples.removeFirst()
            }
            minFps5s = recentSamples.minOfOrNull { it.fps } ?: fps
            windowFrames = 0
            windowStartNs = frameTimeNanos
            onSnapshotUpdated?.invoke()
        }
    }

    fun recordFrameDeltaMs(deltaMs: Float) {
        if (deltaMs <= 0f) return
        val rounded = deltaMs.roundToInt()
        if (rounded > maxFrameMs) {
            maxFrameMs = rounded
        }
        if (deltaMs > 100f) {
            longTaskCount++
        }
    }

    fun resetSessionCounters() {
        longTaskCount = 0
        maxFrameMs = 0
    }

    companion object {
        fun computeFps(frameCount: Int, elapsedNs: Long): Int {
            if (frameCount <= 0 || elapsedNs <= 0L) return 0
            return ((frameCount * 1_000_000_000L) / elapsedNs).toInt().coerceIn(0, 144)
        }

        fun readJvmHeapMb(): Pair<Int, Int> {
            val rt = Runtime.getRuntime()
            val used = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(0)
            val max = (rt.maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(1)
            return used to max
        }
    }
}

@Composable
fun DeveloperPerfOverlay(
    currentScreenName: String,
    screenRenderCount: Int,
    isPerfCheckRunning: Boolean,
    perfCheckStepLabel: String?,
    runPerfCheckLabel: String,
    onRunPerfCheck: () -> Unit,
    onClose: () -> Unit,
    onLiveSample: ((PerfSnapshot) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tracker = remember { PerfMetricsTracker() }
    var snapshot by remember {
        val (used, max) = PerfMetricsTracker.readJvmHeapMb()
        mutableStateOf(PerfSnapshot(heapUsedMb = used, heapMaxMb = max))
    }

    DisposableEffect(Unit) {
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                tracker.onFrame(frameTimeNanos) {
                    val (used, max) = PerfMetricsTracker.readJvmHeapMb()
                    val next = PerfSnapshot(
                        liveFps = tracker.liveFps,
                        minFps5s = tracker.minFps5s,
                        longTaskCount = tracker.longTaskCount,
                        maxFrameMs = tracker.maxFrameMs,
                        heapUsedMb = used,
                        heapMaxMb = max
                    )
                    snapshot = next
                    onLiveSample?.invoke(next)
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(callback)
        onDispose {
            Choreographer.getInstance().removeFrameCallback(callback)
        }
    }

    var offsetX by remember { mutableIntStateOf(0) }
    var offsetY by remember { mutableIntStateOf(0) }
    var hudWidthPx by remember { mutableIntStateOf(0) }

    val fpsColor = when {
        snapshot.liveFps >= 50 -> EmeraldSuccess
        snapshot.liveFps >= 32 -> AmberStar
        else -> CrimsonError
    }
    val minFpsColor = when {
        snapshot.minFps5s >= 45 -> EmeraldSuccess
        snapshot.minFps5s >= 28 -> AmberStar
        else -> CrimsonError
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.75f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .onSizeChanged { hudWidthPx = it.width }
            .offset { IntOffset(offsetX, offsetY) }
            .pointerInput(hudWidthPx) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x.roundToInt()).coerceIn(-900, 900)
                    offsetY = (offsetY + dragAmount.y.roundToInt()).coerceIn(-900, 1400)
                }
            }
            .testTag("developer_perf_hud")
    ) {
        Column(
            modifier = Modifier
                .width(196.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${snapshot.liveFps} FPS",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = fpsColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "min ${snapshot.minFps5s}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = minFpsColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Hide FPS HUD",
                    tint = LavenderMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onClose)
                )
            }

            Text(
                text = "Screen: $currentScreenName ($screenRenderCount)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = StarlightWhite,
                maxLines = 1
            )
            Text(
                text = "Stalls>100ms: ${snapshot.longTaskCount} | max ${snapshot.maxFrameMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (snapshot.longTaskCount > 0) AmberStar else LavenderMuted
            )
            Text(
                text = "RAM: ${snapshot.heapUsedMb}/${snapshot.heapMaxMb} MB",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SakuraPink
            )

            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (isPerfCheckRunning) Modifier.background(GalaxySurfaceVariant)
                        else Modifier.background(BrandGradientBrush)
                    )
                    .clickable(enabled = !isPerfCheckRunning, onClick = onRunPerfCheck)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("hud_run_perf_check"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = StarlightWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = perfCheckStepLabel ?: runPerfCheckLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = StarlightWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PerfCheckReportDialog(
    title: String,
    results: List<PerfStepResult>,
    closeLabel: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GalaxySurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Speed, contentDescription = null, tint = NeonMagenta)
                Spacer(Modifier.width(8.dp))
                Text(title, color = StarlightWhite, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (results.isEmpty()) {
                    Text(
                        text = "No samples recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LavenderMuted
                    )
                } else {
                    val overallMin = results.minOf { it.minFps }
                    val totalStalls = results.sumOf { it.longTaskCount }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MidnightBg.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (overallMin >= 45) EmeraldSuccess else AmberStar)
                    ) {
                        Text(
                            text = "Overall min: $overallMin FPS • >100ms stalls: $totalStalls",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (overallMin >= 45) EmeraldSuccess else AmberStar,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    results.forEachIndexed { index, step ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = step.actionName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StarlightWhite
                                )
                                Text(
                                    text = "avg ${step.avgFps} / min ${step.minFps} FPS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (step.minFps >= 45) EmeraldSuccess else if (step.minFps >= 30) AmberStar else CrimsonError,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Max frame: ${step.maxFrameMs}ms • Stalls >100ms: ${step.longTaskCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LavenderMuted
                            )
                            if (index < results.lastIndex) {
                                HorizontalDivider(
                                    color = GalaxyBorder.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(closeLabel, color = NeonMagenta)
            }
        }
    )
}
