package com.stenodrop.android.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Native Compose re-interpretation of the brand mark used on the marketing
 * site (audio-transcribe/docs/index.html, `.story` figure): a speaking
 * profile on the left, an arrow, and a spiral notepad being written on the
 * right, with a pencil resting mid-line. Drawn entirely with Canvas/Path —
 * no SVG, no raster assets — so it can animate natively.
 *
 * Coordinate space mirrors the source SVG's `viewBox="0 0 900 250"` so the
 * path data below is a straight port of the original artwork, just scaled
 * to fill the composable's width at render time.
 *
 * @param animate When false (or when the system's "remove animations"
 * accessibility setting is on), renders a single settled frame instead of
 * looping — the notepad shows all lines already written, no motion.
 */
@Composable
fun SetupIllustration(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val red = MaterialTheme.colorScheme.error
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val sheet = MaterialTheme.colorScheme.surface

    val reduceMotion = reduceMotionEnabled()
    val shouldAnimate = animate && !reduceMotion

    // Single driving phase, 0..1, looping. Everything else derives from it
    // so the whole scene resets and restarts together.
    val phase = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "setup-illustration")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        ).value
    } else {
        1f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(900f / 250f),
    ) {
        val scale = size.width / 900f
        val ox = 0f
        val oy = (size.height - 250f * scale) / 2f

        fun p(x: Float, y: Float) = Offset(ox + x * scale, oy + y * scale)

        // --- Speaking profile silhouette (same shape as the launcher icon mark) ---
        val faceOrigin = Offset(28f, 14f)
        val faceScale = 1.72f
        fun facePt(x: Float, y: Float) = p(faceOrigin.x + x * faceScale, faceOrigin.y + y * faceScale)

        val facePath = Path().apply {
            moveTo(facePt(8f, 122f).x, facePt(8f, 122f).y)
            cubicTo(
                facePt(10f, 103f).x, facePt(10f, 103f).y,
                facePt(24f, 95f).x, facePt(24f, 95f).y,
                facePt(35f, 91.5f).x, facePt(35f, 91.5f).y,
            )
            cubicTo(
                facePt(37.5f, 90.6f).x, facePt(37.5f, 90.6f).y,
                facePt(38.5f, 88.5f).x, facePt(38.5f, 88.5f).y,
                facePt(38.5f, 85f).x, facePt(38.5f, 85f).y,
            )
            cubicTo(
                facePt(31f, 79f).x, facePt(31f, 79f).y,
                facePt(25.5f, 69f).x, facePt(25.5f, 69f).y,
                facePt(25f, 57f).x, facePt(25f, 57f).y,
            )
            cubicTo(
                facePt(24.3f, 37f).x, facePt(24.3f, 37f).y,
                facePt(35f, 19.5f).x, facePt(35f, 19.5f).y,
                facePt(52f, 18.2f).x, facePt(52f, 18.2f).y,
            )
            cubicTo(
                facePt(61.5f, 17.6f).x, facePt(61.5f, 17.6f).y,
                facePt(69.8f, 23.2f).x, facePt(69.8f, 23.2f).y,
                facePt(71.8f, 31f).x, facePt(71.8f, 31f).y,
            )
            cubicTo(
                facePt(72.7f, 34.6f).x, facePt(72.7f, 34.6f).y,
                facePt(72.5f, 37.6f).x, facePt(72.5f, 37.6f).y,
                facePt(71.6f, 40f).x, facePt(71.6f, 40f).y,
            )
            lineTo(facePt(78f, 48.8f).x, facePt(78f, 48.8f).y)
            cubicTo(
                facePt(79f, 50.4f).x, facePt(79f, 50.4f).y,
                facePt(78.2f, 51.8f).x, facePt(78.2f, 51.8f).y,
                facePt(76.2f, 52f).x, facePt(76.2f, 52f).y,
            )
            lineTo(facePt(70.9f, 52.5f).x, facePt(70.9f, 52.5f).y)
            cubicTo(
                facePt(70.4f, 54f).x, facePt(70.4f, 54f).y,
                facePt(71f, 54.8f).x, facePt(71f, 54.8f).y,
                facePt(73f, 55.4f).x, facePt(73f, 55.4f).y,
            )
            lineTo(facePt(74.6f, 56.6f).x, facePt(74.6f, 56.6f).y)
            lineTo(facePt(64.8f, 59.6f).x, facePt(64.8f, 59.6f).y)
            lineTo(facePt(72.6f, 63f).x, facePt(72.6f, 63f).y)
            cubicTo(
                facePt(72.6f, 64.9f).x, facePt(72.6f, 64.9f).y,
                facePt(71.3f, 66.2f).x, facePt(71.3f, 66.2f).y,
                facePt(69f, 66.8f).x, facePt(69f, 66.8f).y,
            )
            cubicTo(
                facePt(69.6f, 69.8f).x, facePt(69.6f, 69.8f).y,
                facePt(68f, 72.9f).x, facePt(68f, 72.9f).y,
                facePt(64.4f, 74.9f).x, facePt(64.4f, 74.9f).y,
            )
            cubicTo(
                facePt(62.2f, 76.1f).x, facePt(62.2f, 76.1f).y,
                facePt(60f, 77.8f).x, facePt(60f, 77.8f).y,
                facePt(57.9f, 79.1f).x, facePt(57.9f, 79.1f).y,
            )
            cubicTo(
                facePt(56.3f, 83.6f).x, facePt(56.3f, 83.6f).y,
                facePt(56f, 87.6f).x, facePt(56f, 87.6f).y,
                facePt(56.5f, 91.5f).x, facePt(56.5f, 91.5f).y,
            )
            cubicTo(
                facePt(70f, 95.5f).x, facePt(70f, 95.5f).y,
                facePt(78.6f, 104f).x, facePt(78.6f, 104f).y,
                facePt(80.5f, 122f).x, facePt(80.5f, 122f).y,
            )
            close()
        }
        drawPath(facePath, color = ink)

        // Speech rays pulse outward one after another, then the whole group
        // resets. Each ray gets a stagger window within the loop.
        val rays = listOf(
            Offset(86f, 50f) to Offset(97f, 43f),
            Offset(88f, 60.5f) to Offset(103f, 60.5f),
            Offset(86f, 71f) to Offset(97f, 78f),
        )
        val rayStrokeWidth = 4f * faceScale * scale
        rays.forEachIndexed { index, (start, end) ->
            // Stagger: each ray's own 0..1 pulse cycle occupies a slice of
            // the shared phase, then holds invisible until the loop repeats.
            val windowStart = index * 0.12f
            val windowEnd = windowStart + 0.28f
            val local = ((phase - windowStart) / (windowEnd - windowStart)).coerceIn(0f, 1f)
            // Pulse in, then fade — triangular envelope peaking mid-window.
            val envelope = if (local <= 0f || local >= 1f) {
                0f
            } else {
                (kotlin.math.sin(local * kotlin.math.PI)).toFloat()
            }
            val alpha = 0.25f + 0.75f * envelope
            val extend = 0.15f * envelope
            val s = facePt(start.x, start.y)
            val e = facePt(end.x, end.y)
            val dx = (e.x - s.x) * extend
            val dy = (e.y - s.y) * extend
            drawLine(
                color = red.copy(alpha = alpha),
                start = s,
                end = Offset(e.x + dx, e.y + dy),
                strokeWidth = rayStrokeWidth,
                cap = StrokeCap.Round,
            )
        }

        // --- Hand-drawn arrow ---
        val arrowShaft = Path().apply {
            val a = p(250f, 128f)
            val b1 = p(300f, 100f)
            val b2 = p(350f, 160f)
            val c = p(408f, 122f)
            moveTo(a.x, a.y)
            cubicTo(b1.x, b1.y, b2.x, b2.y, c.x, c.y)
        }
        drawPath(
            arrowShaft,
            color = dim,
            style = Stroke(width = 5f * scale, cap = StrokeCap.Round),
        )
        val arrowHead = Path().apply {
            val a = p(394f, 112f)
            val b = p(410f, 121f)
            val c = p(392f, 132f)
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
        }
        drawPath(
            arrowHead,
            color = dim,
            style = Stroke(width = 5f * scale, cap = StrokeCap.Round),
        )

        // --- Spiral notepad ---
        val notepadRect = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = p(470f, 26f).x,
                    top = p(470f, 26f).y,
                    right = p(710f, 226f).x,
                    bottom = p(710f, 226f).y,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f * scale, 16f * scale),
                ),
            )
        }
        drawPath(notepadRect, color = sheet)
        drawPath(notepadRect, color = ink, style = Stroke(width = 9f * scale))

        val spiralYs = listOf(52f, 92f, 132f, 172f, 205f)
        spiralYs.forEach { y ->
            drawCircle(
                color = ink,
                radius = 15f * scale,
                center = p(470f, y),
                style = Stroke(width = 7f * scale),
            )
        }

        // Notepad lines "write" one at a time, then the whole page resets.
        // Three ink lines + one red mid-write line, each getting its own
        // slice of the loop to draw from 0% to 100% length.
        val inkLineDefs = listOf(
            Triple(Offset(512f, 68f), listOf(Offset(550f, 61f), Offset(600f, 66f)), Offset(668f, 61f)),
            Triple(Offset(512f, 106f), listOf(Offset(545f, 100f), Offset(610f, 106f)), Offset(660f, 100f)),
            Triple(Offset(512f, 144f), listOf(Offset(550f, 138f), Offset(600f, 143f)), Offset(656f, 138f)),
        )
        val lineStrokeWidth = 8f * scale

        fun drawWritingLine(start: Offset, mid: List<Offset>, end: Offset, color: Color, reveal: Float) {
            if (reveal <= 0f) return
            val path = Path().apply {
                val s = p(start.x, start.y)
                val m0 = p(mid[0].x, mid[0].y)
                val m1 = p(mid[1].x, mid[1].y)
                val e = p(end.x, end.y)
                moveTo(s.x, s.y)
                cubicTo(m0.x, m0.y, m1.x, m1.y, e.x, e.y)
            }
            if (reveal >= 1f) {
                drawPath(path, color = color, style = Stroke(width = lineStrokeWidth, cap = StrokeCap.Round))
                return
            }
            val measure = PathMeasure()
            measure.setPath(path, false)
            val length = measure.length
            val partial = Path()
            measure.getSegment(0f, length * reveal, partial, true)
            drawPath(partial, color = color, style = Stroke(width = lineStrokeWidth, cap = StrokeCap.Round))
        }

        // Loop layout: 4 lines each get a window, red line's window lines
        // up with the pencil's bob.
        val lineWindows = listOf(0.00f to 0.16f, 0.16f to 0.32f, 0.32f to 0.48f, 0.48f to 0.68f)

        inkLineDefs.forEachIndexed { index, (start, mid, end) ->
            val (ws, we) = lineWindows[index]
            val reveal = if (phase <= ws) {
                0f
            } else {
                ((phase - ws) / (we - ws)).coerceIn(0f, 1f)
            }
            drawWritingLine(start, mid, end, ink, if (phase >= we) 1f else reveal)
        }

        val redStart = Offset(512f, 180f)
        val redMid = listOf(Offset(535f, 175f), Offset(555f, 179f))
        val redEnd = Offset(580f, 176f)
        val (redWs, redWe) = lineWindows[3]
        val redReveal = if (phase < redWs) {
            0f
        } else {
            ((phase - redWs) / (redWe - redWs)).coerceIn(0f, 1f)
        }
        drawWritingLine(redStart, redMid, redEnd, red, redReveal)

        // --- Pencil, mid-write on the red line, with a small write-bob ---
        // Bobs gently while the red line is actively being drawn, settles
        // once that window closes.
        val pencilActive = phase in redWs..redWe
        val bobPhase = if (pencilActive && (redWe - redWs) > 0f) {
            ((phase - redWs) / (redWe - redWs)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val bob = if (shouldAnimate && pencilActive) {
            (kotlin.math.sin(bobPhase * kotlin.math.PI * 4).toFloat()) * 2.2f
        } else {
            0f
        }

        withTransform({
            val pivot = p(640f, 240f)
            rotate(degrees = -48f, pivot = pivot)
            translate(left = 0f, top = bob * scale)
        }) {
            val bodyRect = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = p(600f, 222f).x,
                        top = p(600f, 222f).y,
                        right = p(718f, 252f).x,
                        bottom = p(718f, 252f).y,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f * scale, 6f * scale),
                    ),
                )
            }
            drawPath(bodyRect, color = sheet)
            drawPath(bodyRect, color = ink, style = Stroke(width = 7f * scale))

            val tipPath = Path().apply {
                val a = p(600f, 226f)
                val b = p(566f, 237f)
                val c = p(600f, 248f)
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(c.x, c.y)
                close()
            }
            drawPath(tipPath, color = sheet)
            drawPath(tipPath, color = ink, style = Stroke(width = 7f * scale))

            val leadPath = Path().apply {
                val a = p(574f, 234.5f)
                val b = p(566f, 237f)
                val c = p(568.5f, 245f)
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(c.x, c.y)
                close()
            }
            drawPath(leadPath, color = red, style = Stroke(width = 3f * scale))
            drawPath(leadPath, color = red)
        }
    }
}

/**
 * Whether the system's "remove animations" accessibility toggle is on.
 *
 * The Compose BOM this app targets (2024.06.00 / Compose UI 1.6.x) predates
 * `LocalAccessibilityManager.isReduceMotionEnabled`, which only landed in
 * later Compose versions. The version-independent equivalent — and what
 * that newer API is backed by under the hood — is the animator duration
 * scale from Settings.Global, which exists on every API level this app
 * supports (minSdk 26) and is what Android's system-wide "Remove
 * animations" developer/accessibility setting actually controls.
 */
@Composable
private fun reduceMotionEnabled(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    }
}
