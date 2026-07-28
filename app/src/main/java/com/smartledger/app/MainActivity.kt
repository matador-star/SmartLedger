package com.smartledger.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.smartledger.app.security.AppLockManager
import com.smartledger.app.ui.navigation.SmartLedgerNavHost
import com.smartledger.app.ui.appearance.UiAppearanceSettings
import com.smartledger.app.ui.theme.SmartLedgerBackdrop
import com.smartledger.app.ui.theme.SmartLedgerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 方法描述:主 Activity，承载 Compose 导航与应用锁
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 Activity
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockManager: AppLockManager

    @Inject
    lateinit var uiAppearanceSettings: UiAppearanceSettings

    private var locked by mutableStateOf(false)

    /**
     * 方法描述:初始化边到边布局并设置主题导航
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locked = appLockManager.isLockEnabled()
        setContent {
            val appearance by uiAppearanceSettings.appearance.collectAsState()
            SmartLedgerTheme {
                SmartLedgerBackdrop(appearance = appearance) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = androidx.compose.ui.graphics.Color.Transparent
                    ) {
                        if (locked) {
                            AppLockScreen(
                                onBiometric = { showBiometricPrompt() }
                            )
                        } else {
                            SmartLedgerNavHost()
                        }
                    }
                }
            }
        }
    }

    private var hasBeenPaused = false

    /**
     * 方法描述:进入后台时标记，用于恢复时触发应用锁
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
    override fun onPause() {
        super.onPause()
        hasBeenPaused = true
    }

    /**
     * 方法描述:恢复前台时重新检查应用锁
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
    override fun onResume() {
        super.onResume()
        if (hasBeenPaused && appLockManager.isLockEnabled()) {
            locked = true
            if (appLockManager.isBiometricEnabled()) {
                showBiometricPrompt()
            }
        }
    }

    private fun showBiometricPrompt() {
        val canAuth = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
        if (!canAuth || !appLockManager.isBiometricEnabled()) return
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    locked = false
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("解锁智能记账")
                .setSubtitle("使用指纹或面容验证")
                .setNegativeButtonText("取消")
                .build()
        )
    }
}

@Composable
private fun AppLockScreen(
    onBiometric: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("需要生物识别", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text("使用指纹或面容验证后继续", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBiometric) { Text("开始验证") }
    }
}
