package com.smartledger.app.collector

import kotlin.test.Test
import kotlin.test.assertEquals

/** 银行短信发送方与银行 App 必须映射到同一去重机构。 @author liujunjie */
class CollectorPackagesTest {

    @Test
    fun `maps CMB sms and app into same correlation group`() {
        assertEquals("bank:cmb", CollectorPackages.correlationGroup("95555"))
        assertEquals("bank:cmb", CollectorPackages.correlationGroup("cmb.pb"))
        assertEquals("bank:cmb", CollectorPackages.correlationGroup("招商银行信用卡"))
    }
}
