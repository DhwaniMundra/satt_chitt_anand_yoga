package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.LibraryItem
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.ClipsViewModel

private val TYPES = listOf("asana" to R.string.type_asana, "pranayama" to R.string.type_pranayama, "meditation" to R.string.type_meditation)

/** The studio's library as tiles: one type at a time, or whatever a search finds by any name of an item in any of the
 *  languages. [chosen]: the items picked so far, with a tick; null where a tap opens one or adds it. [head] goes above, and
 *  scrolls with the tiles. */
@Composable
fun PoseLibrary(items: List<LibraryItem>, lang: String, modifier: Modifier = Modifier, chosen: Collection<String>? = null, head: LazyGridScope.() -> Unit = {},
    pick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableIntStateOf(0) }
    val found = if (query.isBlank()) items.filter { it.type == TYPES[type].first } else items.filter { it.matches(query) }
    LazyVerticalGrid(GridCells.Fixed(tilesInARow()), modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        head()
        whole { SearchField(query, { query = it }, stringResource(R.string.search_library)) }
        if (query.isBlank()) whole { Segments(TYPES.map { stringResource(it.second) }, type) { type = it } }
        items(found, key = { it.key }) { item -> PoseTile(item.key, item.short(lang), chosen = chosen?.let { item.key in it }) { pick(item.key) } }
        if (found.isEmpty()) whole { Text(stringResource(R.string.search_none), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
    }
}

/** A row of a grid of tiles taken by one thing. */
fun LazyGridScope.whole(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

/** The teacher's Library tab: every item, each with its video to give, replace or delete. */
@Composable
fun LibraryScreen(vm: AppViewModel, clips: ClipsViewModel = viewModel()) {
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { clips.refresh() }
    val item = open?.let { curricula.library[it] }
    if (item == null) {
        return PoseLibrary(curricula.choices, vm.prefs.lang, head = {
            whole { Text(stringResource(R.string.tab_library), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
        }) { open = it }
    }
    BackHandler { open = null }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(item.short(vm.prefs.lang), { open = null })
        if (clips.picked == null && clips.upload?.item != item.key) ClipCard(item.key, item.short(vm.prefs.lang), vm = clips)
        ClipToGive(clips, item.key, clips.clips[item.key])
        clips.error?.let { Text(errorText(it), color = Palette.danger) }
    }
}
