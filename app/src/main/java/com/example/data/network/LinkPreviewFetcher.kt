package com.example.data.network

import android.content.Context
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Locale

data class LinkPreviewData(
    val url: String,
    val domain: String,
    val title: String? = null,
    val description: String? = null,
    val isOfflineFallback: Boolean = false,
)

/**
 * Safely extracts http/https URLs from node URL field & notes, and fetches lightweight
 * page title/description metadata with a short timeout and clean offline domain fallback.
 */
object LinkPreviewFetcher {

    private const val CONNECT_TIMEOUT_MS = 4_500
    private const val READ_TIMEOUT_MS = 4_500
    private const val MAX_HTML_BYTES = 64 * 1024

    private val URL_REGEX = Regex("""https?://[^\s<>"')\]}]+""", RegexOption.IGNORE_CASE)
    private val TITLE_REGEX = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val OG_TITLE_REGEX = Regex(
        """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val OG_TITLE_REV_REGEX = Regex(
        """<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:title["']""",
        RegexOption.IGNORE_CASE,
    )
    private val OG_DESC_REGEX = Regex(
        """<meta[^>]+(?:property=["']og:description["']|name=["']description["'])[^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")

    private val cache = object : LruCache<String, LinkPreviewData>(40) {}

    fun extractUrls(urlField: String, noteText: String): List<String> {
        val results = LinkedHashSet<String>()
        val cleanUrlField = urlField.trim()
        if (cleanUrlField.isNotEmpty()) {
            when {
                cleanUrlField.startsWith("http://", ignoreCase = true) ||
                    cleanUrlField.startsWith("https://", ignoreCase = true) -> {
                    results.add(cleanTrailingPunctuation(cleanUrlField))
                }
                !cleanUrlField.startsWith("tel:", ignoreCase = true) &&
                    !cleanUrlField.startsWith("mailto:", ignoreCase = true) &&
                    cleanUrlField.contains('.') &&
                    !cleanUrlField.contains(' ') -> {
                    results.add(cleanTrailingPunctuation("https://$cleanUrlField"))
                }
            }
        }
        URL_REGEX.findAll(noteText).forEach { match ->
            val cleaned = cleanTrailingPunctuation(match.value)
            if (cleaned.length > 10) results.add(cleaned)
        }
        return results.toList()
    }

    private fun cleanTrailingPunctuation(raw: String): String {
        return raw.trimEnd('.', ',', ';', ':', '!', '?', ')')
    }

    fun extractDomain(rawUrl: String): String {
        return runCatching {
            val host = Uri.parse(rawUrl).host?.lowercase(Locale.ROOT).orEmpty()
            host.removePrefix("www.").ifEmpty { rawUrl }
        }.getOrDefault(rawUrl)
    }

    suspend fun fetchPreview(context: Context, rawUrl: String): LinkPreviewData =
        withContext(Dispatchers.IO) {
            val domain = extractDomain(rawUrl)
            cache.get(rawUrl)?.let { return@withContext it }

            if (!isSafePublicHttpUrl(rawUrl)) {
                return@withContext LinkPreviewData(url = rawUrl, domain = domain, isOfflineFallback = true)
            }

            if (!NetworkStatusHelper.isOnline(context)) {
                return@withContext LinkPreviewData(url = rawUrl, domain = domain, isOfflineFallback = true)
            }

            var connection: HttpURLConnection? = null
            val preview = try {
                connection = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "MindFlow/1.2 (Android)")
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                }
                val code = connection.responseCode
                val contentType = connection.contentType.orEmpty().lowercase(Locale.ROOT)
                if (code !in 200..299 || (!contentType.contains("html") && contentType.isNotEmpty())) {
                    LinkPreviewData(url = rawUrl, domain = domain, isOfflineFallback = true)
                } else {
                    val html = readBoundedText(BufferedInputStream(connection.inputStream))
                    val rawTitle = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
                        ?: OG_TITLE_REV_REGEX.find(html)?.groupValues?.getOrNull(1)
                        ?: TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
                    val rawDesc = OG_DESC_REGEX.find(html)?.groupValues?.getOrNull(1)
                    val title = rawTitle?.let(::cleanHtmlText)?.takeIf { it.isNotBlank() }?.take(120)
                    val desc = rawDesc?.let(::cleanHtmlText)?.takeIf { it.isNotBlank() }?.take(180)
                    LinkPreviewData(
                        url = rawUrl,
                        domain = domain,
                        title = title,
                        description = desc,
                        isOfflineFallback = title == null,
                    )
                }
            } catch (_: Exception) {
                LinkPreviewData(url = rawUrl, domain = domain, isOfflineFallback = true)
            } finally {
                connection?.disconnect()
            }

            if (!preview.isOfflineFallback) {
                cache.put(rawUrl, preview)
            }
            preview
        }

    private fun isSafePublicHttpUrl(rawUrl: String): Boolean {
        return runCatching {
            val uri = Uri.parse(rawUrl)
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            if (host == "localhost" || host == "127.0.0.1" || host == "::1") return false
            val addr = InetAddress.getByName(host)
            !(addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress)
        }.getOrDefault(false)
    }

    private fun readBoundedText(stream: BufferedInputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (total < MAX_HTML_BYTES) {
            val toRead = minOf(buf.size, MAX_HTML_BYTES - total)
            val read = stream.read(buf, 0, toRead)
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
            val partial = out.toString("UTF-8")
            if (partial.contains("</head>", ignoreCase = true)) break
        }
        return out.toString("UTF-8")
    }

    private fun cleanHtmlText(raw: String): String {
        val noTags = HTML_TAG_REGEX.replace(raw, " ")
        return noTags
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
