package com.smartledger.app.llm

import kotlin.test.Test
import kotlin.test.assertEquals

/** 结构化账单纠偏批次策略回归测试。 @author liujunjie */
class LlmReceiptClientTest {
    @Test
    fun `292 structured entries use three correction requests`() {
        val batches = buildStructuredCorrectionBatches(List(292) { it })

        assertEquals(listOf(100, 100, 92), batches.map(List<Int>::size))
    }
}
