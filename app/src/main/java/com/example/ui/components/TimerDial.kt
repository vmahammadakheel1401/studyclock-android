package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SessionType
import com.example.data.TimerStatus
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.DialTrack
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TickInactive
import com.example.ui.theme.TickMajor
import com.example.ui.theme.TimerDisplayTextStyle
import com.example.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TimerDial(
    sessionType: SessionType,
    status: TimerStatus,
    remainingSeconds: Int,
    progress: Float,
    endTimeEpochMs: Long,
    roundEndTimeEnabled: Boolean = false,
    roundEndTimeStepMinutes: Int = 5,
    onEditDurationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPrimary by animateColorAsState(
        targetValue = if (sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
        animationSpec = tween(350),
        label = "accentPrimary"
    )
    val accentSecondary by animateColorAsState(
        targetValue = if (sessionType == SessionType.STUDY) StudyCyan else BreakAmber,
        animationSpec = tween(350),
        label = "accentSecondary"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "dialProgress"
    )

    val editCd = stringResource(R.string.action_edit_duration)
    val formattedTime = TimeFormatters.formatCountdown(remainingSeconds)

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(status) {
        if (status == TimerStatus.RUNNING) return@LaunchedEffect
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val ringStrokeWidth = minDim * 0.044f
            val outerPadding = ringStrokeWidth * 0.9f
            val radius = (minDim / 2f) - outerPadding
            val center = Offset(size.width / 2f, size.height / 2f)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Subtle ambient radial halo behind active dial
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentPrimary.copy(alpha = if (status == TimerStatus.RUNNING) 0.16f else 0.09f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Recessed dial face
            drawCircle(
                color = Color(0xFF0A0A0D),
                radius = radius - ringStrokeWidth * 0.95f,
                center = center
            )

            // Precision 60-tick inner watch ring (OriginOS Clock signature detail)
            val tickOuterR = radius - ringStrokeWidth * 1.15f
            for (i in 0 until 60) {
                val angleDeg = i * 6f - 90f
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 5 == 0
                val tickLen = if (isMajor) minDim * 0.032f else minDim * 0.017f
                val tickInnerR = tickOuterR - tickLen

                val fraction = i / 60f
                val isLit = fraction <= animatedProgress && animatedProgress > 0.005f
                val tickColor = when {
                    isLit && isMajor -> accentSecondary.copy(alpha = 0.85f)
                    isLit -> accentPrimary.copy(alpha = 0.45f)
                    isMajor -> TickMajor
                    else -> TickInactive
                }

                val start = Offset(
                    x = center.x + (tickInnerR * cos(angleRad)).toFloat(),
                    y = center.y + (tickInnerR * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (tickOuterR * cos(angleRad)).toFloat(),
                    y = center.y + (tickOuterR * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = tickColor,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Outer background ring track
            drawArc(
                color = DialTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = ringStrokeWidth, cap = StrokeCap.Round)
            )

            // Active gradient progress arc
            if (animatedProgress > 0.002f) {
                val sweep = animatedProgress * 360f
                rotate(degrees = -90f, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to accentSecondary,
                            0.55f to accentPrimary,
                            1.0f to accentSecondary,
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = ringStrokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Glowing dot at the leading edge of the progress arc
                val tipAngleRad = Math.toRadians((-90f + sweep).toDouble())
                val tipOffset = Offset(
                    x = center.x + (radius * cos(tipAngleRad)).toFloat(),
                    y = center.y + (radius * sin(tipAngleRad)).toFloat()
                )
                drawCircle(
                    color = accentSecondary.copy(alpha = 0.35f),
                    radius = ringStrokeWidth * 0.95f,
                    center = tipOffset
                )
                drawCircle(
                    color = TextPrimary,
                    radius = ringStrokeWidth * 0.36f,
                    center = tipOffset
                )
            }
        }

        // Inner interactive typography column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = accentPrimary.copy(alpha = 0.25f)),
                    onClick = onEditDurationClick
                )
                .semantics { contentDescription = editCd }
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .testTag("timer_display_touch_area")
        ) {
            // Session badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentPrimary.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentPrimary)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (sessionType == SessionType.STUDY) {
                        stringResource(R.string.session_study).uppercase()
                    } else {
                        stringResource(R.string.session_break).uppercase()
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = accentSecondary,
                    letterSpacing = 1.4.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero countdown time
            Text(
                text = formattedTime,
                style = TimerDisplayTextStyle.copy(
                    fontSize = if (formattedTime.length > 5) 52.sp else 68.sp
                ),
                color = TextPrimary,
                maxLines = 1,
                modifier = Modifier.testTag("timer_countdown_text")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // End time / status pill + subtle edit affordance
            Surface(
                shape = RoundedCornerShape(50),
                color = SurfaceCard.copy(alpha = 0.85f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val statusText = when (status) {
                        TimerStatus.RUNNING -> {
                            val endMs = if (endTimeEpochMs > 0L) {
                                endTimeEpochMs
                            } else {
                                TimeFormatters.computeProjectedEndTimeMs(remainingSeconds)
                            }
                            stringResource(
                                if (sessionType == SessionType.BREAK) R.string.break_ends_at_format
                                else R.string.ends_at_format,
                                TimeFormatters.formatEndTime(endMs)
                            )
                        }
                        TimerStatus.PAUSED -> stringResource(R.string.paused_label)
                        TimerStatus.RINGING -> stringResource(R.string.alarm_active_badge)
                        TimerStatus.IDLE -> {
                            val projectedMs = TimeFormatters.computeEffectiveEndTimeMs(
                                nowMs = nowEpochMs,
                                durationSeconds = remainingSeconds,
                                roundEnabled = roundEndTimeEnabled,
                                roundStepMinutes = roundEndTimeStepMinutes
                            )
                            stringResource(
                                if (sessionType == SessionType.BREAK) R.string.break_ends_at_format
                                else R.string.study_ends_at_format,
                                TimeFormatters.formatEndTime(projectedMs)
                            )
                        }
                    }

                    if (status == TimerStatus.RUNNING || status == TimerStatus.IDLE) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = accentPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == TimerStatus.RUNNING || sessionType == SessionType.BREAK) {
                            TextPrimary
                        } else {
                            TextSecondary
                        },
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
