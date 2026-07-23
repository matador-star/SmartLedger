package com.smartledger.core.database

import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.PayMethod

/**
 * 方法描述:默认支付方式种子
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增种子
 */
object PaymentSourceSeed {

    /**
     * 方法描述:生成默认支付方式列表
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun defaults(): List<PaymentSourceEntity> {
        return PayMethod.entries.mapIndexed { index, method ->
            PaymentSourceEntity(
                id = method.name,
                name = method.label,
                enabled = true,
                priority = index
            )
        }
    }
}
