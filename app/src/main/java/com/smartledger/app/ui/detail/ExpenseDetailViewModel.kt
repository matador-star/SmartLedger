package com.smartledger.app.ui.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.app.currency.ExchangeRateProvider
import com.smartledger.app.collector.LedgerNotifications
import com.smartledger.core.database.CatalogRepository
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.Expense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class ExpenseDetailUiState(
    val expense: Expense? = null,
    val categories: List<Category> = emptyList(),
    val paymentSources: List<PaymentSourceEntity> = emptyList(),
    val amountYuan: String = "",
    val currency: String = "CNY",
    val convertedAmountYuan: String = "",
    val exchangeRateToCny: Double? = 1.0,
    val exchangeRateDate: String? = null,
    val exchangeRateLoading: Boolean = false,
    val merchant: String = "",
    val productName: String = "",
    val dateText: String = "",
    val timeOfDayText: String = "",
    val hour: Int = 12,
    val minute: Int = 0,
    val transactionTime: Long = System.currentTimeMillis(),
    val categoryId: String = "other",
    val payMethod: PayMethod = PayMethod.CASH,
    val payMethodId: String = PayMethod.CASH.name,
    val payMethodLabel: String = PayMethod.CASH.label,
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val excludedFromStatistics: Boolean = false,
    val note: String = "",
    val message: String = "",
    val saved: Boolean = false,
    val deleted: Boolean = false
)

/**
 * 方法描述:账单明细 ViewModel
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.4.0      日期时间选择与支付方式回显
 */
@HiltViewModel
class ExpenseDetailViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    private val catalogRepository: CatalogRepository,
    private val exchangeRateProvider: ExchangeRateProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExpenseDetailUiState())
    val uiState: StateFlow<ExpenseDetailUiState> = _uiState.asStateFlow()
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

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

    /**
     * 方法描述:加载账单到编辑表单
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      更新方法
     */
    fun load(expenseId: String) {
        viewModelScope.launch {
            val expense = repository.getExpenseById(expenseId)
            val t = expense?.transactionTime ?: System.currentTimeMillis()
            val cal = Calendar.getInstance().apply { timeInMillis = t }
            _uiState.update {
                it.copy(
                    expense = expense,
                    amountYuan = expense?.let { e ->
                        CurrencyUtils.minorToMajorText(e.amountFen, e.currency)
                    }.orEmpty(),
                    currency = expense?.currency ?: "CNY",
                    convertedAmountYuan = expense?.convertedAmountFen?.let(MoneyUtils::fenToYuanText).orEmpty(),
                    exchangeRateToCny = expense?.exchangeRateToCny,
                    exchangeRateDate = expense?.exchangeRateDate,
                    merchant = expense?.merchant.orEmpty(),
                    productName = expense?.productName.orEmpty(),
                    dateText = dateFmt.format(Date(t)),
                    timeOfDayText = timeFmt.format(Date(t)),
                    hour = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE),
                    transactionTime = t,
                    categoryId = expense?.categoryId ?: "other",
                    payMethod = expense?.payMethod ?: PayMethod.CASH,
                    payMethodId = expense?.payMethodId ?: PayMethod.CASH.name,
                    payMethodLabel = expense?.payMethodLabel ?: PayMethod.CASH.label,
                    direction = expense?.direction ?: TransactionDirection.EXPENSE,
                    excludedFromStatistics = expense?.excludedFromStatistics ?: false,
                    note = expense?.note.orEmpty()
                )
            }
            if (expense != null && expense.currency != "CNY" && expense.convertedAmountFen == null) {
                refreshExchangeRate()
            }
        }
    }

    fun onAmountChange(value: String) {
        val cleaned = value.filter { ch -> ch.isDigit() || ch == '.' }
        _uiState.update {
            it.copy(
                amountYuan = cleaned,
                convertedAmountYuan = if (it.currency == "CNY") cleaned else it.convertedAmountYuan
            )
        }
    }

    fun onCurrencyChange(currency: String) {
        _uiState.update { it.copy(currency = currency, convertedAmountYuan = "", message = "") }
        refreshExchangeRate()
    }

    fun refreshExchangeRate() {
        val current = _uiState.value
        val amountMinor = runCatching {
            CurrencyUtils.majorToMinor(current.amountYuan, current.currency)
        }.getOrNull() ?: return
        if (current.currency == "CNY") {
            _uiState.update {
                it.copy(
                    convertedAmountYuan = CurrencyUtils.minorToMajorText(amountMinor, "CNY"),
                    exchangeRateToCny = 1.0,
                    exchangeRateDate = null
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exchangeRateLoading = true, message = "正在获取交易日汇率…") }
            val conversion = exchangeRateProvider.convertToCny(
                amountMinor,
                current.currency,
                current.transactionTime
            )
            _uiState.update {
                if (conversion == null) {
                    it.copy(
                        exchangeRateLoading = false,
                        convertedAmountYuan = "",
                        exchangeRateToCny = null,
                        exchangeRateDate = null,
                        message = "暂时无法取得汇率，原币金额会保存但不计入人民币统计"
                    )
                } else {
                    it.copy(
                        exchangeRateLoading = false,
                        convertedAmountYuan = MoneyUtils.fenToYuanText(conversion.amountCnyFen),
                        exchangeRateToCny = conversion.rate,
                        exchangeRateDate = conversion.rateDate,
                        message = "参考汇率日期 ${conversion.rateDate}"
                    )
                }
            }
        }
    }

    fun onMerchantChange(value: String) = _uiState.update { it.copy(merchant = value) }
    fun onProductChange(value: String) = _uiState.update { it.copy(productName = value) }
    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }
    fun onCategoryChange(categoryId: String) = _uiState.update { it.copy(categoryId = categoryId) }
    fun onDirectionChange(direction: TransactionDirection) =
        _uiState.update { it.copy(direction = direction) }

    /** 用户可保留账单凭证但把它排除出所有收支统计。 @author liujunjie */
    fun onExcludedFromStatisticsChange(excluded: Boolean) =
        _uiState.update { it.copy(excludedFromStatistics = excluded) }

    fun onPaymentSourceChange(sourceId: String, sourceName: String) {
        _uiState.update {
            it.copy(
                payMethodId = sourceId,
                payMethodLabel = sourceName,
                payMethod = catalogRepository.toPayMethod(sourceId)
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
                .onSuccess { source -> onPaymentSourceChange(source.id, source.name) }
                .onFailure { error -> _uiState.update { it.copy(message = error.message ?: "新增支付方式失败") } }
        }
    }

    /**
     * 方法描述:更新日期（保留原时分）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun onDatePicked(millis: Long) {
        val cal = Calendar.getInstance().apply { timeInMillis = _uiState.value.transactionTime }
        val picked = Calendar.getInstance().apply { timeInMillis = millis }
        cal.set(Calendar.YEAR, picked.get(Calendar.YEAR))
        cal.set(Calendar.MONTH, picked.get(Calendar.MONTH))
        cal.set(Calendar.DAY_OF_MONTH, picked.get(Calendar.DAY_OF_MONTH))
        val t = cal.timeInMillis
        _uiState.update {
            it.copy(
                transactionTime = t,
                dateText = dateFmt.format(Date(t))
            )
        }
    }

    /**
     * 方法描述:更新时分（保留原日期）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun onTimePicked(hour: Int, minute: Int) {
        val cal = Calendar.getInstance().apply { timeInMillis = _uiState.value.transactionTime }
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val t = cal.timeInMillis
        _uiState.update {
            it.copy(
                transactionTime = t,
                hour = hour,
                minute = minute,
                timeOfDayText = timeFmt.format(Date(t))
            )
        }
    }

    /**
     * 方法描述:保存编辑后的账单
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      保存支付方式标签
     */
    fun save() {
        val current = _uiState.value
        val id = current.expense?.id ?: return
        viewModelScope.launch {
            try {
                val fen = CurrencyUtils.majorToMinor(current.amountYuan, current.currency)
                require(fen > 0) { "金额必须大于 0" }
                require(current.merchant.isNotBlank()) { "商户不能为空" }
                repository.updateExpense(
                    id = id,
                    amountFen = fen,
                    currency = current.currency,
                    convertedAmountFen = current.convertedAmountYuan.takeIf { it.isNotBlank() }
                        ?.let(MoneyUtils::yuanToFen),
                    exchangeRateToCny = current.exchangeRateToCny,
                    exchangeRateDate = current.exchangeRateDate,
                    merchant = current.merchant,
                    categoryId = current.categoryId,
                    payMethod = current.payMethod,
                    note = current.note,
                    transactionTime = current.transactionTime,
                    direction = current.direction,
                    productName = current.productName,
                    payMethodId = current.payMethodId,
                    payMethodLabel = current.payMethodLabel,
                    excludedFromStatistics = current.excludedFromStatistics
                )
                _uiState.update {
                    it.copy(
                        expense = repository.getExpenseById(id),
                        message = "已保存",
                        saved = true
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(message = e.message ?: "保存失败") }
            }
        }
    }

    fun delete() {
        val id = _uiState.value.expense?.id ?: return
        viewModelScope.launch {
            repository.deleteExpense(id)
            LedgerNotifications.cancelEntry(context, id)
            _uiState.update { it.copy(deleted = true) }
        }
    }
}
