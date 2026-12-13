package com.example

import android.content.Context
import android.content.Intent
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.vidiohatak.core.AppLogger

internal object AppCheckVariantInstaller {
    private const val TAG = "AppCheckInit"

    fun install(context: Context, intent: Intent?, persistenceKey: String) {
        val siteKey = runCatching { context.getString(R.string.recaptcha_site_key) }.getOrNull().orEmpty()
        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
        } else {
            AppLogger.e(TAG, "recaptcha_site_key resource string is blank or missing.")
        }
    }
}
