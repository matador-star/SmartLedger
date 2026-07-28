package com.smartledger.app.ui.diagnostics

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.collector.ExpenseNotificationListenerService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 方法描述:采集诊断页——区分「没回调」还是「规则未匹配」
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/21    liujunjie   v1.0.1      新增页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureDiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: CaptureDiagnosticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val smsGranted = ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED
    val listenerEnabled = runCatching {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        flat.contains(context.packageName)
    }.getOrDefault(false)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("采集诊断") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("如何判断漏记原因", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("1. 发生支付/短信后看下方是否出现新原始样本")
                        Text("· 没有样本 → 通知/短信没回调到（权限或后台）")
                        Text("· 有样本且「未解析」→ 回调到了但抽不出金额")
                        Text("· 有样本且「已解析」→ 已记账，去首页查看")
                    }
                }
            }
            item {
                Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("权限状态", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("通知使用权：${if (listenerEnabled) "已授权" else "未授权"}")
                        Text(
                            "监听服务连接：${
                                if (ExpenseNotificationListenerService.isConnected) "已连接" else "未连接"
                            }"
                        )
                        Text("短信接收权限：${if (smsGranted) "已授权" else "未授权"}")
                        Text("原始样本总数：${state.rawCount}")
                    }
                }
            }
            item {
                Text("最近原始采集", style = MaterialTheme.typography.titleMedium)
            }
            items(state.items, key = { it.id }) { raw ->
                val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)
                    .format(Date(raw.capturedAt))
                Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 1.dp) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "$time · ${raw.source} · ${if (raw.parsed) "已解析" else "未解析"}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(raw.payload.take(500), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (state.items.isEmpty()) {
                item {
                    Text("暂无原始样本。请先授权通知/短信后，再实际支付或收一条扣款短信。")
                }
            }
        }
    }
}
