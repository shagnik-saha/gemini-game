package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.EmotionState
import kotlinx.coroutines.delay

/**
 * Procedural 16x16 retro pixel-art character portrait with live blinking, talking,
 * and emotional reactions (Anger, Shyness, Confusion, Shock, Lying/Guarded).
 */
@Composable
fun PixelPortrait(
  portraitStyle: Int,
  emotion: EmotionState,
  isTalking: Boolean,
  primaryPhosphor: Color,
  modifier: Modifier = Modifier,
) {
  var isBlinking by remember { mutableStateOf(false) }
  var talkFrame by remember { mutableIntStateOf(0) }

  LaunchedEffect(Unit) {
    while (true) {
      delay(3400)
      isBlinking = true
      delay(140)
      isBlinking = false
    }
  }

  LaunchedEffect(isTalking) {
    if (!isTalking) {
      talkFrame = 0
    } else {
      while (true) {
        talkFrame = (talkFrame + 1) % 3
        delay(160)
      }
    }
  }

  val frameBorder = when (emotion) {
    EmotionState.ANGER -> Color(0xFFFF5252)
    EmotionState.SHOCK -> Color(0xFF38F2FF)
    EmotionState.SHYNESS -> Color(0xFFFF88B8)
    EmotionState.CONFUSION -> Color(0xFFFFB627)
    EmotionState.LYING -> Color(0xFFFF7A59)
    else -> primaryPhosphor
  }

  Box(
    modifier = modifier.border(2.dp, frameBorder.copy(alpha = 0.85f))
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val grid = 16
      val cellW = size.width / grid
      val cellH = size.height / grid

      fun px(x: Int, y: Int, color: Color, w: Int = 1, h: Int = 1) {
        if (x < 0 || y < 0 || x >= grid || y >= grid) return
        drawRect(
          color = color,
          topLeft = Offset(x * cellW, y * cellH),
          size = Size(w * cellW + 0.5f, h * cellH + 0.5f),
        )
      }

      val skin = when (portraitStyle % 4) {
        0 -> Color(0xFFE5B595)
        1 -> Color(0xFFC68A63)
        2 -> Color(0xFFF0C8AE)
        else -> Color(0xFF8C5A3C)
      }
      val skinShadow = skin.copy(
        red = skin.red * 0.82f,
        green = skin.green * 0.80f,
        blue = skin.blue * 0.78f,
      )
      val hair = when (portraitStyle % 5) {
        0 -> Color(0xFF231D22)
        1 -> Color(0xFF5A3722)
        2 -> Color(0xFFB5BEC9)
        3 -> Color(0xFF3B281E)
        else -> Color(0xFF19222C)
      }
      val jacket = primaryPhosphor.copy(alpha = 0.42f)
      val bgDark = Color(0xFF070D0A)

      // CRT background
      drawRect(color = bgDark, size = size)

      // Glitch scan offset when lying or shocked
      val glitchX = if (emotion == EmotionState.LYING || emotion == EmotionState.SHOCK) {
        if (talkFrame == 1) 1 else 0
      } else 0

      // Shoulders & torso
      px(3, 12, jacket, 10, 4)
      px(6, 12, skinShadow, 4, 2)
      px(5, 13, primaryPhosphor.copy(alpha = 0.75f), 1, 3)
      px(10, 13, primaryPhosphor.copy(alpha = 0.75f), 1, 3)

      // Head base
      px(4 + glitchX, 4, skin, 8, 8)
      px(4 + glitchX, 10, skinShadow, 8, 2)
      // Ears
      px(3 + glitchX, 7, skinShadow, 1, 2)
      px(12 + glitchX, 7, skinShadow, 1, 2)

      // Hair / headwear by world style
      when (portraitStyle % 6) {
        0 -> { // Short bob / hardhat rim
          px(4 + glitchX, 2, hair, 8, 3)
          px(3 + glitchX, 4, hair, 1, 4)
          px(12 + glitchX, 4, hair, 1, 4)
        }
        1 -> { // Surgical / work cap
          px(4 + glitchX, 2, primaryPhosphor.copy(alpha = 0.75f), 8, 2)
          px(4 + glitchX, 4, hair, 8, 1)
        }
        2 -> { // Headphones + bangs
          px(4 + glitchX, 3, hair, 8, 2)
          px(2 + glitchX, 6, primaryPhosphor, 1, 4)
          px(13 + glitchX, 6, primaryPhosphor, 1, 4)
          px(3 + glitchX, 2, primaryPhosphor.copy(alpha = 0.8f), 10, 1)
        }
        3 -> { // Knit beanie / cap
          px(4 + glitchX, 1, Color(0xFF7A4E2D), 8, 3)
          px(3 + glitchX, 3, Color(0xFF9E6A40), 10, 1)
          px(4 + glitchX, 4, hair, 8, 1)
        }
        4 -> { // Swept hair + collar
          px(4 + glitchX, 2, hair, 8, 2)
          px(3 + glitchX, 3, hair, 2, 5)
          px(11 + glitchX, 3, hair, 2, 3)
        }
        else -> { // Polar / fur collar + parted hair
          px(4 + glitchX, 2, hair, 8, 2)
          px(2, 12, Color(0xFFB5C4CE), 12, 2)
        }
      }

      // Glasses for Aris (6), Julian (2), Clara (5), Priya (11)
      if (portraitStyle in listOf(2, 5, 6, 11)) {
        val rim = Color(0xFFD0E8FF)
        px(4 + glitchX, 6, rim, 3, 1)
        px(9 + glitchX, 6, rim, 3, 1)
        px(7 + glitchX, 6, rim, 2, 1)
      }

      // Shyness blush
      if (emotion == EmotionState.SHYNESS) {
        val blush = Color(0xFFFF6B9D).copy(alpha = 0.75f)
        px(4 + glitchX, 8, blush, 2, 1)
        px(10 + glitchX, 8, blush, 2, 1)
      }

      // Eyes & Brows
      val eyeColor = Color(0xFF101815)
      val white = Color(0xFFF3FFF9)
      val eyeOffset = when (emotion) {
        EmotionState.SHYNESS -> 1
        EmotionState.LYING -> -1
        else -> 0
      }

      if (isBlinking) {
        px(5 + glitchX, 7, eyeColor, 2, 1)
        px(9 + glitchX, 7, eyeColor, 2, 1)
      } else if (emotion == EmotionState.SHOCK) {
        // Wide shocked eyes
        px(5 + glitchX, 6, white, 2, 2)
        px(9 + glitchX, 6, white, 2, 2)
        px(6 + glitchX, 7, eyeColor, 1, 1)
        px(10 + glitchX, 7, eyeColor, 1, 1)
        // Raised brows
        px(5 + glitchX, 4, hair, 2, 1)
        px(9 + glitchX, 4, hair, 2, 1)
      } else {
        px(5 + glitchX, 7, white, 2, 1)
        px(9 + glitchX, 7, white, 2, 1)
        px((5 + glitchX + eyeOffset).coerceIn(5, 6), 7, eyeColor, 1, 1)
        px((9 + glitchX + eyeOffset).coerceIn(9, 10), 7, eyeColor, 1, 1)

        // Eyebrows by emotion
        when (emotion) {
          EmotionState.ANGER -> {
            px(5 + glitchX, 5, hair, 1, 1)
            px(6 + glitchX, 6, hair, 1, 1)
            px(10 + glitchX, 5, hair, 1, 1)
            px(9 + glitchX, 6, hair, 1, 1)
          }
          EmotionState.CONFUSION -> {
            px(5 + glitchX, 5, hair, 2, 1)
            px(9 + glitchX, 6, hair, 2, 1)
          }
          else -> {
            px(5 + glitchX, 6, hair, 2, 1)
            px(9 + glitchX, 6, hair, 2, 1)
          }
        }
      }

      // Mouth (with talking animation & emotion)
      val mouthColor = Color(0xFF471F1F)
      if (isTalking && talkFrame == 1) {
        px(6 + glitchX, 10, mouthColor, 4, 2)
      } else {
        when (emotion) {
          EmotionState.ANGER -> {
            px(6 + glitchX, 10, mouthColor, 4, 1)
            px(5 + glitchX, 11, mouthColor, 1, 1)
            px(10 + glitchX, 11, mouthColor, 1, 1)
          }
          EmotionState.SHOCK -> {
            px(7 + glitchX, 10, mouthColor, 2, 2)
          }
          EmotionState.CONFUSION -> {
            px(6 + glitchX, 10, mouthColor, 2, 1)
            px(8 + glitchX, 11, mouthColor, 2, 1)
          }
          EmotionState.SHYNESS -> {
            px(7 + glitchX, 10, mouthColor, 2, 1)
          }
          else -> {
            px(6 + glitchX, 10, mouthColor, 4, 1)
          }
        }
      }

      // Emotion corner indicator glyphs
      when (emotion) {
        EmotionState.ANGER -> {
          px(13, 2, Color(0xFFFF5252), 2, 1)
          px(14, 1, Color(0xFFFF5252), 1, 2)
        }
        EmotionState.SHOCK -> {
          px(14, 1, Color(0xFF38F2FF), 1, 3)
          px(14, 5, Color(0xFF38F2FF), 1, 1)
        }
        EmotionState.CONFUSION -> {
          px(13, 1, Color(0xFFFFB627), 2, 1)
          px(14, 2, Color(0xFFFFB627), 1, 1)
          px(14, 4, Color(0xFFFFB627), 1, 1)
        }
        else -> Unit
      }
    }
  }
}
