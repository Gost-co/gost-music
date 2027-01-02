package com.example.data.remote

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * Pure-Kotlin URL, host, and text sanitization helpers to enforce HTTPS-only,
 * public-network routing and prevent path, header, or playlist line injection.
 */
object UrlSafety {
    private val safeHostRegex = Regex("^[A-Za-z0-9.-]+$")
    private val controlCharRegex = Regex("[\\r\\n\\u0000-\\u001F\\u007F]")

    /**
     * Syntactic validation that [raw] is a well-formed HTTPS URL targeting a non-local hostname.
     * Does not perform DNS resolution, so it is safe to call on any thread.
     */
    fun isValidPublicHttpsSyntax(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.length > 2048) return false
        if (controlCharRegex.containsMatchIn(trimmed)) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isBlank()) return false
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
            return false
        }
        val bareHost = host.removePrefix("[").removeSuffix("]")
        if (!safeHostRegex.matches(bareHost) && !bareHost.contains(':')) return false
        if (looksLikePrivateIpLiteral(bareHost)) return false
        return true
    }

    /**
     * Full network validation including DNS resolution. Must be called off the main thread.
     * Rejects non-HTTPS schemes, credentials in URL, loopback, private, link-local,
     * multicast, unspecified, CGNAT, and IPv6 unique-local addresses.
     */
    fun isPublicHttpsUrl(
        raw: String,
        resolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) },
    ): Boolean {
        if (!isValidPublicHttpsSyntax(raw)) return false
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return false
        val host = uri.host?.removePrefix("[")?.removeSuffix("]")?.trimEnd('.') ?: return false
        val addresses = runCatching { resolver(host) }.getOrNull() ?: return false
        if (addresses.isEmpty()) return false
        return addresses.all { isPublicAddress(it) }
    }

    fun isPublicAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return false
        }
        return when (addr) {
            is Inet4Address -> {
                val b = addr.address
                val o0 = b[0].toInt() and 0xFF
                val o1 = b[1].toInt() and 0xFF
                // Block 0.0.0.0/8, 10.0.0.0/8, 100.64.0.0/10 (CGNAT), 127.0.0.0/8,
                // 169.254.0.0/16 (link-local/metadata), 172.16.0.0/12, 192.168.0.0/16
                !(o0 == 0 ||
                    o0 == 10 ||
                    (o0 == 100 && o1 in 64..127) ||
                    o0 == 127 ||
                    (o0 == 169 && o1 == 254) ||
                    (o0 == 172 && o1 in 16..31) ||
                    (o0 == 192 && o1 == 168))
            }
            is Inet6Address -> {
                val b = addr.address
                val first = b[0].toInt() and 0xFF
                val second = b[1].toInt() and 0xFF
                // Block IPv6 Unique Local fc00::/7, link-local fe80::/10, and IPv4-mapped ::ffff:0:0/96 if private
                if ((first and 0xFE) == 0xFC) return false
                if (first == 0xFE && (second and 0xC0) == 0x80) return false
                val isV4Mapped = (0..9).all { b[it].toInt() == 0 } &&
                    (b[10].toInt() and 0xFF) == 0xFF &&
                    (b[11].toInt() and 0xFF) == 0xFF
                if (isV4Mapped) {
                    val v4 = InetAddress.getByAddress(b.copyOfRange(12, 16))
                    return isPublicAddress(v4)
                }
                true
            }
            else -> false
        }
    }

    private fun looksLikePrivateIpLiteral(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val o0 = parts[0].toInt()
            val o1 = parts[1].toInt()
            return o0 == 0 ||
                o0 == 10 ||
                (o0 == 100 && o1 in 64..127) ||
                o0 == 127 ||
                (o0 == 169 && o1 == 254) ||
                (o0 == 172 && o1 in 16..31) ||
                (o0 == 192 && o1 == 168)
        }
        val lower = host.lowercase()
        if (lower == "::1" || lower == "::" || lower == "0:0:0:0:0:0:0:1" || lower == "0:0:0:0:0:0:0:0") {
            return true
        }
        if (lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("fe80")) {
            return true
        }
        if (lower.startsWith("::ffff:")) {
            val mapped = lower.removePrefix("::ffff:")
            return looksLikePrivateIpLiteral(mapped)
        }
        return false
    }

    fun isSafeHttpsUrl(raw: String): Boolean =
        raw.trim().let { it.startsWith("https://", ignoreCase = true) && !controlCharRegex.containsMatchIn(it) }

    /**
     * Accepted profile-picture locations: a remote image, a picked media document, or an
     * `avatars/avatar_<timestamp>.jpg` copy inside the app's private files directory (see
     * `MusicRepository.importProfileAvatar`, which exists because photo-picker URIs only carry a
     * temporary read grant). The `file://` form is restricted to the avatar copy we wrote ourselves
     * so an arbitrary path can never be smuggled into the preferences.
     */
    fun isSafeAvatarUri(raw: String): Boolean {
        val t = raw.trim()
        if (t.isBlank() || controlCharRegex.containsMatchIn(t)) return false
        if (t.startsWith("content://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) {
            return true
        }
        if (!t.startsWith("file://", ignoreCase = true)) return false
        // Only our own deterministic avatar filenames, and only from the avatars directory.
        return Regex("""^file:///.*/avatars/avatar_\d+\.jpg$""", RegexOption.IGNORE_CASE).matches(t)
    }

    fun stripLineBreaks(value: String): String =
        value.replace(Regex("[\\r\\n\\u0000-\\u001F\\u007F]+"), " ").trim()

    fun sanitizeArchiveIdentifier(raw: String): String? {
        val id = raw.trim()
        if (id.isBlank() || id.length > 128) return null
        if (id.contains("..")) return null
        return id.takeIf { it.matches(Regex("[A-Za-z0-9._-]+")) }
    }
}
