package com.letobank.companion

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** A desktop pairing link scanned from LetoBank's QR code. */
data class Pairing(val serverUrl: String, val token: String) {
    companion object {
        fun parse(raw: String): Pairing? {
            val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
            if (!"letobankgo".equals(uri.scheme, ignoreCase = true)) return null
            if (!"connect".equals(uri.host, ignoreCase = true)) return null

            val params = (uri.rawQuery ?: return null)
                .split("&")
                .mapNotNull { pair ->
                    val separator = pair.indexOf('=')
                    if (separator <= 0) {
                        null
                    } else {
                        decode(pair.substring(0, separator)) to
                            decode(pair.substring(separator + 1))
                    }
                }
                .toMap()

            val url = params["url"]?.trim()?.trimEnd('/').orEmpty()
            val token = params["token"]?.trim().orEmpty()
            if (url.isEmpty() || token.isEmpty()) return null
            return Pairing(url, token)
        }

        private fun decode(value: String): String =
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }
}
