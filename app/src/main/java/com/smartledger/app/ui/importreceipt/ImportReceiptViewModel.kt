package com.smartledger.app.ui.importreceipt

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmProviderPreset
import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.ocr.MlKitOcrEngine
import com.smartledger.app.ocr.RuleBasedReceiptParser
import com.smartledger.app.settings.ParseStrategy
import com.smartledger.app.settings.ParseStrategySettings
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.database.CatalogRepository
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class ImportParseMode {
    RULE,
    LLM
}

data class ImportUiState(
    val mode: ImportParseMode = ImportParseMode.LLM,
    val ocrText: String = "",
    val amountYuan: String = "",
    val merchant: String = "",
    val productName: String = "",
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val payMethod: PayMethod = PayMethod.OTHER,
    val payMethodId: String = PayMethod.OTHER.name,
    val payMethodLabel: String = PayMethod.OTHER.label,
    val categoryId: String = "other",
    val categories: List<Category> = emptyList(),
    val paymentSources: List<PaymentSourceEntity> = emptyList(),
    val note: String = "",
    val confidence: Int = 0,
    val loading: Boolean = false,
    val message: String = "",
    val saved: Boolean = false,
    val hasPreview: Boolean = false,
    val multiCount: Int = 1
)

/**
 * 方法描述:截图导入 ViewModel（默认大模型策略，未配则规则）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增 ViewModel
 * 2026/7/22    liujunjie   v1.3.0      策略默认与多条入库
 */
@HiltViewModel
class ImportReceiptViewModel @Inject constructor(
    private val ocrEngine: MlKitOcrEngine,
    private val ruleParser: RuleBasedReceiptParser,
    private val llmClient: LlmReceiptClient,
    private val llmSettings: LlmSettings,
    private val parseStrategySettings: ParseStrategySettings,
    private val repository: ExpenseRepository,
    private val catalogRepository: CatalogRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ImportUiState(
            mode = if (parseStrategySettings.preferred == ParseStrategy.LLM) {
                ImportParseMode.LLM
            } else {
                ImportParseMode.RULE
            }
        )
    )
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private var lastBitmap: Bitmap? = null
    private var lastParsed: ParsedExpense? = null
    private var lastParsedList: List<ParsedExpense> = emptyList()

    init {
        viewModelScope.launch {
            catalogRepository.observeCategories().collect { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
        viewModelScope.launch {
            catalogRepository.observePaymentSources().collect { sources ->
                _uiState.update { it.copy(paymentSources = sources) }
            }
        }
    }

    fun setMode(mode: ImportParseMode) {
        _uiState.update { it.copy(mode = mode, message = "") }
    }

    /**
     * 方法描述:对选中截图执行解析（大模型多条兼容；失败回落规则）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.0      新增方法
     * 2026/7/22    liujunjie   v1.3.0      多条与策略回落
     */
    fun analyzeBitmap(bitmap: Bitmap) {
        lastBitmap?.recycle()
        lastBitmap = bitmap
        viewModelScope.launch {
            _uiState.update {
                it.copy(loading = true, message = "识别中…", hasPreview = true, saved = false)
            }
            try {
                val ocr = withContext(Dispatchers.Default) { ocrEngine.recognize(bitmap) }
                val list = withContext(Dispatchers.IO) {
                    when (effectiveMode()) {
                        ImportParseMode.RULE -> {
                            listOf(
                                ruleParser.parse(ocr)
                                    ?: error("规则未能识别金额，可改用大模型或手动改字段")
                            )
                        }
                        ImportParseMode.LLM -> {
                            val cfg = llmSettings.resolve()
                            require(cfg.apiKey.isNotBlank()) { "请先在设置里填写 API Key" }
                            llmClient.parseTransactions(cfg, ocr, bitmap, ExpenseSource.IMAGE_LLM)
                                ?: error("未识别到支付信息")
                        }
                    }
                }
                lastParsedList = list
                lastParsed = list.first()
                applyParsed(list.first(), ocr, list.size)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(loading = false, message = e.message ?: "识别失败")
                }
            }
        }
    }

    private fun effectiveMode(): ImportParseMode {
        val prefer = _uiState.value.mode
        if (prefer == ImportParseMode.LLM) {
            val cfg = llmSettings.resolve()
            val ok = cfg.apiKey.isNotBlank() &&
                cfg.baseUrl.isNotBlank() && cfg.model.isNotBlank()
            if (!ok) return ImportParseMode.RULE
        }
        return prefer
    }

    private fun applyParsed(parsed: ParsedExpense, ocr: String, count: Int) {
        _uiState.update {
            it.copy(
                loading = false,
                ocrText = ocr,
                amountYuan = MoneyUtils.fenToYuanText(parsed.amountFen),
                merchant = parsed.merchant,
                productName = parsed.productName,
                direction = parsed.direction,
                payMethod = parsed.payMethod,
                payMethodId = parsed.payMethodId,
                payMethodLabel = parsed.payMethodLabel,
                note = parsed.note,
                confidence = parsed.confidence,
                multiCount = count,
                message = if (count > 1) {
                    "识别到 ${count} 笔，确认后全部保存"
                } else {
                    "识别完成，请确认后保存"
                }
            )
        }
    }

    fun onAmountChange(v: String) {
        _uiState.update { it.copy(amountYuan = v.filter { c -> c.isDigit() || c == '.' }) }
    }

    fun onMerchantChange(v: String) {
        _uiState.update { it.copy(merchant = v) }
    }

    fun onProductChange(v: String) {
        _uiState.update { it.copy(productName = v) }
    }

    fun onNoteChange(v: String) {
        _uiState.update { it.copy(note = v) }
    }

    fun onDirectionChange(d: TransactionDirection) {
        _uiState.update { it.copy(direction = d) }
    }

    fun onCategoryChange(categoryId: String) {
        _uiState.update { it.copy(categoryId = categoryId) }
    }

    fun onPaymentSourceChange(source: PaymentSourceEntity) {
        _uiState.update {
            it.copy(
                payMethod = catalogRepository.toPayMethod(source.id),
                payMethodId = source.id,
                payMethodLabel = source.name
            )
        }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addCategory(name) }
                .onSuccess { category -> onCategoryChange(category.id) }
                .onFailure { error -> _uiState.update { it.copy(message = error.message ?: "新增分类失败") } }
        }
    }

    fun addPaymentSource(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addPaymentSource(name) }
                .onSuccess(::onPaymentSourceChange)
                .onFailure { error -> _uiState.update { it.copy(message = error.message ?: "新增支付方式失败") } }
        }
    }

    /**
     * 方法描述:确认保存导入账单（多条一并入库）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.0      新增方法
     * 2026/7/22    liujunjie   v1.3.0      支持多条
     */
    fun confirmSave() {
        val s = _uiState.value
        viewModelScope.launch {
            try {
                val fen = MoneyUtils.yuanToFen(s.amountYuan)
                require(fen > 0) { "金额无效" }
                require(s.merchant.isNotBlank()) { "请填写对方/商户" }
                val source = if (s.mode == ImportParseMode.LLM) {
                    ExpenseSource.IMAGE_LLM
                } else {
                    ExpenseSource.IMAGE_RULE
                }
                val first = (lastParsed ?: ParsedExpense(
                    amountFen = fen,
                    merchant = s.merchant,
                    productName = s.productName,
                    payMethod = s.payMethod,
                    payMethodId = s.payMethodId,
                    payMethodLabel = s.payMethodLabel,
                    source = source,
                    direction = s.direction,
                    transactionTime = System.currentTimeMillis(),
                    confidence = s.confidence.coerceAtLeast(60),
                    rawData = s.ocrText,
                    note = s.note
                )).copy(
                    amountFen = fen,
                    merchant = s.merchant.trim(),
                    productName = s.productName.trim(),
                    direction = s.direction,
                    payMethod = s.payMethod,
                    payMethodId = s.payMethodId,
                    payMethodLabel = s.payMethodLabel,
                    note = s.note.trim(),
                    confidence = 100
                )
                repository.ingestParsedExpense(first, categoryOverrideId = s.categoryId)
                lastParsedList.drop(1).forEach { parsed ->
                    repository.ingestParsedExpense(
                        parsed.copy(
                            payMethod = s.payMethod,
                            payMethodId = s.payMethodId,
                            payMethodLabel = s.payMethodLabel
                        ),
                        categoryOverrideId = s.categoryId
                    )
                }
                _uiState.update { it.copy(saved = true, message = "已保存 ${s.multiCount} 笔") }
            } catch (e: Exception) {
                _uiState.update { it.copy(message = e.message ?: "保存失败") }
            }
        }
    }

    fun llmHint(): String {
        val p = runCatching { LlmProviderPreset.valueOf(llmSettings.provider) }
            .getOrDefault(LlmProviderPreset.CUSTOM)
        return p.hint
    }

    override fun onCleared() {
        lastBitmap?.recycle()
        lastBitmap = null
        super.onCleared()
    }
}
