package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.biometric.auth.AuthPromptHost
import androidx.core.content.ContextCompat
import org.fossify.commons.R
import org.fossify.commons.activities.EdgeToEdgeActivity
import org.fossify.commons.adapters.AppLockAdapter
import org.fossify.commons.databinding.ActivityAppLockBinding
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getThemeId
import org.fossify.commons.extensions.isBiometricAuthSupported
import org.fossify.commons.extensions.onGlobalLayout
import org.fossify.commons.extensions.overrideActivityTransition
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.PROTECTION_FINGERPRINT
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.interfaces.HashListener
import org.fossify.messages.helpers.EmeraldThemeHelper

class EmeraldAppLockActivity : EdgeToEdgeActivity(), HashListener {

    private val binding by viewBinding(ActivityAppLockBinding::inflate)
    private var promptLaunched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        EmeraldThemeHelper.applyBaseColors(this)
        overrideActivityTransition()
        setupTheme()

        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        EmeraldThemeHelper.applyWindowTheme(this)
        setupEdgeToEdge(padBottomSystem = listOf(binding.viewPager))
        onBackPressedDispatcher.addCallback(owner = this) {
            appLockManager.lock()
            finishAffinity()
        }

        if (baseConfig.appProtectionType == PROTECTION_FINGERPRINT && isRPlus()) {
            binding.viewPager.visibility = View.GONE
            if (!promptLaunched) {
                promptLaunched = true
                binding.root.post { launchFastBiometricPrompt() }
            }
        } else {
            setupViewPager()
        }
    }

    private fun setupViewPager() {
        val adapter = AppLockAdapter(
            context = binding.root.context,
            requiredHash = baseConfig.appPasswordHash,
            hashListener = this,
            viewPager = binding.viewPager,
            biometricPromptHost = AuthPromptHost(this),
            showBiometricIdTab = isBiometricAuthSupported(),
            showBiometricAuthentication = false
        )

        binding.viewPager.apply {
            this.adapter = adapter
            isUserInputEnabled = false
            setCurrentItem(baseConfig.appProtectionType, false)
            onGlobalLayout {
                for (i in 0..2) {
                    adapter.isTabVisible(i, binding.viewPager.currentItem == i)
                }
                findViewById<View>(R.id.open_biometric_dialog)?.setOnClickListener {
                    launchFastBiometricPrompt()
                }
            }
        }
    }

    private fun launchFastBiometricPrompt() {
        val manager = BiometricManager.from(this)
        val combined = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        val authenticators = when {
            manager.canAuthenticate(combined) == BiometricManager.BIOMETRIC_SUCCESS -> combined
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS ->
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            else -> BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    receivedHash("", PROTECTION_FINGERPRINT)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        Toast.makeText(this@EmeraldAppLockActivity, errString, Toast.LENGTH_SHORT).show()
                    }
                    appLockManager.lock()
                    finishAffinity()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.authenticate))
            .setNegativeButtonText(getString(R.string.cancel))
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(false)
            .build()

        runCatching { prompt.authenticate(promptInfo) }
    }

    override fun onResume() {
        super.onResume()
        if (appLockManager.isLocked()) {
            EmeraldThemeHelper.applyBaseColors(this)
            setupTheme()
            EmeraldThemeHelper.applyWindowTheme(this)
        } else {
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        overrideActivityTransition()
    }

    override fun finish() {
        super.finish()
        overrideActivityTransition(exiting = true)
    }

    private fun setupTheme() {
        setTheme(getThemeId(showTransparentTop = true))
        window.decorView.setBackgroundColor(getProperBackgroundColor())
    }

    private fun overrideActivityTransition(exiting: Boolean = false) {
        overrideActivityTransition(R.anim.fadein, R.anim.fadeout, exiting)
    }

    override fun receivedHash(hash: String, type: Int) {
        appLockManager.unlock()
        setResult(RESULT_OK)
        finish()
    }
}
