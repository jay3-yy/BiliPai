package com.android.purebilibili.feature.privacy

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun FragmentActivity.authenticatePrivacyAccess(
    request: PrivacyAuthenticationRequest,
    onResult: (PrivacyAuthenticationResult) -> Unit
) {
    // AndroidX 在 API 28、29 不支持强生物识别和锁屏凭据组合，直接请求系统确认锁屏凭据。
    if (Build.VERSION.SDK_INT in 28..29) {
        confirmPrivacyDeviceCredential(request, onResult)
        return
    }
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val availability = BiometricManager.from(this).canAuthenticate(authenticators)
    if (availability != BiometricManager.BIOMETRIC_SUCCESS) {
        onResult(PrivacyAuthenticationResult.Failure(resolvePrivacyAuthenticationUnavailableMessage(request)))
        return
    }

    var delivered = false
    fun deliver(result: PrivacyAuthenticationResult) {
        if (!delivered) {
            delivered = true
            onResult(result)
        }
    }

    val prompt = BiometricPrompt(
        this,
        ContextCompat.getMainExecutor(this),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                deliver(PrivacyAuthenticationResult.Success)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val message = when (errorCode) {
                    BiometricPrompt.ERROR_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_USER_CANCELED -> localizedString(R.string.w15_priv_cancelled, "已取消解锁")
                    else -> errString.toString().ifBlank { localizedString(R.string.w15_priv_err_retry, "解锁失败，请稍后重试") }
                }
                deliver(PrivacyAuthenticationResult.Failure(message))
            }
        }
    )
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(request.reason.title)
        .setSubtitle(request.reason.subtitle)
        .setAllowedAuthenticators(authenticators)
        .build()
    prompt.authenticate(promptInfo)
}

@Suppress("DEPRECATION")
private fun FragmentActivity.confirmPrivacyDeviceCredential(
    request: PrivacyAuthenticationRequest,
    onResult: (PrivacyAuthenticationResult) -> Unit,
) {
    lifecycleScope.launch {
        val intent = withContext(Dispatchers.IO) {
            getSystemService(KeyguardManager::class.java)
                ?.createConfirmDeviceCredentialIntent(request.reason.title, null)
        }
        if (intent == null) {
            onResult(PrivacyAuthenticationResult.Failure(resolvePrivacyAuthenticationUnavailableMessage(request)))
            return@launch
        }
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
        lateinit var launcher: ActivityResultLauncher<Intent>
        launcher = activityResultRegistry.register(
            "privacy-credential-${UUID.randomUUID()}",
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            launcher.unregister()
            onResult(
                if (result.resultCode == Activity.RESULT_OK) PrivacyAuthenticationResult.Success
                else PrivacyAuthenticationResult.Failure(localizedString(R.string.w15_priv_cancelled, "已取消解锁"))
            )
        }
        launcher.launch(intent)
    }
}

private fun resolvePrivacyAuthenticationUnavailableMessage(
    request: PrivacyAuthenticationRequest
): String {
    return when (request.reason) {
        PrivacyAuthenticationReason.CHANGE_PRIVACY_LOCK -> localizedString(R.string.privacy_lock_setup_required, "请先设置系统锁屏，再更改隐私验证设置")
        PrivacyAuthenticationReason.OPEN_PRIVACY_CONTENT -> localizedString(R.string.w15_priv_no_lock, "请先设置系统锁屏后再解锁隐私内容")
    }
}
