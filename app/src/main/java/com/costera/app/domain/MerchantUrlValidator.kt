package com.costera.app.domain

import java.net.URI

/** Accepts only absolute HTTPS merchant destinations with a real host. */
object MerchantUrlValidator {
    fun validHttpsUrl(raw: String?): String? {
        val value = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        if (uri.port !in -1..65535) return null
        return uri.toASCIIString()
    }
}
