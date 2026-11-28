
package com.costera.app

import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

class DebugCostEraApplication : CostEraApplication() {

    override fun installAppCheckProvider() {
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
    }

    override fun onCreate() {
        super.onCreate()

        if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
            Log.w("CostEraAppCheck", "Firebase is not configured; skipping App Check")
            return
        }

        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnSuccessListener {
                Log.d("CostEraAppCheck", "App Check token request succeeded")
            }
            .addOnFailureListener { error ->
                Log.e("CostEraAppCheck", "App Check token request failed", error)
            }
    }
}
