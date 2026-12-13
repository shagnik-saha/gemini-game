package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun ProtocolVerifyTheme(
  primaryPhosphor: Color = PhosphorGreen,
  backgroundCrt: Color = CrtBlack,
  accentPhosphor: Color = Color(0xFFA6FFD0),
  content: @Composable () -> Unit,
) {
  val surfaceTint = Color(
    red = (backgroundCrt.red + 0.04f).coerceAtMost(1f),
    green = (backgroundCrt.green + 0.05f).coerceAtMost(1f),
    blue = (backgroundCrt.blue + 0.04f).coerceAtMost(1f),
    alpha = 1f,
  )
  val scheme = darkColorScheme(
    primary = primaryPhosphor,
    onPrimary = Color(0xFF031009),
    primaryContainer = primaryPhosphor.copy(alpha = 0.18f),
    onPrimaryContainer = accentPhosphor,
    secondary = accentPhosphor,
    onSecondary = Color(0xFF031009),
    secondaryContainer = surfaceTint,
    onSecondaryContainer = PhosphorText,
    tertiary = PhosphorAmber,
    background = backgroundCrt,
    onBackground = PhosphorText,
    surface = surfaceTint,
    onSurface = PhosphorText,
    surfaceVariant = primaryPhosphor.copy(alpha = 0.10f),
    onSurfaceVariant = PhosphorMuted,
    outline = primaryPhosphor.copy(alpha = 0.45f),
    error = PhosphorRed,
    onError = Color.White,
  )

  MaterialTheme(
    colorScheme = scheme,
    typography = Typography,
    content = content,
  )
}
