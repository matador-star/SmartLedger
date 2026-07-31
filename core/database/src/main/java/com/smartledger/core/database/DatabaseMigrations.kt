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

    /** v5→v6：保留原币金额，并增加人民币换算金额与汇率信息。 @author liujunjie */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE expenses ADD COLUMN convertedAmountFen INTEGER")
            db.execSQL("ALTER TABLE expenses ADD COLUMN exchangeRateToCny REAL")
            db.execSQL("ALTER TABLE expenses ADD COLUMN exchangeRateDate TEXT")
            db.execSQL(
                "UPDATE expenses SET convertedAmountFen = amountFen, exchangeRateToCny = 1.0 WHERE currency = 'CNY'"
            )
            // 修正旧解析器已按人民币“分”落库的日元/韩元记录；两种币种均使用 0 位小数。
            db.execSQL(
                """
                UPDATE expenses
                SET currency = 'JPY', amountFen = amountFen / 100,
                    convertedAmountFen = NULL, exchangeRateToCny = NULL
                WHERE currency = 'CNY'
                  AND (UPPER(rawData) LIKE '%JPY%' OR rawData LIKE '%日元%' OR rawData LIKE '%日币%' OR rawData LIKE '%円%')
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE expenses
                SET currency = 'KRW', amountFen = amountFen / 100,
                    convertedAmountFen = NULL, exchangeRateToCny = NULL
                WHERE currency = 'CNY'
                  AND (UPPER(rawData) LIKE '%KRW%' OR rawData LIKE '%韩元%' OR rawData LIKE '%韩币%')
                """.trimIndent()
            )
            // 其余常见两位小数外币只需恢复币种，原 amountFen 数值仍是正确的最小单位。
            listOf(
                "USD" to listOf("USD", "美元", "美金"),
                "EUR" to listOf("EUR", "欧元"),
                "GBP" to listOf("GBP", "英镑"),
                "HKD" to listOf("HKD", "港币", "港元"),
                "AUD" to listOf("AUD", "澳元", "澳币"),
                "CAD" to listOf("CAD", "加元", "加币"),
                "SGD" to listOf("SGD", "新加坡元", "新币"),
                "THB" to listOf("THB", "泰铢")
            ).forEach { (currency, markers) ->
                val conditions = markers.joinToString(" OR ") { marker ->
                    if (marker.all(Char::isLetter)) "UPPER(rawData) LIKE '%$marker%'" else "rawData LIKE '%$marker%'"
                }
                db.execSQL(
                    "UPDATE expenses SET currency = '$currency', convertedAmountFen = NULL, " +
                        "exchangeRateToCny = NULL WHERE currency = 'CNY' AND ($conditions)"
                )
            }
            // 仅清理严格命中的历史跨来源副本：同额/同币种/同方向/同支付方式，交易时间差不超过 20 秒。
            db.execSQL(
                """
                CREATE TEMP TABLE cross_source_duplicates AS
                SELECT sms.id AS duplicateId, page.id AS keeperId
                FROM expenses sms
                JOIN expenses page
                  ON sms.amountFen = page.amountFen
                 AND sms.currency = page.currency
                 AND sms.direction = page.direction
                 AND sms.payMethod = page.payMethod
                 AND ABS(sms.transactionTime - page.transactionTime) <= 20000
                WHERE sms.source = 'SMS'
                  AND page.source IN ('NOTIFICATION', 'ACCESSIBILITY')
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE raw_transactions
                SET expenseId = (
                    SELECT keeperId FROM cross_source_duplicates
                    WHERE duplicateId = raw_transactions.expenseId LIMIT 1
                )
                WHERE expenseId IN (SELECT duplicateId FROM cross_source_duplicates)
                """.trimIndent()
            )
            db.execSQL("DELETE FROM expenses WHERE id IN (SELECT duplicateId FROM cross_source_duplicates)")
            db.execSQL("DROP TABLE cross_source_duplicates")
        }
    }

    /** v6→v7：保留用户删除自动账单的意图，阻止旧通知再次恢复。 @author liujunjie */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS dismissed_expenses (
                    expenseId TEXT NOT NULL PRIMARY KEY,
                    amountFen INTEGER NOT NULL,
                    currency TEXT NOT NULL,
                    merchantKey TEXT NOT NULL,
                    direction TEXT NOT NULL,
                    transactionTime INTEGER NOT NULL,
                    externalTxnId TEXT,
                    dismissedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_dismissed_expenses_externalTxnId ON dismissed_expenses(externalTxnId)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_dismissed_expenses_amountFen_currency_direction_transactionTime " +
                    "ON dismissed_expenses(amountFen, currency, direction, transactionTime)"
            )
        }
    }

    /** v7→v8：增加加密的大模型请求审计日志。 @author liujunjie */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS llm_request_logs (
                    id TEXT NOT NULL PRIMARY KEY,
                    profileId TEXT NOT NULL,
                    profileName TEXT NOT NULL,
                    model TEXT NOT NULL,
                    operation TEXT NOT NULL,
                    requestedAt INTEGER NOT NULL,
                    durationMs INTEGER NOT NULL,
                    success INTEGER NOT NULL,
                    encryptedPrompt TEXT NOT NULL,
                    encryptedResponse TEXT NOT NULL,
                    encryptedError TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_llm_request_logs_requestedAt ON llm_request_logs(requestedAt)")
        }
    }

    /** v8→v9：账单可保留但由用户排除出收支统计。 @author liujunjie */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE expenses ADD COLUMN excludedFromStatistics INTEGER NOT NULL DEFAULT 0"
            )
            // PURCHASE/FEE 在领域规则中必为支出，修复旧模型曾覆盖方向产生的明确误判。
            db.execSQL(
                "UPDATE expenses SET direction = 'EXPENSE' " +
                    "WHERE direction = 'INCOME' AND transactionType IN ('PURCHASE', 'FEE')"
            )
            db.execSQL(
                """
                CREATE TEMP TABLE v9_file_auto_duplicates AS
                SELECT auto.id AS duplicateId,
                       (
                           SELECT file.id FROM expenses file
                           WHERE file.source IN ('FILE_RULE', 'FILE_LLM')
                             AND file.amountFen = auto.amountFen
                             AND file.currency = auto.currency
                             AND file.direction = auto.direction
                             AND ABS(file.transactionTime - auto.transactionTime) <= 15000
                           ORDER BY file.createTime ASC, file.id ASC
                           LIMIT 1
                       ) AS keeperId
                FROM expenses auto
                WHERE auto.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                  AND EXISTS (
                      SELECT 1 FROM expenses file
                      WHERE file.source IN ('FILE_RULE', 'FILE_LLM')
                        AND file.amountFen = auto.amountFen
                        AND file.currency = auto.currency
                        AND file.direction = auto.direction
                        AND ABS(file.transactionTime - auto.transactionTime) <= 15000
                  )
                """.trimIndent()
            )
            rebindAndDeleteDuplicates(db, "v9_file_auto_duplicates")

            db.execSQL(
                """
                CREATE TEMP TABLE v9_auto_duplicates AS
                SELECT later.id AS duplicateId,
                       (
                           SELECT first.id FROM expenses first
                           WHERE first.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                             AND first.amountFen = later.amountFen
                             AND first.currency = later.currency
                             AND first.direction = later.direction
                             AND ABS(first.transactionTime - later.transactionTime) <= 15000
                             AND (first.createTime < later.createTime OR
                                  (first.createTime = later.createTime AND first.id < later.id))
                             AND NOT EXISTS (
                                 SELECT 1 FROM expenses prior
                                 WHERE prior.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                                   AND prior.amountFen = first.amountFen
                                   AND prior.currency = first.currency
                                   AND prior.direction = first.direction
                                   AND ABS(prior.transactionTime - first.transactionTime) <= 15000
                                   AND (prior.createTime < first.createTime OR
                                        (prior.createTime = first.createTime AND prior.id < first.id))
                             )
                           ORDER BY first.createTime ASC, first.id ASC
                           LIMIT 1
                       ) AS keeperId
                FROM expenses later
                WHERE later.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                  AND EXISTS (
                      SELECT 1 FROM expenses first
                      WHERE first.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                        AND first.amountFen = later.amountFen
                        AND first.currency = later.currency
                        AND first.direction = later.direction
                        AND ABS(first.transactionTime - later.transactionTime) <= 15000
                        AND (first.createTime < later.createTime OR
                             (first.createTime = later.createTime AND first.id < later.id))
                        AND NOT EXISTS (
                            SELECT 1 FROM expenses prior
                            WHERE prior.source IN ('NOTIFICATION', 'SMS', 'ACCESSIBILITY')
                              AND prior.amountFen = first.amountFen
                              AND prior.currency = first.currency
                              AND prior.direction = first.direction
                              AND ABS(prior.transactionTime - first.transactionTime) <= 15000
                              AND (prior.createTime < first.createTime OR
                                   (prior.createTime = first.createTime AND prior.id < first.id))
                        )
                  )
                """.trimIndent()
            )
            rebindAndDeleteDuplicates(db, "v9_auto_duplicates")
        }
    }

    /** 将重复账单的原始证据改绑到保留项后删除副本。 @author liujunjie */
    private fun rebindAndDeleteDuplicates(db: SupportSQLiteDatabase, tableName: String) {
        db.execSQL(
            """
            UPDATE raw_transactions
            SET expenseId = (
                SELECT keeperId FROM $tableName
                WHERE duplicateId = raw_transactions.expenseId LIMIT 1
            )
            WHERE expenseId IN (SELECT duplicateId FROM $tableName)
            """.trimIndent()
        )
        db.execSQL("DELETE FROM expenses WHERE id IN (SELECT duplicateId FROM $tableName)")
        db.execSQL("DROP TABLE $tableName")
    }

    val ALL = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
        MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9
    )
}
