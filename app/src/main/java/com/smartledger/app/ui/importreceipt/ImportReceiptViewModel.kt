package com.smartledger.app.ui.importreceipt

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.currency.ExchangeRateProvider
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.ocr.MlKitOcrEngine
import com.smartledger.app.ocr.RuleBasedReceiptParser
import com.smartledger.app.parser.ParserUtils
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.core.database.CatalogRepository
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * 导入状态机，禁止选择文件后直接入库。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
enum class ImportStage {
    PICK,
    READY,
    PARSING,
    REVIEW,
    SAVING
}

/** 导入页可见反馈类型，用颜色区分进行中、成功与失败。 @author liujunjie */
enum class ImportMessageType { INFO, SUCCESS, ERROR }

/**
 * 一条可逐项修正的导入草稿。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ImportTransactionDraft(
    val id: Int,
    val original: ParsedExpense,
    val amountYuan: String,
    val currency: String,
    val merchant: String,
    val productName: String,
    val direction: TransactionDirection,
    val transactionType: TransactionType,
    val transactionTimeText: String,
    val payMethod: PayMethod,
    val payMethodId: String,
    val payMethodLabel: String,
    val categoryId: String,
    val note: String,
    val confidence: Int,
    val sourceReference: String,
    val warnings: List<String>
)

/**
 * 导入页完整状态。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ImportUiState(
    val stage: ImportStage = ImportStage.PICK,
    val document: SelectedImportDocument? = null,
    val drafts: List<ImportTransactionDraft> = emptyList(),
    val selectedIndex: Int = 0,
    val categories: List<Category> = emptyList(),
    val paymentSources: List<PaymentSourceEntity> = emptyList(),
    val extractedTextPreview: String = "",
    val parserLabel: String = "",
    val modelStatus: String = "未配置模型，将使用本地规则",
    val modelReady: Boolean = false,
    val structuredImport: Boolean = false,
    val aiCorrecting: Boolean = false,
    val batchWarnings: List<String> = emptyList(),
    val message: String = "",
    val messageType: ImportMessageType = ImportMessageType.INFO,
    val saved: Boolean = false
) {
    val selectedDraft: ImportTransactionDraft?
        get() = drafts.getOrNull(selectedIndex)
}

/**
 * 图片及文档账单的选择、解析、审阅与原子确认入库。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@HiltViewModel
class ImportReceiptViewModel @Inject constructor(
    private val documentReader: ImportDocumentReader,
    private val ocrEngine: MlKitOcrEngine,
    private val ruleParser: RuleBasedReceiptParser,
    private val tableParser: StructuredStatementParser,
    private val llmClient: LlmReceiptClient,
    private val llmSettings: LlmSettings,
    private val repository: ExpenseRepository,
    private val catalogRepository: CatalogRepository,
    private val exchangeRateProvider: ExchangeRateProvider
) : ViewModel() {
    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    init {
        refreshModelStatus()
        viewModelScope.launch {
            catalogRepository.observeCategories().collect { categories ->
                _uiState.update { state ->
                    val fallbackId = categories.firstOrNull { it.id == "other" }?.id
                        ?: categories.firstOrNull()?.id.orEmpty()
                    state.copy(
                        categories = categories,
                        drafts = state.drafts.map { draft ->
                            if (draft.categoryId.isBlank()) draft.copy(categoryId = fallbackId) else draft
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            catalogRepository.observePaymentSources().collect { sources ->
                _uiState.update { it.copy(paymentSources = sources) }
            }
        }
    }

    fun selectDocument(uri: Uri) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { documentReader.describe(uri) } }
                .onSuccess { document ->
                    _uiState.update {
                        it.copy(
                            stage = ImportStage.READY,
                            document = document,
                            drafts = emptyList(),
                            selectedIndex = 0,
                            extractedTextPreview = "",
                            parserLabel = "",
                            structuredImport = false,
                            aiCorrecting = false,
                            batchWarnings = emptyList(),
                            message = "文件已选择，点击解析后再审阅",
                            messageType = ImportMessageType.INFO,
                            saved = false
                        )
                    }
                    refreshModelStatus()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            message = "文件读取失败：${error.message ?: "无法读取文件"}",
                            messageType = ImportMessageType.ERROR
                        )
                    }
                }
        }
    }

    fun clearSelection() {
        _uiState.update {
            ImportUiState(
                categories = it.categories,
                paymentSources = it.paymentSources,
                modelStatus = it.modelStatus,
                modelReady = it.modelReady
            )
        }
    }

    /** 结构化表格本地优先；图片/PDF 等非结构化来源才由模型优先解析。 @author liujunjie */
    fun parseSelected() {
        val document = _uiState.value.document ?: return
        _uiState.update {
            it.copy(
                stage = ImportStage.PARSING,
                message = "正在本地提取内容…",
                messageType = ImportMessageType.INFO
            )
        }
        viewModelScope.launch {
            var content: ImportedDocumentContent? = null
            try {
                content = withContext(Dispatchers.IO) { documentReader.read(document) }
                val pageTexts = content.images.mapIndexed { index, bitmap ->
                    _uiState.update {
                        it.copy(
                            message = "正在识别第 ${index + 1}/${content.images.size} 页…",
                            messageType = ImportMessageType.INFO
                        )
                    }
                    ocrEngine.recognize(bitmap)
                }
                val extractedText = buildString {
                    if (content.text.isNotBlank()) append(content.text)
                    pageTexts.forEachIndexed { index, page ->
                        if (isNotBlank()) appendLine().appendLine()
                        appendLine("[Page ${index + 1}]")
                        append(page)
                    }
                }
                val sourceLlm = if (document.kind == ImportDocumentKind.IMAGE) {
                    ExpenseSource.IMAGE_LLM
                } else {
                    ExpenseSource.FILE_LLM
                }
                val sourceRule = if (document.kind == ImportDocumentKind.IMAGE) {
                    ExpenseSource.IMAGE_RULE
                } else {
                    ExpenseSource.FILE_RULE
                }
                val config = llmSettings.resolve()
                val modelReady = config.apiKey.isNotBlank() && config.baseUrl.isNotBlank() && config.model.isNotBlank()
                val structuredKind = document.kind in setOf(
                    ImportDocumentKind.CSV,
                    ImportDocumentKind.XLS,
                    ImportDocumentKind.XLSX
                )
                val tableResult = if (structuredKind) {
                    tableParser.parseWithReport(extractedText, sourceRule)
                } else {
                    null
                }

                var modelFailure: String? = null
                val modelBatch = if (tableResult?.entries.isNullOrEmpty() && modelReady) {
                    _uiState.update {
                        it.copy(message = "正在使用 ${config.name} 解析…", messageType = ImportMessageType.INFO)
                    }
                    runCatching {
                        withContext(Dispatchers.IO) {
                            llmClient.parseDocument(
                                config = config,
                                extractedText = extractedText,
                                images = content.images,
                                source = sourceLlm,
                                documentHint = document.kind.name
                            )
                        }
                    }.onFailure { modelFailure = it.message ?: "模型解析失败" }.getOrNull()
                } else {
                    null
                }
                val parsedItems: List<ParsedWithReview>
                val parserLabel: String
                val batchWarnings = content.warnings.toMutableList()
                val usedStructuredLocal = tableResult != null && tableResult.entries.isNotEmpty()
                if (usedStructuredLocal) {
                    parsedItems = tableResult.entries.mapIndexed { index, parsed ->
                        ParsedWithReview(parsed, "表格第 ${index + 1} 笔", emptyList())
                    }
                    parserLabel = "本地结构化解析"
                    if (tableResult.skippedNeutralCount > 0) {
                        batchWarnings += "已跳过 ${tableResult.skippedNeutralCount} 笔提现、还款等中性资金流，未计作消费"
                    }
                    if (modelReady) batchWarnings += "金额、时间和交易号已本地锁定；可按需使用 AI 纠偏"
                } else if (modelBatch != null && modelBatch.entries.isNotEmpty()) {
                    parsedItems = modelBatch.entries.map { entry ->
                        ParsedWithReview(
                            expense = entry.expense,
                            sourceReference = entry.sourceReference,
                            warnings = entry.warnings + entry.uncertainFields.map { "待核对：$it" }
                        )
                    }
                    parserLabel = "${config.name} · ${config.protocol.label}"
                    batchWarnings += modelBatch.warnings
                    modelBatch.declaredExpenseFen?.let { declared ->
                        val actual = modelBatch.entries
                            .filter { it.expense.direction == TransactionDirection.EXPENSE }
                            .sumOf { it.expense.amountFen }
                        if (declared != actual) batchWarnings += "声明支出与明细合计不一致，请核对"
                    }
                } else {
                    val local = localParseNonStructured(extractedText, pageTexts, sourceRule)
                    require(local.isNotEmpty()) {
                        modelFailure?.let { "模型解析失败且本地规则未识别：$it" }
                            ?: "本地规则未识别到账单，请更换清晰文件或配置模型"
                    }
                    parsedItems = local.mapIndexed { index, parsed ->
                        ParsedWithReview(parsed, "本地提取 ${index + 1}", emptyList())
                    }
                    parserLabel = if (modelFailure == null) "本地规则" else "模型失败，已回落本地规则"
                    modelFailure?.let { batchWarnings += "模型未使用：$it" }
                }
                val enrichedItems = parsedItems.map { item ->
                    item.copy(expense = exchangeRateProvider.enrich(item.expense))
                }
                val categories = _uiState.value.categories
                val drafts = enrichedItems.mapIndexed { index, item ->
                    item.toDraft(index, categories)
                }
                _uiState.update {
                    it.copy(
                        stage = ImportStage.REVIEW,
                        drafts = drafts,
                        selectedIndex = 0,
                        extractedTextPreview = extractedText.take(1_500),
                        parserLabel = parserLabel,
                        modelReady = modelReady,
                        structuredImport = usedStructuredLocal,
                        aiCorrecting = false,
                        batchWarnings = batchWarnings.distinct(),
                        message = "解析成功：已识别 ${drafts.size} 笔；尚未入库，请核对后点击确认",
                        messageType = ImportMessageType.SUCCESS
                    )
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        stage = ImportStage.READY,
                        aiCorrecting = false,
                        message = "解析失败：${error.message ?: "未知错误"}",
                        messageType = ImportMessageType.ERROR
                    )
                }
            } finally {
                content?.images?.forEach { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() }
            }
        }
    }

    private fun localParseNonStructured(
        extractedText: String,
        pageTexts: List<String>,
        source: ExpenseSource
    ): List<ParsedExpense> {
        val chunks = pageTexts.ifEmpty { listOf(extractedText) }
        return chunks.mapNotNull { text ->
            ruleParser.parse(text)?.copy(
                source = source,
                transactionTime = if (FULL_DATE_TIME_PATTERN.containsMatchIn(text)) {
                    ParserUtils.extractTimeMillis(text, 0L)
                } else {
                    0L
                }
            )
        }
    }

    /** 用户显式触发 AI 语义纠偏；任何失败都保留本地事实和已有草稿。 @author liujunjie */
    fun runAiCorrection() {
        val state = _uiState.value
        if (!state.structuredImport || state.drafts.isEmpty() || state.aiCorrecting) return
        val config = llmSettings.resolve()
        if (config.apiKey.isBlank() || config.baseUrl.isBlank() || config.model.isBlank()) {
            _uiState.update {
                it.copy(message = "AI 纠偏失败：请先配置可用的大模型", messageType = ImportMessageType.ERROR)
            }
            return
        }
        _uiState.update {
            it.copy(
                aiCorrecting = true,
                message = "正在分批进行 AI 语义纠偏…",
                messageType = ImportMessageType.INFO
            )
        }
        viewModelScope.launch {
            val current = _uiState.value
            val semanticInputs = current.drafts.map { draft ->
                draft.original.copy(
                    merchant = draft.merchant,
                    productName = draft.productName,
                    direction = draft.direction,
                    transactionType = draft.transactionType,
                    note = draft.note
                )
            }
            val result = withContext(Dispatchers.IO) {
                llmClient.correctStructuredTransactions(
                    config = config,
                    entries = semanticInputs,
                    categoryNames = current.categories.map(Category::name),
                    onBatchStart = { currentBatch, totalBatches ->
                        _uiState.update {
                            it.copy(
                                message = "正在进行 AI 语义纠偏（$currentBatch/$totalBatches 批）…",
                                messageType = ImportMessageType.INFO
                            )
                        }
                    }
                )
            }
            val correctionByIndex = result.corrections.associateBy { it.index }
            _uiState.update { latest ->
                val correctedDrafts = latest.drafts.map { draft ->
                    val correction = correctionByIndex[draft.id] ?: return@map draft
                    val correctedType = correction.transactionType ?: draft.transactionType
                    val correctedDirection = when (correctedType) {
                        TransactionType.REFUND -> TransactionDirection.INCOME
                        TransactionType.PURCHASE, TransactionType.FEE -> TransactionDirection.EXPENSE
                        TransactionType.TRANSFER, TransactionType.OTHER -> correction.direction ?: draft.direction
                    }
                    val categoryId = correction.categoryHint?.let { hint ->
                        latest.categories.firstOrNull {
                            it.name.equals(hint, true) || it.id.equals(hint, true)
                        }?.id
                    } ?: draft.categoryId
                    draft.copy(
                        merchant = correction.merchant?.takeIf(String::isNotBlank) ?: draft.merchant,
                        productName = correction.productName?.takeIf(String::isNotBlank) ?: draft.productName,
                        categoryId = categoryId,
                        transactionType = correctedType,
                        direction = correctedDirection,
                        confidence = correction.confidence ?: draft.confidence,
                        warnings = (draft.warnings + listOfNotNull(correction.reason?.let { "AI 纠偏：$it" })).distinct()
                    )
                }
                latest.copy(
                    drafts = correctedDrafts,
                    aiCorrecting = false,
                    parserLabel = "本地结构化解析 · AI 语义纠偏",
                    batchWarnings = (latest.batchWarnings + result.warnings).distinct(),
                    message = "AI 纠偏完成：已检查 ${latest.drafts.size} 笔；事实字段保持本地原值",
                    messageType = if (result.warnings.isEmpty()) ImportMessageType.SUCCESS else ImportMessageType.ERROR
                )
            }
        }
    }

    fun selectDraft(index: Int) {
        if (index in _uiState.value.drafts.indices) _uiState.update { it.copy(selectedIndex = index) }
    }

    fun previousDraft() = selectDraft((_uiState.value.selectedIndex - 1).coerceAtLeast(0))
    fun nextDraft() = selectDraft((_uiState.value.selectedIndex + 1).coerceAtMost(_uiState.value.drafts.lastIndex))

    fun removeSelectedDraft() {
        val state = _uiState.value
        if (state.drafts.isEmpty()) return
        val updated = state.drafts.filterIndexed { index, _ -> index != state.selectedIndex }
            .mapIndexed { index, draft -> draft.copy(id = index) }
        _uiState.update {
            it.copy(
                drafts = updated,
                selectedIndex = state.selectedIndex.coerceAtMost(updated.lastIndex.coerceAtLeast(0)),
                message = if (updated.isEmpty()) "批次中已没有账单" else "已从本批次移除",
                messageType = ImportMessageType.INFO
            )
        }
    }

    fun updateAmount(value: String) = updateSelected {
        it.copy(amountYuan = value.filter { char -> char.isDigit() || char == '.' })
    }
    fun updateMerchant(value: String) = updateSelected { it.copy(merchant = value) }
    fun updateProduct(value: String) = updateSelected { it.copy(productName = value) }
    fun updateNote(value: String) = updateSelected { it.copy(note = value) }
    fun updateTime(value: String) = updateSelected { it.copy(transactionTimeText = value) }
    fun updateDirection(value: TransactionDirection) = updateSelected { draft ->
        val compatibleType = when {
            value == TransactionDirection.INCOME &&
                draft.transactionType in setOf(TransactionType.PURCHASE, TransactionType.FEE) -> TransactionType.OTHER
            value == TransactionDirection.EXPENSE && draft.transactionType == TransactionType.REFUND -> TransactionType.OTHER
            else -> draft.transactionType
        }
        draft.copy(direction = value, transactionType = compatibleType)
    }

    fun updateTransactionType(value: TransactionType) = updateSelected { draft ->
        val compatibleDirection = when (value) {
            TransactionType.REFUND -> TransactionDirection.INCOME
            TransactionType.PURCHASE, TransactionType.FEE -> TransactionDirection.EXPENSE
            TransactionType.TRANSFER, TransactionType.OTHER -> draft.direction
        }
        draft.copy(transactionType = value, direction = compatibleDirection)
    }
    fun updateCategory(categoryId: String) = updateSelected { it.copy(categoryId = categoryId) }

    fun updatePayment(source: PaymentSourceEntity) = updateSelected {
        it.copy(
            payMethod = catalogRepository.toPayMethod(source.id),
            payMethodId = source.id,
            payMethodLabel = source.name
        )
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addCategory(name) }
                .onSuccess { category -> updateCategory(category.id) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = "新增分类失败：${error.message ?: "未知错误"}", messageType = ImportMessageType.ERROR)
                    }
                }
        }
    }

    fun addPaymentSource(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addPaymentSource(name) }
                .onSuccess(::updatePayment)
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = "新增支付方式失败：${error.message ?: "未知错误"}", messageType = ImportMessageType.ERROR)
                    }
                }
        }
    }

    /** 先校验全部草稿，再在 Room 单事务内写入，杜绝半批数据。 */
    fun confirmBatch() {
        val state = _uiState.value
        if (state.drafts.isEmpty()) {
            _uiState.update {
                it.copy(message = "导入失败：没有可入库账单", messageType = ImportMessageType.ERROR)
            }
            return
        }
        _uiState.update {
            it.copy(
                stage = ImportStage.SAVING,
                message = "正在写入 ${state.drafts.size} 笔…",
                messageType = ImportMessageType.INFO
            )
        }
        viewModelScope.launch {
            runCatching {
                val parsed = state.drafts.map(::validateAndBuild)
                withContext(Dispatchers.IO) {
                    repository.ingestParsedExpensesAtomically(
                        items = parsed,
                        categoryOverrideIds = state.drafts.map { it.categoryId }
                    )
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        saved = false,
                        stage = ImportStage.REVIEW,
                        message = "导入成功：已入库 ${state.drafts.size} 笔账单",
                        messageType = ImportMessageType.SUCCESS
                    )
                }
                delay(SUCCESS_FEEDBACK_MILLIS)
                _uiState.update { it.copy(saved = true) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        stage = ImportStage.REVIEW,
                        message = "导入失败：${error.message ?: "批量入库失败，未写入任何账单"}",
                        messageType = ImportMessageType.ERROR
                    )
                }
            }
        }
    }

    private fun validateAndBuild(draft: ImportTransactionDraft): ParsedExpense {
        val amountFen = CurrencyUtils.majorToMinor(draft.amountYuan, draft.currency)
        require(amountFen > 0) { "第 ${draft.id + 1} 笔金额无效" }
        require(draft.merchant.trim().isNotBlank()) { "第 ${draft.id + 1} 笔缺少交易对方" }
        val time = parseEditorTime(draft.transactionTimeText)
            ?: error("第 ${draft.id + 1} 笔时间格式应为 yyyy-MM-dd HH:mm")
        require(draft.categoryId.isNotBlank()) { "第 ${draft.id + 1} 笔请选择分类" }
        return draft.original.copy(
            amountFen = amountFen,
            convertedAmountFen = if (draft.currency == "CNY") amountFen else draft.original.convertedAmountFen,
            merchant = draft.merchant.trim(),
            productName = draft.productName.trim(),
            direction = draft.direction,
            transactionType = draft.transactionType,
            transactionTime = time,
            payMethod = draft.payMethod,
            payMethodId = draft.payMethodId,
            payMethodLabel = draft.payMethodLabel,
            note = draft.note.trim(),
            confidence = 100
        )
    }

    private fun updateSelected(transform: (ImportTransactionDraft) -> ImportTransactionDraft) {
        _uiState.update { state ->
            if (state.selectedIndex !in state.drafts.indices) return@update state
            state.copy(
                drafts = state.drafts.mapIndexed { index, draft ->
                    if (index == state.selectedIndex) transform(draft) else draft
                }
            )
        }
    }

    private fun ParsedWithReview.toDraft(index: Int, categories: List<Category>): ImportTransactionDraft {
        val hinted = expense.categoryHint.orEmpty()
        val categoryId = categories.firstOrNull {
            it.id.equals(hinted, true) || it.name.equals(hinted, true) ||
                (hinted.isNotBlank() && it.name.contains(hinted, true))
        }?.id ?: categories.firstOrNull { it.id == "other" }?.id ?: categories.firstOrNull()?.id.orEmpty()
        val timeMissing = expense.transactionTime <= 0L
        return ImportTransactionDraft(
            id = index,
            original = expense,
            amountYuan = CurrencyUtils.minorToMajorText(expense.amountFen, expense.currency),
            currency = expense.currency,
            merchant = expense.merchant,
            productName = expense.productName,
            direction = expense.direction,
            transactionType = expense.transactionType,
            transactionTimeText = if (timeMissing) "" else formatEditorTime(expense.transactionTime),
            payMethod = expense.payMethod,
            payMethodId = expense.payMethodId,
            payMethodLabel = expense.payMethodLabel,
            categoryId = categoryId,
            note = expense.note,
            confidence = expense.confidence,
            sourceReference = sourceReference,
            warnings = (warnings + if (timeMissing) listOf("待核对：交易时间") else emptyList()).distinct()
        )
    }

    private fun refreshModelStatus() {
        val profile = llmSettings.defaultProfile()
        _uiState.update {
            it.copy(
                modelStatus = if (profile?.hasApiKey == true) {
                    "结构化文件本地解析；${profile.name} 可选做 AI 纠偏"
                } else {
                    "未配置模型，将使用本地规则"
                },
                modelReady = profile?.hasApiKey == true
            )
        }
    }

    private data class ParsedWithReview(
        val expense: ParsedExpense,
        val sourceReference: String,
        val warnings: List<String>
    )

    companion object {
        private const val EDITOR_TIME_PATTERN = "yyyy-MM-dd HH:mm"
        private const val SUCCESS_FEEDBACK_MILLIS = 1_200L
        private val FULL_DATE_TIME_PATTERN = Regex(
            """\d{4}[-/年]\d{1,2}[-/月]\d{1,2}[日\s]+\d{1,2}:\d{2}"""
        )

        fun formatEditorTime(time: Long): String =
            SimpleDateFormat(EDITOR_TIME_PATTERN, Locale.CHINA).format(Date(time))

        fun parseEditorTime(value: String): Long? = runCatching {
            SimpleDateFormat(EDITOR_TIME_PATTERN, Locale.CHINA).apply { isLenient = false }
                .parse(value.trim())?.time
        }.getOrNull()
    }
}
