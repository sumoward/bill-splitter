package com.billsplitter.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BillSplitLightScheme = lightColorScheme(
    primary = Color(0xFF0F766E),           // Rich Deep Teal
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),  // Soft Mint Teal
    onPrimaryContainer = Color(0xFF115E59),
    secondary = Color(0xFF4338CA),         // Crisp Indigo
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = Color(0xFF059669),          // Fresh Emerald
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = Color(0xFFBE123C),             // Crisp Rose Crimson (for unassigned attention)
    onError = Color.White,
    errorContainer = Color(0xFFFFF1F2),
    onErrorContainer = Color(0xFF881337),
    background = Color(0xFFF6F8FB),        // Crisp Cool Slate-White
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun BillSplitterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BillSplitLightScheme,
        content = content
    )
}
