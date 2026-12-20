package com.kalx.sentinel.domain.tools

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

/** Text transforms a developer reaches for daily. Pure JVM, fully offline. */
enum class CodecOp(val label: String, val reversible: Boolean = false) {
    BASE64_ENCODE("Base64 encode"),
    BASE64_DECODE("Base64 decode"),
    URL_ENCODE("URL encode"),
    URL_DECODE("URL decode"),
    SHA256("SHA-256"),
    SHA1("SHA-1"),
    MD5("MD5"),
}

object Codec {
    private val random by lazy { SecureRandom() }

    /** Returns the output, or null when the input isn't valid for the operation. */
    fun apply(op: CodecOp, input: String): String? = when (op) {
        CodecOp.BASE64_ENCODE -> Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))
        CodecOp.BASE64_DECODE -> base64Decode(input)
        CodecOp.URL_ENCODE -> URLEncoder.encode(input, "UTF-8")
        CodecOp.URL_DECODE -> runCatching { URLDecoder.decode(input, "UTF-8") }.getOrNull()
        CodecOp.SHA256 -> hash("SHA-256", input)
        CodecOp.SHA1 -> hash("SHA-1", input)
        CodecOp.MD5 -> hash("MD5", input)
    }

    /** Accepts standard and URL-safe alphabets, with or without padding. */
    fun base64Decode(input: String): String? {
        val clean = input.trim().replace(Regex("\\s"), "")
        if (clean.isEmpty()) return ""
        val bytes = runCatching { Base64.getDecoder().decode(clean) }.getOrNull()
            ?: runCatching { Base64.getUrlDecoder().decode(clean) }.getOrNull()
            ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    fun hash(algorithm: String, input: String): String =
        MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8)).toHex()

    fun uuid(): String = UUID.randomUUID().toString()

    /** Cryptographically random hex token ([bytes] × 8 bits). */
    fun token(bytes: Int = 16): String = ByteArray(bytes).also(random::nextBytes).toHex()

    private fun ByteArray.toHex(): String {
        val hex = "0123456789abcdef"
        val out = StringBuilder(size * 2)
        for (b in this) {
            val v = b.toInt() and 0xFF
            out.append(hex[v ushr 4]).append(hex[v and 0x0F])
        }
        return out.toString()
    }
}
