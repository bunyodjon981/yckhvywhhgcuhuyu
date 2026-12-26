package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Six-color Alder Agent Harmony: Ko'k (Blue), Oq (White), Qora (Black),
// Yashil (Green), Olovrang (Orange), Havorang (Sky Blue)

// Brand Semantic Accents
val AlderBlueLight = Color(0xFF1D5EFF)
val AlderBlueDark = Color(0xFF5A92FF)
val AlderBlueDeep = Color(0xFF0E3AB0)
val AlderSkyLight = Color(0xFF0EA5E9)
val AlderSkyDark = Color(0xFF38BDF8)
val AlderGreenLight = Color(0xFF12A150)
val AlderGreenDark = Color(0xFF34D078)
val AlderOrangeLight = Color(0xFFF26419)
val AlderOrangeDark = Color(0xFFFF8747)

// Light Mode — Crisp White, Deep Black Ink, Royal Blue Primary & Sky/Orange/Green Accents
val ClaudeIvory = Color(0xFFF5F8FC)
val ClaudeParchment = Color(0xFFECF2FA)
val ClaudePureWhite = Color(0xFFFFFFFF)
val ClaudeUserBubbleLight = Color(0xFFE7EFFD)
val ClaudeBorderLight = Color(0xFFD3DFEE)
val ClaudeBorderStrongLight = Color(0xFFADC2DD)
val ClaudeInk = Color(0xFF0B1220)
val ClaudeInkSecondary = Color(0xFF334155)
val ClaudeInkMuted = Color(0xFF64748B)
val ClaudeTerracotta = AlderBlueLight           // Ko'k (Primary)
val ClaudeTerracottaDeep = AlderBlueDeep
val ClaudeTerracottaSoftLight = Color(0xFFE4EEFF)
val ClaudeTerracottaBorderLight = Color(0xFFB4CCFF)
val ClaudeSuccessLight = AlderOrangeLight       // Olovrang (Tertiary / Spark / HTML)
val ClaudeErrorLight = Color(0xFFD92D20)
val ClaudeErrorBgLight = Color(0xFFFEECEB)

// Dark Mode — Pure Obsidian Black, Luminous Blue, Sky Cyan, Emerald Green & Orange
val ClaudeDarkBg = Color(0xFF0D1117)
val ClaudeDarkDrawer = Color(0xFF090C12)
val ClaudeDarkSurface = Color(0xFF141B26)
val ClaudeDarkElevated = Color(0xFF1C2635)
val ClaudeUserBubbleDark = Color(0xFF152540)
val ClaudeBorderDark = Color(0xFF263244)
val ClaudeBorderStrongDark = Color(0xFF384A63)
val ClaudeDarkInk = Color(0xFFF4F7FC)
val ClaudeDarkInkSecondary = Color(0xFFA9B9CF)
val ClaudeDarkInkMuted = Color(0xFF70829C)
val ClaudeTerracottaDark = AlderBlueDark        // Ko'k (Dark Primary)
val ClaudeTerracottaSoftDark = Color(0xFF142A52)
val ClaudeTerracottaBorderDark = Color(0xFF2B5299)
val ClaudeSuccessDark = AlderOrangeDark         // Olovrang (Dark Tertiary)
val ClaudeErrorDark = Color(0xFFFF7A70)
val ClaudeErrorBgDark = Color(0xFF36181A)

// Code Block Surfaces — Obsidian Black with Sky/Green/Orange Syntax Highlighting
val ClaudeCodeBg = Color(0xFF0A0E14)
val ClaudeCodeHeader = Color(0xFF131B26)
val ClaudeCodeText = Color(0xFFECF2FA)
val ClaudeCodeMuted = Color(0xFF889AB2)
val ClaudeCodeKeyword = Color(0xFF5A92FF)   // Ko'k
val ClaudeCodeString = Color(0xFF34D078)    // Yashil
val ClaudeCodeComment = Color(0xFF64748B)   // Kulrang-qora
val ClaudeCodeNumber = Color(0xFFFF8747)    // Olovrang
val ClaudeCodeType = Color(0xFF38BDF8)      // Havorang

// Project Accent Swatches — Six Core Colors
val ProjectSwatches = listOf(
    AlderBlueLight,     // Ko'k
    AlderSkyLight,      // Havorang
    AlderGreenLight,    // Yashil
    AlderOrangeLight,   // Olovrang
    Color(0xFF111827),  // Qora
    Color(0xFF2563EB),  // Yorqin ko'k
)
