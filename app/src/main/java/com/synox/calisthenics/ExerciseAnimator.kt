package com.synox.calisthenics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val NeonGreen = Color(0xFF00E676)
private val NeonCyan = Color(0xFF00E5FF)
private val NeonAmber = Color(0xFFFFAB00)
private val BodyBone = Color(0xFFE2E8F0)
private val BodySecondary = Color(0xFF94A3B8)

@Composable
fun ExerciseKinematicAnimation(
    animType: String,
    isPlaying: Boolean,
    speed: Float = 1f,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, speed, animType) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = (nanos - lastNanos) / 1_000_000_000f
                    phase = (phase + dt * speed * 0.55f) % 1f
                }
                lastNanos = nanos
            }
        }
    }

    // Smooth oscillating wave 0 -> 1 -> 0
    val wave = (1f - cos(phase * 2f * PI.toFloat())) * 0.5f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF111827), Color(0xFF090D16))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val floorY = h * 0.80f

            // Subtle grid & floor mat
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(w * 0.08f, floorY),
                end = Offset(w * 0.92f, floorY),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = NeonGreen.copy(alpha = 0.25f),
                start = Offset(w * 0.16f, floorY + 8f),
                end = Offset(w * 0.84f, floorY + 8f),
                strokeWidth = 2f
            )

            when (animType) {
                "pushup", "diamond_pushup" -> drawPushUp(w, h, floorY, wave, animType == "diamond_pushup")
                "pike_pushup" -> drawPikePushUp(w, h, floorY, wave)
                "tricep_ext" -> drawTricepExt(w, h, floorY, wave)
                "wall_press" -> drawDoorframePress(w, h, floorY, wave)
                "floor_pullup" -> drawFloorPullUp(w, h, floorY, wave)
                "back_widow" -> drawBackWidow(w, h, floorY, wave)
                "ytw_raise", "superman" -> drawSupermanPull(w, h, floorY, wave)
                "leg_curl_bicep" -> drawLegResistedCurl(w, h, floorY, wave)
                "plank", "side_plank" -> drawPlank(w, h, floorY, wave, animType == "side_plank")
                "squat" -> drawSquat(w, h, floorY, wave)
                "lunge" -> drawLunge(w, h, floorY, wave)
                "hamstring_slide", "glute_bridge" -> drawHamstringBridge(w, h, floorY, wave, animType == "hamstring_slide")
                "calf_raise" -> drawCalfRaise(w, h, floorY, wave)
                "leg_raise", "hollow_hold" -> drawLegRaise(w, h, floorY, wave, animType == "hollow_hold")
                "mountain_climber" -> drawMountainClimber(w, h, floorY, phase)
                "bicycle_crunch" -> drawBicycleCrunch(w, h, floorY, phase)
                else -> drawPushUp(w, h, floorY, wave, false)
            }
        }
    }
}

private fun DrawScope.drawLimb(a: Offset, b: Offset, color: Color = BodyBone, stroke: Float = 11f) {
    drawLine(color = color, start = a, end = b, strokeWidth = stroke, cap = StrokeCap.Round)
    drawCircle(color = color, radius = stroke * 0.42f, center = a)
    drawCircle(color = color, radius = stroke * 0.42f, center = b)
}

private fun DrawScope.drawGlow(center: Offset, radius: Float = 26f, color: Color = NeonGreen) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawHead(center: Offset, r: Float = 15f) {
    drawCircle(color = NeonCyan.copy(alpha = 0.25f), radius = r + 4f, center = center)
    drawCircle(color = BodyBone, radius = r, center = center)
}

private fun DrawScope.drawPushUp(w: Float, h: Float, fy: Float, wave: Float, isDiamond: Boolean) {
    val drop = wave * h * 0.20f
    val ankle = Offset(w * 0.20f, fy - 8f)
    val hip = Offset(w * 0.46f, fy - h * 0.22f + drop * 0.55f)
    val shoulder = Offset(w * 0.70f, fy - h * 0.34f + drop)
    val head = Offset(shoulder.x + w * 0.08f, shoulder.y - h * 0.05f)
    val hand = Offset(if (isDiamond) w * 0.68f else w * 0.74f, fy - 4f)
    val elbow = Offset(shoulder.x - w * 0.05f * wave, (shoulder.y + hand.y) * 0.5f + drop * 0.15f)

    drawGlow(shoulder, 34f, if (isDiamond) NeonCyan else NeonGreen)
    drawLimb(ankle, hip, BodySecondary)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(shoulder, elbow, NeonGreen, 11f)
    drawLimb(elbow, hand, NeonGreen, 10f)
    drawHead(head)
}

private fun DrawScope.drawPikePushUp(w: Float, h: Float, fy: Float, wave: Float) {
    val dip = wave * h * 0.19f
    val foot = Offset(w * 0.24f, fy - 5f)
    val hip = Offset(w * 0.48f, fy - h * 0.48f + dip * 0.2f)
    val shoulder = Offset(w * 0.67f, fy - h * 0.28f + dip)
    val hand = Offset(w * 0.72f, fy - 5f)
    val elbow = Offset(shoulder.x - w * 0.06f * wave, (shoulder.y + hand.y) * 0.5f)
    val head = Offset(shoulder.x + w * 0.05f, shoulder.y + h * 0.06f)

    drawGlow(shoulder, 36f, NeonAmber)
    drawLimb(foot, hip, BodySecondary)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(shoulder, elbow, NeonAmber, 11f)
    drawLimb(elbow, hand, NeonAmber, 10f)
    drawHead(head)
}

private fun DrawScope.drawTricepExt(w: Float, h: Float, fy: Float, wave: Float) {
    val ankle = Offset(w * 0.18f, fy - 6f)
    val hip = Offset(w * 0.45f, fy - h * 0.24f + wave * h * 0.08f)
    val shoulder = Offset(w * 0.68f, fy - h * 0.30f + wave * h * 0.13f)
    val hand = Offset(w * 0.78f, fy - 5f)
    val elbow = Offset(w * 0.66f, fy - h * 0.14f + wave * (h * 0.14f - 6f))
    val head = Offset(shoulder.x + w * 0.07f, shoulder.y - h * 0.05f)

    drawGlow(elbow, 32f, NeonCyan)
    drawLimb(ankle, hip, BodySecondary)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(shoulder, elbow, NeonCyan, 11f)
    drawLimb(elbow, hand, NeonCyan, 10f)
    drawHead(head)
}

private fun DrawScope.drawDoorframePress(w: Float, h: Float, fy: Float, wave: Float) {
    // Draw doorframe pillars
    drawLine(Color(0xFF334155), Offset(w * 0.24f, h * 0.10f), Offset(w * 0.24f, fy), 9f)
    drawLine(Color(0xFF334155), Offset(w * 0.76f, h * 0.10f), Offset(w * 0.76f, fy), 9f)

    val cx = w * 0.50f
    val head = Offset(cx, h * 0.23f)
    val neck = Offset(cx, h * 0.31f)
    val hip = Offset(cx, h * 0.54f)
    val lFoot = Offset(cx - w * 0.08f, fy - 4f)
    val rFoot = Offset(cx + w * 0.08f, fy - 4f)
    val lSh = Offset(cx - w * 0.09f, h * 0.33f)
    val rSh = Offset(cx + w * 0.09f, h * 0.33f)
    val lHand = Offset(w * 0.26f, h * 0.52f)
    val rHand = Offset(w * 0.74f, h * 0.52f)

    val pulse = 20f + wave * 18f
    drawGlow(lSh, pulse, NeonAmber)
    drawGlow(rSh, pulse, NeonAmber)
    drawLimb(neck, hip, BodyBone, 14f)
    drawLimb(hip, lFoot, BodySecondary)
    drawLimb(hip, rFoot, BodySecondary)
    drawLimb(lSh, lHand, NeonAmber, 10f)
    drawLimb(rSh, rHand, NeonAmber, 10f)
    drawHead(head)
}

private fun DrawScope.drawFloorPullUp(w: Float, h: Float, fy: Float, wave: Float) {
    val shift = wave * w * 0.16f
    val foot = Offset(w * 0.14f + shift, fy - 8f)
    val hip = Offset(w * 0.38f + shift, fy - 12f)
    val shoulder = Offset(w * 0.58f + shift, fy - 18f)
    val head = Offset(shoulder.x + w * 0.07f, shoulder.y - 10f)
    val hand = Offset(w * 0.80f, fy - 6f)
    val elbow = Offset(shoulder.x + (hand.x - shoulder.x) * 0.45f, fy - 24f - wave * 18f)

    drawGlow(Offset((hip.x + shoulder.x) * 0.5f, shoulder.y), 36f, NeonCyan)
    drawLimb(foot, hip, BodySecondary)
    drawLimb(hip, shoulder, NeonCyan, 13f)
    drawLimb(shoulder, elbow, NeonGreen, 10f)
    drawLimb(elbow, hand, NeonGreen, 10f)
    drawHead(head)
}

private fun DrawScope.drawBackWidow(w: Float, h: Float, fy: Float, wave: Float) {
    val lift = wave * h * 0.16f
    val foot = Offset(w * 0.22f, fy - 6f)
    val knee = Offset(w * 0.34f, fy - h * 0.16f)
    val hip = Offset(w * 0.48f, fy - 10f)
    val shoulder = Offset(w * 0.68f, fy - 14f - lift)
    val head = Offset(shoulder.x + w * 0.08f, shoulder.y - 6f)
    val elbow = Offset(w * 0.64f, fy - 6f)

    drawGlow(shoulder, 34f, NeonCyan)
    drawLimb(foot, knee, BodySecondary)
    drawLimb(knee, hip, BodySecondary)
    drawLimb(hip, shoulder, NeonCyan, 13f)
    drawLimb(shoulder, elbow, NeonGreen, 10f)
    drawHead(head)
}

private fun DrawScope.drawSupermanPull(w: Float, h: Float, fy: Float, wave: Float) {
    val lift = wave * h * 0.15f
    val hip = Offset(w * 0.48f, fy - 10f)
    val foot = Offset(w * 0.20f, fy - 10f - lift * 0.7f)
    val shoulder = Offset(w * 0.68f, fy - 14f - lift)
    val head = Offset(shoulder.x + w * 0.07f, shoulder.y - 8f)
    val hand = Offset(shoulder.x + w * (0.14f - 0.10f * wave), shoulder.y - 6f)

    drawGlow(Offset(w * 0.58f, fy - 16f - lift * 0.5f), 36f, NeonGreen)
    drawLimb(foot, hip, BodySecondary)
    drawLimb(hip, shoulder, NeonGreen, 13f)
    drawLimb(shoulder, hand, NeonCyan, 10f)
    drawHead(head)
}

private fun DrawScope.drawLegResistedCurl(w: Float, h: Float, fy: Float, wave: Float) {
    val hip = Offset(w * 0.38f, fy - 12f)
    val shoulder = Offset(w * 0.35f, fy - h * 0.38f)
    val head = Offset(w * 0.35f, shoulder.y - h * 0.10f)
    val knee = Offset(w * 0.60f, fy - h * 0.20f - wave * h * 0.12f)
    val foot = Offset(w * 0.74f, fy - 10f - wave * h * 0.14f)
    val elbow = Offset(w * 0.44f, fy - h * 0.20f)
    val hand = Offset(w * 0.56f, knee.y + 8f)

    drawGlow(Offset((shoulder.x + hand.x) * 0.5f, elbow.y), 32f, NeonGreen)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(hip, knee, BodySecondary, 11f)
    drawLimb(knee, foot, BodySecondary, 10f)
    drawLimb(shoulder, elbow, NeonGreen, 11f)
    drawLimb(elbow, hand, NeonGreen, 11f)
    drawHead(head)
}

private fun DrawScope.drawPlank(w: Float, h: Float, fy: Float, wave: Float, isSide: Boolean) {
    val dip = if (isSide) wave * h * 0.12f else sin(wave * PI.toFloat()) * 4f
    val ankle = Offset(w * 0.20f, fy - 6f)
    val hip = Offset(w * 0.47f, fy - h * 0.22f + dip)
    val shoulder = Offset(w * 0.72f, fy - h * 0.26f)
    val head = Offset(shoulder.x + w * 0.08f, shoulder.y - 6f)
    val elbow = Offset(w * 0.72f, fy - 6f)
    val hand = Offset(w * 0.80f, fy - 6f)

    drawGlow(hip, 38f, NeonGreen)
    drawLimb(ankle, hip, BodySecondary)
    drawLimb(hip, shoulder, NeonGreen, 13f)
    drawLimb(shoulder, elbow, BodyBone, 10f)
    drawLimb(elbow, hand, BodyBone, 9f)
    drawHead(head)
}

private fun DrawScope.drawSquat(w: Float, h: Float, fy: Float, wave: Float) {
    val depth = wave * h * 0.24f
    val foot = Offset(w * 0.48f, fy - 5f)
    val knee = Offset(w * 0.58f + wave * w * 0.06f, fy - h * 0.22f + depth * 0.25f)
    val hip = Offset(w * 0.45f - wave * w * 0.08f, fy - h * 0.42f + depth)
    val shoulder = Offset(w * 0.52f, hip.y - h * 0.24f)
    val head = Offset(shoulder.x + 4f, shoulder.y - h * 0.09f)
    val hand = Offset(shoulder.x + w * 0.18f, shoulder.y + 6f)

    drawGlow(Offset((hip.x + knee.x) * 0.5f, (hip.y + knee.y) * 0.5f), 36f, NeonGreen)
    drawLimb(foot, knee, NeonGreen, 12f)
    drawLimb(knee, hip, NeonGreen, 13f)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(shoulder, hand, BodySecondary, 9f)
    drawHead(head)
}

private fun DrawScope.drawLunge(w: Float, h: Float, fy: Float, wave: Float) {
    val drop = wave * h * 0.18f
    val hip = Offset(w * 0.50f, fy - h * 0.40f + drop)
    val shoulder = Offset(w * 0.50f, hip.y - h * 0.24f)
    val head = Offset(w * 0.50f, shoulder.y - h * 0.09f)
    val fKnee = Offset(w * 0.64f, fy - h * 0.20f + drop * 0.2f)
    val fFoot = Offset(w * 0.66f, fy - 5f)
    val bKnee = Offset(w * 0.36f, fy - h * 0.20f + drop * 0.85f)
    val bFoot = Offset(w * 0.26f, fy - 5f)

    drawGlow(fKnee, 34f, NeonGreen)
    drawLimb(hip, bKnee, BodySecondary, 11f)
    drawLimb(bKnee, bFoot, BodySecondary, 10f)
    drawLimb(hip, fKnee, NeonGreen, 12f)
    drawLimb(fKnee, fFoot, NeonGreen, 11f)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawHead(head)
}

private fun DrawScope.drawHamstringBridge(w: Float, h: Float, fy: Float, wave: Float, isSlide: Boolean) {
    val shoulder = Offset(w * 0.28f, fy - 12f)
    val head = Offset(w * 0.19f, fy - 14f)
    val hipY = if (isSlide) fy - h * 0.20f else fy - 12f - wave * h * 0.20f
    val hip = Offset(w * 0.48f, hipY)
    val slideX = if (isSlide) wave * w * 0.18f else 0f
    val knee = Offset(w * 0.64f + slideX * 0.4f, fy - h * 0.22f + (if (isSlide) wave * h * 0.10f else 0f))
    val foot = Offset(w * 0.72f + slideX, fy - 6f)

    drawGlow(Offset((hip.x + knee.x) * 0.5f, (hip.y + knee.y) * 0.5f), 34f, NeonCyan)
    drawLimb(shoulder, hip, BodyBone, 13f)
    drawLimb(hip, knee, NeonCyan, 12f)
    drawLimb(knee, foot, NeonCyan, 11f)
    drawHead(head)
}

private fun DrawScope.drawCalfRaise(w: Float, h: Float, fy: Float, wave: Float) {
    val lift = wave * h * 0.09f
    val toe = Offset(w * 0.52f, fy - 5f)
    val ankle = Offset(w * 0.48f, fy - 8f - lift)
    val knee = Offset(w * 0.50f, fy - h * 0.25f - lift)
    val hip = Offset(w * 0.49f, fy - h * 0.46f - lift)
    val shoulder = Offset(w * 0.50f, hip.y - h * 0.22f)
    val head = Offset(w * 0.50f, shoulder.y - h * 0.08f)

    drawGlow(Offset(w * 0.49f, fy - h * 0.14f - lift), 30f, NeonAmber)
    drawLimb(toe, ankle, NeonAmber, 10f)
    drawLimb(ankle, knee, NeonAmber, 12f)
    drawLimb(knee, hip, BodySecondary, 12f)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawHead(head)
}

private fun DrawScope.drawLegRaise(w: Float, h: Float, fy: Float, wave: Float, isHollow: Boolean) {
    val shoulder = Offset(w * 0.26f, fy - 14f - (if (isHollow) 14f else 0f))
    val head = Offset(w * 0.18f, shoulder.y - 6f)
    val hip = Offset(w * 0.48f, fy - 10f)
    val angle = if (isHollow) 0.35f + wave * 0.15f else 0.15f + wave * 1.35f
    val legLen = w * 0.32f
    val foot = Offset(hip.x + cos(angle) * legLen, hip.y - sin(angle) * legLen)

    drawGlow(Offset(w * 0.42f, fy - 18f), 36f, NeonGreen)
    drawLimb(shoulder, hip, NeonGreen, 13f)
    drawLimb(hip, foot, NeonCyan, 12f)
    drawHead(head)
}

private fun DrawScope.drawMountainClimber(w: Float, h: Float, fy: Float, phase: Float) {
    val cycle = sin(phase * 2f * PI.toFloat())
    val shoulder = Offset(w * 0.70f, fy - h * 0.34f)
    val hand = Offset(w * 0.72f, fy - 5f)
    val head = Offset(w * 0.78f, shoulder.y - 8f)
    val hip = Offset(w * 0.46f, fy - h * 0.26f)

    val knee1 = Offset(w * 0.44f + (cycle * 0.5f + 0.5f) * w * 0.18f, fy - h * 0.14f)
    val foot1 = Offset(knee1.x - w * 0.12f, fy - 6f)
    val knee2 = Offset(w * 0.44f + (-cycle * 0.5f + 0.5f) * w * 0.18f, fy - h * 0.14f)
    val foot2 = Offset(knee2.x - w * 0.12f, fy - 6f)

    drawGlow(hip, 36f, NeonAmber)
    drawLimb(hip, knee2, BodySecondary, 10f)
    drawLimb(knee2, foot2, BodySecondary, 9f)
    drawLimb(hip, shoulder, BodyBone, 13f)
    drawLimb(shoulder, hand, BodyBone, 10f)
    drawLimb(hip, knee1, NeonGreen, 11f)
    drawLimb(knee1, foot1, NeonGreen, 10f)
    drawHead(head)
}

private fun DrawScope.drawBicycleCrunch(w: Float, h: Float, fy: Float, phase: Float) {
    val cycle = sin(phase * 2f * PI.toFloat())
    val hip = Offset(w * 0.48f, fy - 12f)
    val shoulder = Offset(w * 0.30f, fy - h * 0.16f - (cycle * 0.5f + 0.5f) * 14f)
    val head = Offset(w * 0.24f, shoulder.y - 14f)
    val knee1 = Offset(w * 0.56f - cycle * w * 0.10f, fy - h * 0.22f)
    val foot1 = Offset(knee1.x + w * 0.14f, fy - h * 0.16f)
    val knee2 = Offset(w * 0.56f + cycle * w * 0.10f, fy - h * 0.20f)
    val foot2 = Offset(knee2.x + w * 0.14f, fy - h * 0.12f)

    drawGlow(Offset(w * 0.42f, fy - 24f), 34f, NeonGreen)
    drawLimb(hip, knee2, BodySecondary, 10f)
    drawLimb(knee2, foot2, BodySecondary, 9f)
    drawLimb(shoulder, hip, NeonGreen, 13f)
    drawLimb(hip, knee1, NeonCyan, 11f)
    drawLimb(knee1, foot1, NeonCyan, 10f)
    drawHead(head)
}
