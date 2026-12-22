package com.patriziopezzilli.mypantry.services

import android.content.Context
import com.google.firebase.FirebaseApp

object FirebaseBootstrap {
    @Volatile
    var isConfigured: Boolean = false
        private set

    fun configure(context: Context) {
        isConfigured = try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(context) != null
            }
        } catch (_: Exception) {
            false
        }
    }
}
