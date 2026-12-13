package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun CrtScanlineOverlay(
  enabled: Boolean,
  phosphorColor: Color,
  modifier: Modifier = Modifier,
) {
  if (!enabled) return
  Canvas(modifier = modifier.fillMaxSize()) {
    val step = 6f
    var y = 0f
    while (y < size.height) {
      drawLine(
        color = Color.Black.copy(alpha = 0.22f),
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 2f,
      )
      y += step
    }
    drawRect(
      brush = Brush.radialGradient(
        colors = listOf(
          Color.Transparent,
          phosphorColor.copy(alpha = 0.03f),
          Color.Black.copy(alpha = 0.35f),
        ),
        radius = size.maxDimension * 0.78f,
      ),
      size = size,
    )
  }
}

@Composable
fun TypewriterText(
  fullText: String,
  animate: Boolean,
  instantMode: Boolean,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
) {
  var visibleCount by remember(fullText, animate, instantMode) {
    mutableIntStateOf(if (!animate || instantMode) fullText.length else 0)
  }
  var skipped by remember(fullText) { mutableStateOf(false) }

  LaunchedEffect(fullText, animate, instantMode, skipped) {
    if (!animate || instantMode || skipped) {
      visibleCount = fullText.length
      return@LaunchedEffect
    }
    while (visibleCount < fullText.length) {
      delay(14)
      visibleCount = (visibleCount + 2).coerceAtMost(fullText.length)
    }
  }

  val displayed = if (visibleCount >= fullText.length) {
    fullText
  } else {
    fullText.substring(0, visibleCount) + "█"
  }

  Text(
    text = displayed,
    style = style,
    color = color,
    modifier = modifier.clickable(enabled = visibleCount < fullText.length) {
      skipped = true
    },
  )
}

@Composable
fun RetroBadge(
  label: String,
  color: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .background(color.copy(alpha = 0.14f))
      .border(1.dp, color.copy(alpha = 0.75f))
      .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = color,
    )
  }
}
