package com.smartledger.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF146B63),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC2F2E8),
    onPrimaryContainer = Color(0xFF003731),
    secondary = Color(0xFF4E5F91),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDEE2FF),
    onSecondaryContainer = Color(0xFF19234E),
    tertiary = Color(0xFF9A4A62),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E2),
    onTertiaryContainer = Color(0xFF3E001D),
    error = Color(0xFFB3264A),
    background = Color(0xFFF8F8FC),
    onBackground = Color(0xFF1B1B22),
    surface = Color(0xFFFFFBFF),
    onSurface = Color(0xFF1B1B22),
    surfaceVariant = Color(0xFFE3E6ED),
    onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF73777F)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8BDDD0),
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFFC2F2E8),
    secondary = Color(0xFFC0C5FF),
    onSecondary = Color(0xFF29315F),
    secondaryContainer = Color(0xFF3C4678),
    onSecondaryContainer = Color(0xFFDEE2FF),
    tertiary = Color(0xFFFFB0C4),
    onTertiary = Color(0xFF5E1131),
    tertiaryContainer = Color(0xFF7D2949),
    onTertiaryContainer = Color(0xFFFFD9E2),
    error = Color(0xFFFFB1C2),
    background = Color(0xFF121319),
    onBackground = Color(0xFFE4E1E8),
    surface = Color(0xFF1B1C23),
    onSurface = Color(0xFFE4E1E8),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C6CF),
    outline = Color(0xFF8D9199)
)

/**
 * 方法描述:应用 Material3 主题
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增主题
 */
@Composable
fun SmartLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
