package cn.jack.apikeynativelib

import java.security.MessageDigest

/**
 * 纯 Kotlin MD5 及对照签名计算工具（用于演示与验证 Native 签名结果的一致性）。
 */
object EncryptUtil {

    private val hexDigits = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
    )

    /**
     * 计算字符串的 32 位小写 MD5 哈希（显式使用 UTF-8 编码）。
     */
    fun md5(source: String): String {
        val digest = MessageDigest.getInstance("MD5")
            .digest(source.toByteArray(Charsets.UTF_8))
        val chars = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = hexDigits[v ushr 4]
            chars[i * 2 + 1] = hexDigits[v and 0x0F]
        }
        return String(chars)
    }

    /**
     * 与 Native 层 `UrlEncode` 保持完全一致的编码实现。
     */
    fun urlEncode(input: String): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val ch = b.toInt() and 0xFF
            val isUnreserved = (ch in 'A'.code..'Z'.code) ||
                (ch in 'a'.code..'z'.code) ||
                (ch in '0'.code..'9'.code) ||
                ch == '-'.code || ch == '_'.code || ch == '.'.code || ch == '~'.code
            when {
                isUnreserved -> sb.append(ch.toChar())
                ch == ' '.code -> sb.append('+')
                else -> {
                    sb.append('%')
                    sb.append(hexDigits[ch ushr 4].uppercaseChar())
                    sb.append(hexDigits[ch and 0x0F].uppercaseChar())
                }
            }
        }
        return sb.toString()
    }

    /**
     * 纯 Kotlin 对照实现：模拟 Native `getAuthorization` 算法。
     */
    fun expectedAuthorization(
        requestBody: String?,
        userToken: String?,
        timestamp: Long,
        appKey: String,
    ): String {
        val sortedValues = if (requestBody.isNullOrEmpty()) {
            ""
        } else {
            requestBody.split("&")
                .filter { it.isNotEmpty() }
                .map { entry ->
                    val parts = entry.split("=")
                    val key = urlEncode(parts[0])
                    val value = if (parts.size > 1) urlEncode(parts[1]) else ""
                    key to value
                }
                .sortedBy { it.first }
                .joinToString(separator = "") { it.second }
        }
        val firstMd5 = md5(sortedValues)
        val payload = buildString {
            append(firstMd5)
            if (userToken != null) append(userToken)
            append(appKey)
            if (timestamp != 0L) append(timestamp)
        }
        return md5(payload)
    }

    fun expectedEncryptBytes(sign: String?, appKey: String): String =
        md5((sign ?: "") + appKey)

    fun expectedEncryptBytesByMd5(sign: String?, appKey: String): String {
        val prefix = if (sign != null) md5(sign) else ""
        return md5(prefix + appKey)
    }
}
