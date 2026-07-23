package com.smartledger.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6B4A),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF3D5A4C),
    background = Color(0xFFF3F6F4),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A1C1B),
    onSurface = Color(0xFF1A1C1B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DDBB0),
    onPrimary = Color(0xFF003824),
    secondary = Color(0xFFA8C5B5),
    background = Color(0xFF101412),
    surface = Color(0xFF1A1F1C),
    onBackground = Color(0xFFE1E3E0),
    onSurface = Color(0xFFE1E3E0)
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
