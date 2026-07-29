package com.smartledger.app

import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.lifecycle.ViewModel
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

    private val lockSession: AppLockSessionViewModel by viewModels()
    private var promptInFlight = false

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
        if (!lockSession.initialized) {
            lockSession.initialized = true
            lockSession.locked = appLockManager.isLockEnabled()
        }
        setContent {
            val appearance by uiAppearanceSettings.appearance.collectAsState()
            SmartLedgerTheme {
                SmartLedgerBackdrop(appearance = appearance) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = androidx.compose.ui.graphics.Color.Transparent
                    ) {
                        if (lockSession.locked) {
                            AppLockScreen(
                                onBiometric = { showBiometricPrompt() },
                                onOpenSystemSettings = { openBiometricEnrollment() }
                            )
                        } else {
                            SmartLedgerNavHost()
                        }
                    }
                }
            }
        }
    }

    /**
     * 记录真正离开前台的时间；短暂系统弹窗不会立即触发重复验证。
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
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lockSession.backgroundedAtMillis = SystemClock.elapsedRealtime()
        }
    }

    /**
     * 超过三分钟回到前台时重新上锁。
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
    override fun onStart() {
        super.onStart()
        val lockEnabled = appLockManager.isLockEnabled()
        val needsRelock = lockSession.backgroundedAtMillis?.let {
            SystemClock.elapsedRealtime() - it >= REAUTHENTICATION_INTERVAL_MILLIS
        } == true
        lockSession.backgroundedAtMillis = null
        when {
            !lockEnabled -> lockSession.locked = false
            needsRelock -> lockSession.locked = true
        }
    }

    /** 冷启动或超时回前台后，页面可交互时自动拉起系统验证。 @author liujunjie */
    override fun onResume() {
        super.onResume()
        if (lockSession.locked && appLockManager.isBiometricEnabled()) {
            window.decorView.post { showBiometricPrompt() }
        }
    }

    private fun supportedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        }

    /** 使用系统生物识别弹窗完成解锁，防止同一生命周期重复拉起。 @author liujunjie */
    private fun showBiometricPrompt() {
        if (promptInFlight) return
        if (!appLockManager.isBiometricEnabled()) {
            lockSession.locked = false
            return
        }
        val authenticators = supportedAuthenticators()
        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
        if (!canAuth) return
        promptInFlight = true
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptInFlight = false
                    lockSession.locked = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptInFlight = false
                }

                override fun onAuthenticationFailed() {
                    // 系统弹窗仍保持展示，只需等待下一次指纹或凭据输入。
                }
            }
        )
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁智能记账")
            .setSubtitle("验证指纹或系统解锁凭据")
            .setAllowedAuthenticators(authenticators)
        if (Build.VERSION.SDK_INT < 30) infoBuilder.setNegativeButtonText("取消")
        prompt.authenticate(infoBuilder.build())
    }

    /** 打开系统录入页，避免用户更换指纹后无法恢复应用锁。 @author liujunjie */
    private fun openBiometricEnrollment() {
        val intent = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        startActivity(intent)
    }

    private companion object {
        const val REAUTHENTICATION_INTERVAL_MILLIS = 3 * 60 * 1_000L
    }
}

/**
 * Keeps the current foreground unlock session across configuration changes, but not process death.
 *
 * @author liujunjie
 */
internal class AppLockSessionViewModel : ViewModel() {
    var initialized: Boolean = false
    var locked by mutableStateOf(false)
    var backgroundedAtMillis: Long? = null
}

@Composable
private fun AppLockScreen(
    onBiometric: () -> Unit,
    onOpenSystemSettings: () -> Unit = {}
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
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.TextButton(onClick = onOpenSystemSettings) {
            Text("前往系统录入指纹")
        }
    }
}
