package com.android.purebilibili.feature.login

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.android.purebilibili.R
import com.android.purebilibili.feature.web.WebHostWindowVisibility

/** Transparent host for the GeeTest dialog in :web. */
class CaptchaWebActivity : Activity() {
    companion object {
        private const val EXTRA_GT = "gt"
        private const val EXTRA_CHALLENGE = "challenge"
        internal const val RESULT_FAILED = Activity.RESULT_FIRST_USER
        internal const val KEY_VALIDATE = "validate"
        internal const val KEY_SECCODE = "seccode"
        internal const val KEY_CHALLENGE = "challenge"
        internal const val KEY_ERROR = "error"

        internal fun intent(context: Context, gt: String, challenge: String): Intent =
            Intent(context, CaptchaWebActivity::class.java)
                .putExtra(EXTRA_GT, gt)
                .putExtra(EXTRA_CHALLENGE, challenge)
                .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }

    private val visibility by lazy { WebHostWindowVisibility(this) }
    private var captchaManager: CaptchaManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val gt = intent.getStringExtra(EXTRA_GT).orEmpty()
        val challenge = intent.getStringExtra(EXTRA_CHALLENGE).orEmpty()
        if (gt.isBlank() || challenge.isBlank()) {
            setResult(RESULT_FAILED, Intent().putExtra(KEY_ERROR, getString(R.string.w14_cap_failed)))
            finish()
            return
        }
        captchaManager = CaptchaManager(this).also { manager ->
            manager.startCaptchaInCurrentProcess(
                gt = gt,
                challenge = challenge,
                onSuccess = { validate, seccode, resolvedChallenge ->
                    if (!isFinishing) {
                        val data = Intent()
                            .putExtra(KEY_VALIDATE, validate)
                            .putExtra(KEY_SECCODE, seccode)
                            .putExtra(KEY_CHALLENGE, resolvedChallenge)
                        setResult(RESULT_OK, data)
                        finish()
                    }
                },
                onFailed = { error ->
                    if (!isFinishing) {
                        setResult(RESULT_FAILED, Intent().putExtra(KEY_ERROR, error))
                        finish()
                    }
                },
                onCancel = { finish() },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        visibility.update(true)
        captchaManager?.activateTimers()
    }

    override fun onResume() {
        super.onResume()
        captchaManager?.resume()
    }

    override fun onPause() {
        captchaManager?.pause()
        super.onPause()
    }

    override fun onStop() {
        visibility.update(false)
        captchaManager?.deactivateTimers()
        super.onStop()
    }

    override fun onDestroy() {
        captchaManager?.destroy()
        captchaManager = null
        super.onDestroy()
    }
}
