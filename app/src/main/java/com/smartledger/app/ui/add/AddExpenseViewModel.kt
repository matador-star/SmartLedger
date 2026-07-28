package com.smartledger.app.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.database.CatalogRepository
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 方法描述:手动记账表单状态
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增状态
 */
data class AddExpenseForm(
    val amountYuan: String = "",
    val merchant: String = "",
    val categoryId: String = "food",
    val payMethod: PayMethod = PayMethod.CASH,
    val payMethodId: String = PayMethod.CASH.name,
    val payMethodLabel: String = PayMethod.CASH.label,
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val note: String = "",
    val error: String? = null,
    val saved: Boolean = false
)

/**
 * 方法描述:手动记账 ViewModel
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 ViewModel
 */
@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    private val catalogRepository: CatalogRepository
) : ViewModel() {

    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val paymentSources: StateFlow<List<PaymentSourceEntity>> = catalogRepository.observePaymentSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(AddExpenseForm())
    val form: StateFlow<AddExpenseForm> = _form.asStateFlow()

    /**
     * 方法描述:更新金额（元，展示输入）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun onAmountChange(value: String) {
        _form.update { it.copy(amountYuan = value.filter { ch -> ch.isDigit() || ch == '.' }, error = null) }
    }

    /**
     * 方法描述:更新商户名称
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun onMerchantChange(value: String) {
        _form.update { it.copy(merchant = value, error = null) }
    }

    /**
     * 方法描述:更新分类
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun onCategoryChange(categoryId: String) {
        _form.update { it.copy(categoryId = categoryId) }
    }

    /**
     * 方法描述:更新支付方式
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun onPaymentSourceChange(source: PaymentSourceEntity) {
        _form.update {
            it.copy(
                payMethod = catalogRepository.toPayMethod(source.id),
                payMethodId = source.id,
                payMethodLabel = source.name
            )
        }
    }

    /**
     * 方法描述:更新出入账方向
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.0      新增方法
     */
    fun onDirectionChange(direction: TransactionDirection) {
        _form.update { it.copy(direction = direction) }
    }

    /**
     * 方法描述:更新备注
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun onNoteChange(value: String) {
        _form.update { it.copy(note = value) }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addCategory(name) }
                .onSuccess { category -> _form.update { it.copy(categoryId = category.id) } }
                .onFailure { error -> _form.update { it.copy(error = error.message ?: "新增分类失败") } }
        }
    }

    fun addPaymentSource(name: String) {
        viewModelScope.launch {
            runCatching { catalogRepository.addPaymentSource(name) }
                .onSuccess(::onPaymentSourceChange)
                .onFailure { error -> _form.update { it.copy(error = error.message ?: "新增支付方式失败") } }
        }
    }

    /**
     * 方法描述:校验并保存手动记账（元转分入库）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun save() {
        val current = _form.value
        viewModelScope.launch {
            try {
                require(current.merchant.isNotBlank()) { "请填写商户" }
                val fen = MoneyUtils.yuanToFen(current.amountYuan)
                require(fen > 0) { "金额必须大于 0" }
                repository.addManualExpense(
                    amountFen = fen,
                    merchant = current.merchant,
                    categoryId = current.categoryId,
                    payMethod = current.payMethod,
                    payMethodId = current.payMethodId,
                    payMethodLabel = current.payMethodLabel,
                    note = current.note,
                    direction = current.direction
                )
                _form.update { it.copy(saved = true) }
            } catch (e: Exception) {
                _form.update { it.copy(error = e.message ?: "保存失败") }
            }
        }
    }
}
