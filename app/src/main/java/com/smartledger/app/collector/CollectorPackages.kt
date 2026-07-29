package com.smartledger.app.collector

/**
 * 方法描述:采集目标应用包名常量（支付 App + 短信 App）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增常量
 * 2026/7/21    liujunjie   v1.0.1      增加短信 App 包名
 * 2026/7/22    liujunjie   v1.2.1      扩充常用支付/电商/银行包名
 */
object CollectorPackages {

    const val WECHAT = "com.tencent.mm"
    const val ALIPAY = "com.eg.android.AlipayGphone"
    const val MEITUAN = "com.sankuai.meituan"
    const val JD = "com.jingdong.app.mall"

    /** 有支付成功页、适合无障碍监听的常用 App */
    val ACCESSIBILITY_PACKAGES = setOf(
        WECHAT,
        ALIPAY,
        MEITUAN,
        "com.sankuai.meituan.takeoutnew",
        JD,
        "com.jd.jrapp",
        "com.unionpay",
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.aweme.lite",
        "com.xunmeng.pinduoduo",
        "com.taobao.taobao",
        "com.tmall.wireless",
        "me.ele",
        "com.dianping.v1",
        "com.tencent.mobileqq",
        "com.smile.gifmaker",
        "com.kuaishou.nebula",
        "com.achievo.vipshop",
        "com.baidu.wallet",
        "com.huawei.wallet",
        "com.mipay.wallet",
        "cmb.pb",
        "com.cmbchina.ccd.pluto.cmbActivity",
        "com.icbc",
        "com.android.bankabc",
        "com.chinamworld.bocmbci",
        "com.chinamworld.main",
        "com.ccb.longjiLife",
        "com.bankcomm.Bankcomm",
        "com.yitong.mbank.psbc",
        "cn.com.spdb.mobilebank.per",
        "com.pingan.paces.ccms",
        "com.ecitic.bank.mobile",
        "cn.com.cmbc.newmbank",
        "com.cib.cibmb",
        "com.cebbank.mobile.cemb",
        "com.csii.zgbank"
    )

    val BANK_PACKAGES = setOf(
        "com.icbc",
        "com.android.bankabc",
        "com.chinamworld.bocmbci",
        "com.cmbchina.ccd.pluto.cmbActivity",
        "com.chinamworld.main",
        "com.ccb.longjiLife",
        "cmb.pb",
        "com.bankcomm.Bankcomm",
        "com.yitong.mbank.psbc",
        "cn.com.spdb.mobilebank.per",
        "com.pingan.paces.ccms",
        "com.ecitic.bank.mobile",
        "cn.com.cmbc.newmbank",
        "com.cib.cibmb",
        "com.cebbank.mobile.cemb",
        "com.csii.zgbank",
        "com.unionpay"
    )

    /** 短信类通知（用户说的「短信通知」常走这里，而非 SMS_RECEIVED） */
    val SMS_APP_PACKAGES = setOf(
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.android.messaging",
        "com.miui.sms",
        "com.xiaomi.mms",
        "com.tencent.qqpimsecure",
        "com.android.providers.telephony"
    )

    val ALL_MONITORED = ACCESSIBILITY_PACKAGES + BANK_PACKAGES + SMS_APP_PACKAGES

    /**
     * 方法描述:判断包名是否在监控列表
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Boolean
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      支持前缀与短信 App
     * 2026/7/22    liujunjie   v1.2.1      纳入无障碍包名集合
     */
    fun isMonitored(packageName: String): Boolean {
        if (packageName in ALL_MONITORED) return true
        if (ACCESSIBILITY_PACKAGES.any { packageName.startsWith(it) }) return true
        if (BANK_PACKAGES.any { packageName.startsWith(it) }) return true
        if (SMS_APP_PACKAGES.any { packageName.startsWith(it) }) return true
        if (packageName.contains("mms", ignoreCase = true)) return true
        if (packageName.contains("messaging", ignoreCase = true)) return true
        return false
    }

    /**
     * 方法描述:判断是否为无障碍监听目标 App
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Boolean
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.1      新增方法
     */
    fun isAccessibilityTarget(packageName: String): Boolean {
        return packageName in ACCESSIBILITY_PACKAGES ||
            ACCESSIBILITY_PACKAGES.any { packageName.startsWith(it) }
    }

    /**
     * 方法描述:判断是否为短信类 App 通知
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21 java.lang.Boolean
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun isSmsApp(packageName: String): Boolean {
        return SMS_APP_PACKAGES.any { packageName.startsWith(it) } ||
            packageName.contains("mms", ignoreCase = true) ||
            packageName.contains("messaging", ignoreCase = true)
    }

    /** 将银行 App 包名与短信发送方归一到同一机构，供跨来源去重。 @author liujunjie */
    fun correlationGroup(source: String): String {
        val value = source.lowercase()
        return when {
            value.contains("95555") || value.contains("招商") || value.contains("cmb.pb") ||
                value.contains("cmbchina") -> "bank:cmb"
            value.contains("95588") || value.contains("工商") || value.contains("com.icbc") -> "bank:icbc"
            value.contains("95533") || value.contains("建设") || value.contains("ccb") -> "bank:ccb"
            value.contains("95599") || value.contains("农业") || value.contains("bankabc") -> "bank:abc"
            value.contains("95566") || value.contains("中国银行") || value.contains("chinamworld") -> "bank:boc"
            value.contains("95559") || value.contains("交通银行") || value.contains("bankcomm") -> "bank:bocom"
            value.contains("95528") || value.contains("浦发") || value.contains("spdb") -> "bank:spdb"
            value.contains("95511") || value.contains("平安") || value.contains("pingan") -> "bank:pingan"
            else -> source
        }
    }
}
