package com.smartledger.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard

/**
 * 设置中心：仅展示可扩展的大功能入口，具体操作放入独立页面。
 *
 * @author liujunjie
 */
@Composable
fun SettingsScreen(
    onOpenAppearance: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenCollection: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenPaymentSources: () -> Unit,
    onOpenSecurity: () -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { CompactTopBar(title = "设置") }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SettingEntry(
                    icon = Icons.Default.Image,
                    title = "外观与背景",
                    summary = "背景图、透明度与流光效果",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onOpenAppearance
                )
            }
            item {
                SettingEntry(
                    icon = Icons.Default.Tune,
                    title = "智能解析与导入",
                    summary = "解析策略、模型配置与图片账单",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = onOpenSmartTools
                )
            }
            item {
                SettingEntry(
                    icon = Icons.Default.Security,
                    title = "自动采集",
                    summary = "一次开启通知、短信与无障碍采集",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    onClick = onOpenCollection
                )
            }
            item {
                SettingEntry(
                    icon = Icons.Default.Category,
                    title = "分类管理",
                    summary = "维护记账分类，下拉选择时自动同步",
                    onClick = onOpenCategories
                )
            }
            item {
                SettingEntry(
                    icon = Icons.Default.Settings,
                    title = "支付方式",
                    summary = "维护可选支付方式，所有已配置项均可使用",
                    onClick = onOpenPaymentSources
                )
            }
            item {
                SettingEntry(
                    icon = Icons.Default.Security,
                    title = "生物识别",
                    summary = "使用指纹或面容验证，不再设置应用 PIN",
                    onClick = onOpenSecurity
                )
            }
        }
    }
}

@Composable
internal fun SettingEntry(
    icon: ImageVector,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        containerColor = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "进入 $title")
        }
    }
}
