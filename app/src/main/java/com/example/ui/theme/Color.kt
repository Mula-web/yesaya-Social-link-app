package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Yesaya Brand Palette — Solar Orange (#FF5C28 -> #FFB800), Warm Ivory (#FFF8F0), Charcoal (#141414)
val YesayaSolarOrange = Color(0xFFFF5C28)
val YesayaSolarDark = Color(0xFFFF7547)
val YesayaGoldenAmber = Color(0xFFFFB800)
val YesayaCharcoal = Color(0xFF141414)
val YesayaPeachAccent = Color(0xFFFFD9C2)
val YesayaCreamIvory = Color(0xFFFFF8F0)
val YesayaLinkedGreen = Color(0xFF10B981)

// Backward-compatible semantic aliases used across screens
val YesayaTeal = YesayaSolarOrange
val YesayaCobalt = YesayaCharcoal
val YesayaAqua = Color(0xFFFF8C2B)
val YesayaMintSpark = YesayaGoldenAmber

// Signature Solar Gradients
val YesayaSpectrumColors = listOf(
    YesayaSolarOrange,
    Color(0xFFFF8811),
    YesayaGoldenAmber
)

val YesayaActionGradientColors = listOf(
    YesayaSolarOrange,
    Color(0xFFFF7A18),
    Color(0xFFFF9800)
)

val YesayaChatGradientColors = listOf(
    YesayaSolarOrange,
    Color(0xFFFF7E1B)
)

fun yesayaSpectrumBrush(): Brush = Brush.linearGradient(YesayaSpectrumColors)
fun yesayaActionBrush(): Brush = Brush.linearGradient(YesayaActionGradientColors)
fun yesayaChatBubbleBrush(): Brush = Brush.linearGradient(YesayaChatGradientColors)

// Light Theme Surfaces (User-specified Warm Ivory & Crisp White Cards)
val LightBackground = Color(0xFFFFF8F0)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFFFEFE3)
val LightOutline = Color(0xFFF0DFD3)
val LightOnBackground = Color(0xFF141414)
val LightOnSurfaceVariant = Color(0xFF635852)

// Dark Theme Surfaces (Warm Obsidian Espresso)
val DarkBackground = Color(0xFF110F0E)
val DarkSurface = Color(0xFF1B1715)
val DarkSurfaceVariant = Color(0xFF28221F)
val DarkOutline = Color(0xFF3A312C)
val DarkOnBackground = Color(0xFFFFF8F0)
val DarkOnSurfaceVariant = Color(0xFFCBBDB4)

// Chat Bubbles
val IncomingBubbleLight = Color(0xFFFFFFFF)
val IncomingBubbleDark = Color(0xFF28221F)

val ErrorRed = Color(0xFFDC2626)
val ErrorContainerLight = Color(0xFFFEE2E2)
val ErrorContainerDark = Color(0xFF450A0A)
