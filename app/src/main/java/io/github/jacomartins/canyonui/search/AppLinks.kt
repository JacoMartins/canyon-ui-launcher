package io.github.jacomartins.canyonui.search

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/**
 * Public links of popular apps, so "uber <address>" opens Uber with that destination, "instagram
 * jaco" opens that profile and "mercado livre fone" searches there. Most big apps open their own
 * website's links (Android hands instagram.com/jaco to Instagram), so Canyon only builds the
 * link and names the app's package; a row is offered only when that installed app says it opens
 * such a link (checked on the phone, nothing is fetched).
 */
object AppLinks {

    enum class Kind { RIDE, DRIVE, SEARCH, PROFILE }

    class Link(val pkg: String, val kind: Kind, private val build: (String) -> String) {
        fun intent(text: String): Intent = Intent(Intent.ACTION_VIEW, build(Uri.encode(text)).toUri()).setPackage(pkg)
    }

    // Profile links take the handle without its "@" (the template adds it where the site wants it).
    private val PROFILES = listOf(
        Link("com.instagram.android", Kind.PROFILE) { "https://www.instagram.com/$it/" },
        Link("com.twitter.android", Kind.PROFILE) { "https://x.com/$it" },
        Link("com.zhiliaoapp.musically", Kind.PROFILE) { "https://www.tiktok.com/@$it" },
        Link("com.ss.android.ugc.trill", Kind.PROFILE) { "https://www.tiktok.com/@$it" },
        Link("com.instagram.barcelona", Kind.PROFILE) { "https://www.threads.net/@$it" },
        Link("com.google.android.youtube", Kind.PROFILE) { "https://www.youtube.com/@$it" },
        Link("com.github.android", Kind.PROFILE) { "https://github.com/$it" },
        Link("com.linkedin.android", Kind.PROFILE) { "https://www.linkedin.com/in/$it" },
        Link("tv.twitch.android.app", Kind.PROFILE) { "https://www.twitch.tv/$it" },
        Link("org.telegram.messenger", Kind.PROFILE) { "https://t.me/$it" },
        Link("xyz.blueskyweb.app", Kind.PROFILE) { "https://bsky.app/profile/$it" },
        Link("com.reddit.frontpage", Kind.PROFILE) { "https://www.reddit.com/user/$it" },
        Link("com.pinterest", Kind.PROFILE) { "https://www.pinterest.com/$it/" },
        Link("com.facebook.katana", Kind.PROFILE) { "https://www.facebook.com/$it" },
    )

    val all: List<Link> = listOf(
        // Uber's universal link: pickup here, the destination as typed (Uber looks it up).
        Link("com.ubercab", Kind.RIDE) { "https://m.uber.com/ul/?action=setPickup&pickup=my_location&dropoff[formatted_address]=$it&dropoff[nickname]=$it" },
        // Waze's deep link: searches the place and starts the drive to the first result.
        Link("com.waze", Kind.DRIVE) { "https://waze.com/ul?q=$it&navigate=yes" },
        Link("com.google.android.apps.maps", Kind.DRIVE) { "google.navigation:q=$it" },
        Link("com.spotify.music", Kind.SEARCH) { "spotify:search:$it" },
        Link("com.google.android.youtube", Kind.SEARCH) { "https://www.youtube.com/results?search_query=$it" },
        Link("com.google.android.apps.youtube.music", Kind.SEARCH) { "https://music.youtube.com/search?q=$it" },
        // Shops and sites whose search pages open in their apps.
        Link("com.mercadolibre", Kind.SEARCH) { "https://lista.mercadolivre.com.br/$it" },
        Link("com.amazon.mShop.android.shopping", Kind.SEARCH) { "https://www.amazon.com.br/s?k=$it" },
        Link("com.shopee.br", Kind.SEARCH) { "https://shopee.com.br/search?keyword=$it" },
        Link("com.luizalabs.mlapp", Kind.SEARCH) { "https://www.magazineluiza.com.br/busca/$it/" },
        Link("com.alibaba.aliexpresshd", Kind.SEARCH) { "https://www.aliexpress.com/w/wholesale-$it.html" },
        Link("org.wikipedia", Kind.SEARCH) { "https://pt.wikipedia.org/w/index.php?search=$it" },
        Link("com.pinterest", Kind.SEARCH) { "https://www.pinterest.com/search/pins/?q=$it" },
        Link("com.twitter.android", Kind.SEARCH) { "https://x.com/search?q=$it" },
        Link("com.zhiliaoapp.musically", Kind.SEARCH) { "https://www.tiktok.com/search?q=$it" },
        Link("com.reddit.frontpage", Kind.SEARCH) { "https://www.reddit.com/search/?q=$it" },
    ) + PROFILES

    fun forApp(pkg: String): List<Link> = all.filter { it.pkg == pkg }

    /** Apps that take a destination, among [installed] packages: ride apps first, then navigation. */
    fun destinations(installed: Set<String>): List<Link> =
        all.filter { (it.kind == Kind.RIDE || it.kind == Kind.DRIVE) && it.pkg in installed }.sortedBy { it.kind.ordinal }

    /** The social apps a bare "@handle" is offered in, among [installed] packages, most used first. */
    fun socialProfiles(installed: Set<String>): List<Link> =
        SOCIAL.mapNotNull { pkg -> PROFILES.firstOrNull { it.pkg == pkg && pkg in installed } }

    private val SOCIAL = listOf(
        "com.instagram.android", "com.twitter.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.instagram.barcelona", "com.google.android.youtube", "xyz.blueskyweb.app", "tv.twitch.android.app",
    )

    private val HANDLE = Regex("""^@?([A-Za-z0-9_][A-Za-z0-9._-]{1,38})$""")

    /** A user name as typed ("@jaco", "jaco.m"), without the "@"; null for anything else. */
    fun handle(text: String): String? = HANDLE.matchEntire(text.trim())?.groupValues?.get(1)

    /** "r/android" and "u/name": Reddit's own short names, as a link. */
    fun reddit(text: String): String? {
        val m = Regex("""^/?([ru])/([A-Za-z0-9_]{2,30})$""").matchEntire(text.trim()) ?: return null
        return if (m.groupValues[1] == "r") "https://www.reddit.com/r/${m.groupValues[2]}" else "https://www.reddit.com/user/${m.groupValues[2]}"
    }
}
