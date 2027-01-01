package com.sattchittanand.yoga.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.LibraryItem
import com.sattchittanand.yoga.R

/** The kinds of item in the library, by the server's name for each. */
val ITEM_TYPES = listOf("asana" to R.string.type_asana, "pranayama" to R.string.type_pranayama, "meditation" to R.string.type_meditation)

/** The studio's library as tiles: one type at a time, or whatever a search finds by any name of an item in any of the
 *  languages. [chosen]: the items picked so far, with a tick; null where a tap opens one or adds it. [head] goes above, and
 *  scrolls with the tiles; so does [key], which says what the [mark] in a tile's corner means. */
@Composable
fun PoseLibrary(items: List<LibraryItem>, lang: String, modifier: Modifier = Modifier, chosen: Collection<String>? = null, head: LazyGridScope.() -> Unit = {},
    hint: String = stringResource(R.string.search_library), none: String = stringResource(R.string.search_none), key: @Composable () -> Unit = {},
    mark: (@Composable (String) -> Unit)? = null, pick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableIntStateOf(0) }
    val found = if (query.isBlank()) items.filter { it.type == ITEM_TYPES[type].first } else items.filter { it.matches(query) }
    LazyVerticalGrid(GridCells.Fixed(tilesInARow()), modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        head()
        whole { SearchField(query, { query = it }, hint) }
        if (query.isBlank()) whole { Segments(ITEM_TYPES.map { stringResource(it.second) }, type) { type = it } }
        if (mark != null) whole(key)
        items(found, key = { it.key }) { item -> PoseTile(item.key, item.short(lang), chosen = chosen?.let { item.key in it }, mark = mark?.let { { it(item.key) } }) { pick(item.key) } }
        if (found.isEmpty()) whole { Text(none, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
    }
}

/** A row of a grid of tiles taken by one thing. */
fun LazyGridScope.whole(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }
