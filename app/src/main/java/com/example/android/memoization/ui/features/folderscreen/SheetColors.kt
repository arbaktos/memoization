package com.example.android.memoization.ui.features.folderscreen

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Colors the bottom sheets use beyond [StackListColors] (design handoffs "Настройки колоды" and
 * "Выбор языка и клавиатуры", token tables): the sheet itself is the list's background, its
 * fields and groups the list's cards.
 */
data class SheetColors(
    val scrim: Color,
    val handle: Color,
    /** A language's own name, group captions, "N variants", a region under a language. */
    val muted: Color,
    /** The search placeholder, chevrons, an unselected radio. */
    val faint: Color,
    /** The segmented switch's and the stepper's track, a time chip. */
    val track: Color,
    val selectedSegment: Color,
    val segmentShadow: Color,
    /** Unselected chips' text, the stepper's icons. */
    val chipText: Color,
    val divider: Color,
    val swap: Color,
    /** Text and icons in the accent's hue on the sheet: "Add keyboard in system settings". */
    val accentText: Color,
    val cancelFill: Color,
)

private val Dark = SheetColors(
    scrim = Color.Black.copy(alpha = 0.65f),
    handle = Color(0xFF55555C),
    muted = Color(0xFF8D8D95),
    faint = Color(0xFF6A6A72),
    track = Color(0xFF2A2A2E),
    selectedSegment = Color(0xFF4A4A52),
    segmentShadow = Color.Transparent,
    chipText = Color(0xFFCFCFD4),
    divider = Color(0xFF3F3F46),
    swap = Color(0xFF3DB3A6),
    accentText = Color(0xFF3DB3A6),
    cancelFill = Color(0xFF424248),
)

private val Light = SheetColors(
    scrim = Color(0xFF14141E).copy(alpha = 0.4f),
    handle = Color(0xFFC9C9C5),
    muted = Color(0xFF7A7A82),
    faint = Color(0xFFB5B5B0),
    track = Color(0xFFF0F0EC),
    selectedSegment = Color(0xFFFFFFFF),
    segmentShadow = Color(0xFF14141E).copy(alpha = 0.12f),
    chipText = Color(0xFF3A3A40),
    divider = Color(0xFFECECE8),
    swap = Color(0xFF1F8E83),
    accentText = Color(0xFF167B72),
    cancelFill = Color(0xFFE6E6E2),
)

@Composable
fun sheetColors(dark: Boolean = isSystemInDarkTheme()): SheetColors = if (dark) Dark else Light
