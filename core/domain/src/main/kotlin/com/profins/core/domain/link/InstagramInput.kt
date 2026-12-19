package com.profins.core.domain.link

import java.net.URI

/** Arama kutusuna yazılan veya paylaşım menüsünden gelen metnin çözümlenmiş hali. */
sealed interface InstagramInput {
    data class Username(val username: String) : InstagramInput

    /** Gönderi, Reels veya IGTV bağlantısı. [ownerUsername] bağlantıda varsa doldurulur. */
    data class Post(val shortcode: String, val kind: PostKind, val ownerUsername: String?) : InstagramInput

    /** Hikâye bağlantısı. Başkasının hikâyesi resmi API ile görüntülenemez; yalnızca hesap adı kullanılır. */
    data class Story(val username: String) : InstagramInput

    data object Invalid : InstagramInput
}

enum class PostKind { POST, REEL, TV }

object InstagramInputParser {
    private val usernameRegex = Regex("^[A-Za-z0-9._]{1,30}$")
    private val shortcodeRegex = Regex("^[A-Za-z0-9_-]{5,64}$")
    private val hosts = setOf("instagram.com", "www.instagram.com", "m.instagram.com", "instagr.am")
    private val reservedPaths = setOf(
        "explore", "accounts", "direct", "about", "legal", "developer", "reels", "stories", "p", "reel", "tv",
    )

    fun parse(raw: String): InstagramInput {
        val text = raw.trim()
        if (text.isEmpty()) return InstagramInput.Invalid

        val urlText = Regex("https?://\\S+|(?:www\\.)?instagram\\.com/\\S+|instagr\\.am/\\S+")
            .find(text)?.value
        if (urlText != null) return parseUrl(urlText)

        val candidate = text.removePrefix("@")
        return if (isValidUsername(candidate)) InstagramInput.Username(candidate.lowercase()) else InstagramInput.Invalid
    }

    private fun parseUrl(urlText: String): InstagramInput {
        val normalized = if (urlText.startsWith("http")) urlText else "https://$urlText"
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return InstagramInput.Invalid
        if (uri.host?.lowercase() !in hosts) return InstagramInput.Invalid

        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return InstagramInput.Invalid

        postKind(segments[0])?.let { kind ->
            val code = segments.getOrNull(1) ?: return InstagramInput.Invalid
            return if (shortcodeRegex.matches(code)) InstagramInput.Post(code, kind, null) else InstagramInput.Invalid
        }

        if (segments[0] == "stories") {
            val user = segments.getOrNull(1) ?: return InstagramInput.Invalid
            return if (isValidUsername(user) && user != "highlights") {
                InstagramInput.Story(user.lowercase())
            } else {
                InstagramInput.Invalid
            }
        }

        val user = segments[0]
        if (user in reservedPaths || !isValidUsername(user)) return InstagramInput.Invalid

        // instagram.com/<kullanici>/p/<kod> ve /reel/<kod> biçimleri
        val nestedKind = segments.getOrNull(1)?.let(::postKind)
        val nestedCode = segments.getOrNull(2)
        if (nestedKind != null && nestedCode != null && shortcodeRegex.matches(nestedCode)) {
            return InstagramInput.Post(nestedCode, nestedKind, user.lowercase())
        }
        return InstagramInput.Username(user.lowercase())
    }

    private fun postKind(segment: String): PostKind? = when (segment) {
        "p" -> PostKind.POST
        "reel", "reels" -> PostKind.REEL
        "tv" -> PostKind.TV
        else -> null
    }

    private fun isValidUsername(value: String): Boolean =
        usernameRegex.matches(value) && !value.startsWith('.') && !value.endsWith('.') && !value.contains("..")
}
