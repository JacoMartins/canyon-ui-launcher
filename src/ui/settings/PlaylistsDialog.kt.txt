package io.github.jacomartins.canyonui.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.search.SavedPlaylist
import io.github.jacomartins.canyonui.search.SavedPlaylists
import io.github.jacomartins.canyonui.ui.design.PrimaryButton
import io.github.jacomartins.canyonui.ui.design.SecondaryButton
import io.github.jacomartins.canyonui.ui.design.oneDepthBorder

/**
 * Saved playlists: a name and the playlist's link (Share → Copy link in Spotify). Typing
 * "playlist <name>" in search then opens exactly that playlist.
 */
@Composable
fun PlaylistsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var list by remember { mutableStateOf(SavedPlaylists.load(context)) }
    var name by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    fun store(next: List<SavedPlaylist>) {
        list = next
        SavedPlaylists.save(context, next)
    }
    val canAdd = name.isNotBlank() && SavedPlaylists.validLink(link)
    io.github.jacomartins.canyonui.ui.design.SheetDialog(
        onDismissRequest = onDismiss,
        confirmButton = { PrimaryButton(stringResource(R.string.done), onDismiss) },
        title = { Text(stringResource(R.string.saved_playlists)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.saved_playlists_how), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (p in list) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.link, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SecondaryButton(stringResource(R.string.remove), { store(list - p) })
                    }
                }
                Field(name, { name = it }, stringResource(R.string.saved_playlist_name), KeyboardType.Text)
                Field(link, { link = it.trim() }, stringResource(R.string.saved_playlist_link), KeyboardType.Uri)
                PrimaryButton(
                    stringResource(R.string.saved_playlist_add),
                    {
                        store(list.filterNot { it.name.equals(name.trim(), ignoreCase = true) } + SavedPlaylist(name.trim(), link.trim()))
                        name = ""
                        link = ""
                    },
                    enabled = canAdd,
                )
            }
        },
    )
}

/** A pill field with the interface's border, like the search field. */
@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, type: KeyboardType) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().height(44.dp).oneDepthBorder()) {
        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
