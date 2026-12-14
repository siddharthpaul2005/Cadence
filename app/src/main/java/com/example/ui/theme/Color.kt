package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Studio Palette — Obsidian Carbon + Electric Teal + Warm Amber
val ObsidianBg = Color(0xFF0B0F14)
val ObsidianSurface = Color(0xFF121821)
val ObsidianSurfaceHigh = Color(0xFF1A222E)
val ObsidianSurfaceHighest = Color(0xFF232D3D)

val ElectricTeal = Color(0xFF2DD4BF)
val OnElectricTeal = Color(0xFF042F2E)
val DeepTealContainer = Color(0xFF0F3D38)
val OnDeepTealContainer = Color(0xFF99F6E4)

val WarmAmber = Color(0xFFF59E0B)
val OnWarmAmber = Color(0xFF2B1800)
val AmberContainer = Color(0xFF3E2908)
val OnAmberContainer = Color(0xFFFDE68A)

val SoftIndigo = Color(0xFF818CF8)
val OnSoftIndigo = Color(0xFF1E1B4B)
val IndigoContainer = Color(0xFF232652)
val OnIndigoContainer = Color(0xFFE0E7FF)

val CoralRose = Color(0xFFFB7185)
val OnCoralRose = Color(0xFF4C0519)
val RoseContainer = Color(0xFF441621)
val OnRoseContainer = Color(0xFFFFE4E6)

val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF2A3546)
val OutlineVariantDark = Color(0xFF1E2736)

// Light Studio Palette — Clean Paper + Deep Emerald + Rich Amber
val PaperBg = Color(0xFFF6F8FB)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceHigh = Color(0xFFEEF2F7)
val PaperSurfaceHighest = Color(0xFFE2E8F0)

val DeepEmerald = Color(0xFF0D9488)
val MintContainer = Color(0xFFCCFBF1)
val OnMintContainer = Color(0xFF042F2E)

val RichAmber = Color(0xFFD97706)
val LightAmberContainer = Color(0xFFFEF3C7)
val OnLightAmberContainer = Color(0xFF451A03)

val IndigoInk = Color(0xFF4F46E5)
val LightIndigoContainer = Color(0xFFE0E7FF)
val OnLightIndigoContainer = Color(0xFF1E1B4B)

val LightRose = Color(0xFFE11D48)
val LightRoseContainer = Color(0xFFFFE4E6)
val OnLightRoseContainer = Color(0xFF4C0519)

val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)
val OutlineLight = Color(0xFFCBD5E1)
val OutlineVariantLight = Color(0xFFE2E8F0)

// Semantic Track & Domain Accent Colors
val AccentTeal = Color(0xFF2DD4BF)
val AccentIndigo = Color(0xFF818CF8)
val AccentAmber = Color(0xFFF59E0B)
val AccentViolet = Color(0xFFA78BFA)
val AccentEmerald = Color(0xFF34D399)
val AccentSky = Color(0xFF38BDF8)
val AccentRose = Color(0xFFFB7185)
val AccentGold = Color(0xFFFBBF24)

fun trackAccentColor(key: String): Color =
    when (key.lowercase()) {
        "teal" -> AccentTeal
        "indigo" -> AccentIndigo
        "amber" -> AccentAmber
        "violet" -> AccentViolet
        "emerald" -> AccentEmerald
        "sky" -> AccentSky
        "rose" -> AccentRose
        "gold" -> AccentGold
        else -> AccentTeal
    }
