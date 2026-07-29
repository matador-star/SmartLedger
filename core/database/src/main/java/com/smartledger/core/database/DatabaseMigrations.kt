package com.smartledger.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 方法描述:Room 版本迁移（保留历史数据，禁止破坏性升级）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.1      新增 1→2 direction 列迁移
 * 2026/7/22    liujunjie   v1.3.0      新增 2→3 productName + 支付方式种子表
 */
object DatabaseMigrations {

    /**
     * 方法描述:v1→v2：expenses 增加 direction，默认出账
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.1      新增迁移
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE expenses ADD COLUMN direction TEXT NOT NULL DEFAULT 'EXPENSE'"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_expenses_direction ON expenses(direction)"
            )
        }
    }

    /**
     * 方法描述:v2→v3：expenses 增加 productName；确保 payment_sources 表存在
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增迁移
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE expenses ADD COLUMN productName TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payment_sources (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    enabled INTEGER NOT NULL,
                    priority INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    /**
     * 方法描述:v3→v4：expenses 增加 payMethodLabel 用于自定义支付方式回显
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增迁移
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE expenses ADD COLUMN payMethodLabel TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                """
                UPDATE expenses SET payMethodLabel = CASE payMethod
                    WHEN 'WECHAT' THEN '微信'
                    WHEN 'ALIPAY' THEN '支付宝'
                    WHEN 'BANK_CARD' THEN '银行卡'
                    WHEN 'HUABEI' THEN '花呗'
                    WHEN 'CREDIT_BUY' THEN '信用购'
                    WHEN 'CREDIT_CARD' THEN '信用卡'
                    WHEN 'CASH' THEN '现金'
                    ELSE '其他'
                END
                WHERE payMethodLabel = '' OR payMethodLabel IS NULL
                """.trimIndent()
            )
        }
    }

    /**
     * v4→v5：拆分资金方向与交易业务类型，历史数据按方向初始化。
     *
     * @author liujunjie
     * @since 2026/7/29
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE expenses ADD COLUMN transactionType TEXT NOT NULL DEFAULT 'PURCHASE'"
            )
            db.execSQL(
                "UPDATE expenses SET transactionType = CASE WHEN direction = 'INCOME' THEN 'OTHER' ELSE 'PURCHASE' END"
            )
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
