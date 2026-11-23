
package com.costera.app.data

import com.google.firebase.auth.FirebaseAuth

object FirebaseAuthHelper {

    private val auth = FirebaseAuth.getInstance()

    fun signInAnonymously(
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (auth.currentUser != null) {
            onSuccess()
            return
        }

        auth.signInAnonymously()
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { error ->
                onError(error)
            }
    }
}
