package com.since.timetracker.data

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest

object AppLockManager {
    private val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    /** Slow on purpose. Call off the main thread. */
    fun verifyPin(pin: String, config: AppLockConfig): Boolean = when {
        !config.hasPin -> false
        Secrets.isCurrent(config.pinHash) -> Secrets.verify(pin, config.pinSalt, config.pinHash)
        else -> Secrets.sameText(oldHash(pin, config.pinSalt), config.pinHash)
    }

    fun withPin(config: AppLockConfig, pin: String): AppLockConfig {
        val salt = Secrets.newSalt()
        return config.copy(pinSalt = salt, pinHash = Secrets.hash(pin, salt))
    }

    /** Version 1.3.0 and older. Replaced the next time the PIN is entered correctly. */
    private fun oldHash(pin: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return Base64.encodeToString(md.digest(input), Base64.NO_WRAP)
    }

    fun canUseBiometric(context: Context): Boolean {
        return try {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Since")
            .setSubtitle("Use your fingerprint or face to view your dates")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        prompt.authenticate(info)
    }
}
