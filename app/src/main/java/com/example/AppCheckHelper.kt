package com.example

import android.content.Context
import android.content.Intent
import com.google.firebase.FirebaseApp
import com.vidiohatak.core.AppLogger

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        AppCheckVariantInstaller.install(context, intent, FirebaseApp.getInstance().persistenceKey)
    } catch (e: Exception) {
        AppLogger.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
