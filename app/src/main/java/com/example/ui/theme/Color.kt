package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val CrtBlack = Color(0xFF050907)
val CrtPanel = Color(0xFF0B1410)
val CrtBorder = Color(0xFF1E3F30)
val PhosphorGreen = Color(0xFF2DFF8F)
val PhosphorGreenDim = Color(0xFF147D47)
val PhosphorAmber = Color(0xFFFFB627)
val PhosphorRed = Color(0xFFFF5252)
val PhosphorCyan = Color(0xFF38F2FF)
val PhosphorViolet = Color(0xFFB983FF)
val PhosphorText = Color(0xFFDDFCEB)
val PhosphorMuted = Color(0xFF7CA890)

fun parseHexColor(hex: String, fallback: Color = PhosphorGreen): Color {
  return try {
    val clean = hex.removePrefix("#")
    Color(("FF$clean").toLong(16))
  } catch (_: Exception) {
    fallback
  }
}
