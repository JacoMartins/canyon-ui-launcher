package io.github.jacomartins.canyonui.search

import android.content.Context
import androidx.core.content.edit

/** A playlist the user saved by its link, so "playlist <name>" opens exactly it. */
data class SavedPlaylist(val name: String, val link: String)

/**
 * The user's saved playlists (Settings), kept with search's own data. Canyon only hands the link
 * to the app that opens it (Spotify for open.spotify.com); nothing is fetched.
 */
object SavedPlaylists {
    private const val PREFS = "search"
    private const val KEY = "saved_playlists"
    private const val SEP = '\u001F'

    fun load(context: Context): List<SavedPlaylist> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null).orEmpty()
            .lines().mapNotNull { line ->
                val i = line.indexOf(SEP)
                if (i <= 0) null else SavedPlaylist(line.substring(0, i), line.substring(i + 1))
            }

    fun save(context: Context, list: List<SavedPlaylist>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY, list.joinToString("\n") { "${it.name.replace('\n', ' ')}$SEP${it.link.trim()}" })
        }
    }

    /** A link a playlist can be opened by: a web address or an app's own (spotify:playlist:…). */
    fun validLink(text: String): Boolean {
        val t = text.trim()
        return ' ' !in t && (t.startsWith("https://") || t.startsWith("http://") || Regex("^[a-z][a-z0-9+.-]*:[^/].*").matches(t))
    }

    /** The app a link belongs to, when it is one Canyon knows (so it opens there directly). */
    fun appFor(link: String): String? = when {
        link.startsWith("spotify:") || "open.spotify.com/" in link -> "com.spotify.music"
        "music.youtube.com/" in link -> "com.google.android.apps.youtube.music"
        "deezer.com/" in link || "deezer.page.link" in link -> "deezer.android.app"
        else -> null
    }
}
