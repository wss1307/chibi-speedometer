package com.rider.chibispeed

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// 추후 커스텀 캐릭터 및 스토어 상품 확장을 위한 모델 구조
enum class RiderCharacter(val id: String, val displayName: String) {
    TIGER("tiger_01", "아기 호랑이"),
    CHIBI_BOY("boy_01", "소년 라이더"),
    CHIBI_GIRL("girl_01", "소녀 라이더")
}

enum class SpeedState {
    STOPPED, CRUISING, FAST
}

@Composable
fun RiderCharacterView(
    character: RiderCharacter,
    speedState: SpeedState,
    isNightMode: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bounce")
    val bounceRange = when (speedState) {
        SpeedState.STOPPED -> 3f
        SpeedState.CRUISING -> 10f
        SpeedState.FAST -> 16f
    }
    val duration = when (speedState) {
        SpeedState.STOPPED -> 1400
        SpeedState.CRUISING -> 550
        SpeedState.FAST -> 260
    }
    val offsetY by infiniteTransition.animateFloat(
        initialValue = -bounceRange,
        targetValue = bounceRange,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offsetY"
    )

    Canvas(modifier = Modifier.size(180.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f + offsetY
        val outlineColor = if (isNightMode) Color(0xFFFFD580) else Color(0xFF1E293B)

        // 고속 주행 시 바람 효과선
        if (speedState == SpeedState.FAST) {
            val windColor = if (isNightMode) Color(0xFF64FFDA) else Color(0xFF0284C7)
            drawLine(windColor, Offset(cx - 190f, cy - 40f), Offset(cx - 135f, cy - 40f), 6f, StrokeCap.Round)
            drawLine(windColor, Offset(cx + 135f, cy - 20f), Offset(cx + 195f, cy - 20f), 6f, StrokeCap.Round)
            drawLine(windColor, Offset(cx - 180f, cy + 35f), Offset(cx - 130f, cy + 35f), 5f, StrokeCap.Round)
        }

        when (character) {
            RiderCharacter.TIGER -> {
                // 귀
                drawCircle(Color(0xFFFFB74D), 32f, Offset(cx - 75f, cy - 75f))
                drawCircle(Color(0xFFFFB74D), 32f, Offset(cx + 75f, cy - 75f))
                drawCircle(Color(0xFFFFE0B2), 16f, Offset(cx - 75f, cy - 75f))
                drawCircle(Color(0xFFFFE0B2), 16f, Offset(cx + 75f, cy - 75f))
                // 얼굴
                drawCircle(Color(0xFFFFB74D), 105f, Offset(cx, cy))
                drawCircle(outlineColor, 105f, Offset(cx, cy), style = Stroke(6f))
                // 이마 줄무늬
                drawLine(Color(0xFF4E342E), Offset(cx - 22f, cy - 82f), Offset(cx + 22f, cy - 82f), 6f, StrokeCap.Round)
                drawLine(Color(0xFF4E342E), Offset(cx - 16f, cy - 68f), Offset(cx + 16f, cy - 68f), 6f, StrokeCap.Round)
                drawLine(Color(0xFF4E342E), Offset(cx, cy - 90f), Offset(cx, cy - 60f), 6f, StrokeCap.Round)
                // 고글 (이마 위)
                drawRoundRect(Color(0xFF263238), Offset(cx - 72f, cy - 52f), Size(144f, 34f), CornerRadius(14f, 14f))
                drawRoundRect(Color(0xFF4DD0E1), Offset(cx - 60f, cy - 46f), Size(52f, 22f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF4DD0E1), Offset(cx + 8f, cy - 46f), Size(52f, 22f), CornerRadius(8f, 8f))
            }
            RiderCharacter.CHIBI_BOY -> {
                // 얼굴
                drawCircle(Color(0xFFFFDFC4), 100f, Offset(cx, cy + 8f))
                drawCircle(outlineColor, 100f, Offset(cx, cy + 8f), style = Stroke(6f))
                // 라이더 헬멧
                drawArc(Color(0xFF3B82F6), 180f, 180f, true, Offset(cx - 106f, cy - 98f), Size(212f, 185f))
                drawArc(outlineColor, 180f, 180f, false, Offset(cx - 106f, cy - 98f), Size(212f, 185f), style = Stroke(6f))
                // 헬멧 바이저
                drawRoundRect(Color(0xFF1D4ED8), Offset(cx - 95f, cy - 22f), Size(190f, 18f), CornerRadius(9f, 9f))
            }
            RiderCharacter.CHIBI_GIRL -> {
                // 양갈래 머리
                drawCircle(Color(0xFF6D4C41), 36f, Offset(cx - 98f, cy + 25f))
                drawCircle(Color(0xFF6D4C41), 36f, Offset(cx + 98f, cy + 25f))
                // 얼굴
                drawCircle(Color(0xFFFFE4D6), 100f, Offset(cx, cy + 8f))
                drawCircle(outlineColor, 100f, Offset(cx, cy + 8f), style = Stroke(6f))
                // 핑크 헬멧
                drawArc(Color(0xFFF472B6), 180f, 180f, true, Offset(cx - 106f, cy - 98f), Size(212f, 185f))
                drawArc(outlineColor, 180f, 180f, false, Offset(cx - 106f, cy - 98f), Size(212f, 185f), style = Stroke(6f))
                // 헬멧 리본 장식
                drawCircle(Color(0xFFFFEB3B), 16f, Offset(cx + 68f, cy - 65f))
            }
        }

        // 공통 볼터치
        drawCircle(Color(0x66FF5252), 18f, Offset(cx - 58f, cy + 28f))
        drawCircle(Color(0x66FF5252), 18f, Offset(cx + 58f, cy + 28f))

        // 속도 단계별 표정 변화
        when (speedState) {
            SpeedState.STOPPED -> {
                drawLine(Color(0xFF212121), Offset(cx - 48f, cy + 8f), Offset(cx - 22f, cy + 8f), 7f, StrokeCap.Round)
                drawLine(Color(0xFF212121), Offset(cx + 22f, cy + 8f), Offset(cx + 48f, cy + 8f), 7f, StrokeCap.Round)
                drawCircle(Color(0xFFE57373), 12f, Offset(cx, cy + 44f))
            }
            SpeedState.CRUISING -> {
                drawCircle(Color(0xFF212121), 11f, Offset(cx - 35f, cy + 6f))
                drawCircle(Color(0xFF212121), 11f, Offset(cx + 35f, cy + 6f))
                drawCircle(Color.White, 4f, Offset(cx - 38f, cy + 2f))
                drawCircle(Color.White, 4f, Offset(cx + 32f, cy + 2f))
                val smile = Path().apply {
                    moveTo(cx - 18f, cy + 36f)
                    quadraticBezierTo(cx, cy + 54f, cx + 18f, cy + 36f)
                }
                drawPath(smile, Color(0xFF212121), style = Stroke(6f, cap = StrokeCap.Round))
            }
            SpeedState.FAST -> {
                drawLine(Color(0xFF212121), Offset(cx - 46f, cy - 2f), Offset(cx - 24f, cy + 8f), 7f, StrokeCap.Round)
                drawLine(Color(0xFF212121), Offset(cx - 46f, cy + 18f), Offset(cx - 24f, cy + 8f), 7f, StrokeCap.Round)
                drawLine(Color(0xFF212121), Offset(cx + 46f, cy - 2f), Offset(cx + 24f, cy + 8f), 7f, StrokeCap.Round)
                drawLine(Color(0xFF212121), Offset(cx + 46f, cy + 18f), Offset(cx + 24f, cy + 8f), 7f, StrokeCap.Round)
                drawArc(Color(0xFFFF5252), 0f, 180f, true, Offset(cx - 22f, cy + 28f), Size(44f, 34f))
            }
        }
    }
}
