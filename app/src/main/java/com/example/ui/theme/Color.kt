package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core 3D Dark Obsidian Palette (#070B14)
val ObsidianBg = Color(0xFF070B14)
val ObsidianSurface = Color(0xFF0D1424)
val ObsidianSurfaceElevated = Color(0xFF131D33)
val ObsidianCardTop = Color(0xFF16223A)
val ObsidianCardBottom = Color(0xFF0B1120)
val ObsidianTerminalBg = Color(0xFF04070E)
val ObsidianBorder = Color(0xFF1E2D4A)

// Text Colors
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Semantic Accents
val DefaultCyanAccent = Color(0xFF00E5FF)
val EmeraldSuccess = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonDanger = Color(0xFFF43F5E)
val VioletAccent = Color(0xFF8B5CF6)
val ElectricBlue = Color(0xFF3B82F6)

val PresetThemeColors = listOf(
    "#00E5FF" to "سماوي نيون",
    "#8B5CF6" to "بنفسجي سايبر",
    "#10B981" to "زمردي",
    "#3B82F6" to "أزرق كهربائي",
    "#F43F5E" to "وردي ياقوتي",
    "#F59E0B" to "عنبر ذهبي",
)

fun parseHexColor(hex: String?, fallback: Color = DefaultCyanAccent): Color {
    if (hex.isNullOrBlank()) return fallback
    val cleaned = hex.trim().removePrefix("#")
    return try {
        when (cleaned.length) {
            6 -> Color(("FF$cleaned").toLong(16))
            8 -> Color(cleaned.toLong(16))
            3 -> {
                val expanded = cleaned.map { "$it$it" }.joinToString("")
                Color(("FF$expanded").toLong(16))
            }
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
