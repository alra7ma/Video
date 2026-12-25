package com.example

import android.content.Context
import android.content.Intent
import com.google.firebase.FirebaseApp
import com.vidiohatak.core.AppLogger

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(context)
        if (firebaseApp == null) {
            AppLogger.w(TAG, "FirebaseApp is not configured (google-services.json missing); skipping App Check setup.")
            return
        }
        AppCheckVariantInstaller.install(context, intent, firebaseApp.persistenceKey)
    } catch (e: Exception) {
        AppLogger.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
