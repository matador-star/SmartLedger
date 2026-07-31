package com.smartledger.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmRequestLogRepository
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 大模型请求历史及本机解密后的请求详情。 @author liujunjie */
@HiltViewModel
class LlmRequestLogsViewModel @Inject constructor(
    private val repository: LlmRequestLogRepository
) : ViewModel() {
    val logs = repository.observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )
    private val _detail = MutableStateFlow<LlmRequestLogRepository.Log?>(null)
    val detail: StateFlow<LlmRequestLogRepository.Log?> = _detail.asStateFlow()

    fun load(id: String) {
        viewModelScope.launch { _detail.value = repository.find(id) }
    }
}

@Composable
fun LlmRequestLogsScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: LlmRequestLogsViewModel = hiltViewModel()
) {
    val logs by viewModel.logs.collectAsState()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                "大模型请求记录",
                "Prompt 与输出在本机加密保存",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (logs.isEmpty()) item { Text("还没有大模型请求记录", modifier = Modifier.padding(20.dp)) }
            items(logs, key = { it.id }) { log ->
                GlassCard(Modifier.fillMaxWidth().clickable { onOpenDetail(log.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(log.operation, style = MaterialTheme.typography.titleMedium)
                        Text("${log.profileName} · ${log.model}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${formatLogTime(log.requestedAt)} · ${log.durationMs}ms · ${if (log.success) "成功" else "失败"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (log.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LlmRequestLogDetailScreen(
    logId: String,
    onBack: () -> Unit,
    viewModel: LlmRequestLogsViewModel = hiltViewModel()
) {
    val log by viewModel.detail.collectAsState()
    LaunchedEffect(logId) { viewModel.load(logId) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                "请求明细",
                log?.model.orEmpty(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val current = log
            if (current == null) item { Text("正在读取…") } else {
                item { LogTextCard("请求信息", "${current.operation}\n${current.profileName} · ${current.model}\n${formatLogTime(current.requestedAt)} · ${current.durationMs}ms") }
                item { LogTextCard("Prompt / 输入", current.prompt.ifBlank { "（空）" }) }
                item { LogTextCard("模型输出", current.response.ifBlank { if (current.success) "（空）" else "请求未成功" }) }
                if (current.error.isNotBlank()) item { LogTextCard("错误", current.error) }
            }
        }
    }
}

@Composable
private fun LogTextCard(title: String, content: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(content, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatLogTime(value: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(value))
