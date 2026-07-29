package com.smartledger.app.privacy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** 脱敏不得隐式截断批量账单内容。 @author liujunjie */
class PrivacyRedactorTest {

    @Test
    fun `redacts sensitive values without truncating document`() {
        val source = "手机号 13812345678\n" + "账单明细\n".repeat(1_000)

        val redacted = PrivacyRedactor.redact(source)

        assertEquals(source.length, redacted.length)
        assertFalse(redacted.contains("13812345678"))
    }
}
