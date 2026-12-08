package com.billsplitter.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BillSplitLightScheme = lightColorScheme(
    primary = Color(0xFFE65100),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0CC),
    onPrimaryContainer = Color(0xFF4A1800),
    secondary = Color(0xFF1565C0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E6FF),
    onSecondaryContainer = Color(0xFF001E44),
    tertiary = Color(0xFF2E7D32),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7F5D9),
    onTertiaryContainer = Color(0xFF062E09),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF141923),
    surface = Color.White,
    onSurface = Color(0xFF141923),
    surfaceVariant = Color(0xFFECEFF5),
    onSurfaceVariant = Color(0xFF4F5A6B),
    outline = Color(0xFFD0D7E2)
)

@Composable
fun BillSplitterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BillSplitLightScheme,
        content = content
    )
}
