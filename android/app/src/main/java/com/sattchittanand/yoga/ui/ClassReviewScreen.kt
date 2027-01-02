package com.sattchittanand.yoga.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ItemReview
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.SessionInsight

/** How one class went, item by item: how many said each reaction, who felt strain or pain (first), and the notes. Under
 *  its name, the sequences followed in it: one, or with each student on their tag's, every one of them. */
@Composable
fun ClassReviewScreen(vm: AppViewModel, session: SessionInsight, back: () -> Unit) {
    LaunchedEffect(session.id) { vm.loadReview(session.id) }
    val review = vm.reviewOf(session.id)
    val curricula = vm.curricula
    OpenedPage(stringResource(R.string.review_title), back) {
        Text("${session.className} · ${dayLabel(session.startsAt)} · ${timeLabel(session.startsAt)}", color = Palette.muted)
        if (review == null || curricula == null) {
            Waiting(vm, { vm.loadReview(session.id) }, Modifier.fillMaxWidth())
            return@OpenedPage
        }
        // Every sequence followed in the class, each student their tag's; from a server that knows no tags, the class's one.
        val followed = review.curricula.mapNotNull { curricula.find(it)?.name }.ifEmpty { listOfNotNull(curricula.find(review.curriculum)?.name) }
        val sequence = if (review.ownSequence) stringResource(R.string.class_sequence) else followed.joinToString(" · ")
        if (sequence.isNotEmpty()) Text(sequence, style = MaterialTheme.typography.labelLarge)
        val later = pluralStringResource(R.plurals.came_later, review.cameLater, review.cameLater).takeIf { review.cameLater > 0 }
        Text(listOfNotNull(stringResource(R.string.review_counts, review.joined, review.answered), later).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        if (review.answered == 0) {
            Text(stringResource(R.string.review_empty), color = Palette.muted)
            return@OpenedPage
        }
        review.items.filter { it.reactions.sum() > 0 || it.pain.isNotEmpty() || it.notes.isNotEmpty() }.forEach { item ->
            ItemReviewCard(curricula.library[item.item]?.short(vm.prefs.lang) ?: item.item, item)
        }
    }
}

/** One pose: how many gave each answer given, as its plant, its word and a bar, then the strains and the notes. */
@Composable
private fun ItemReviewCard(title: String, item: ItemReview) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PosePicture(item.item, Modifier.size(52.dp), background = if (item.pain.isNotEmpty()) Palette.dangerLight else Palette.mossLight)
            PartTitle(title, Modifier.weight(1f))
        }
        val most = item.reactions.max().coerceAtLeast(1)
        item.reactions.forEachIndexed { i, count ->
            if (count == 0) return@forEachIndexed
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Plant(i + 1, size = 24.dp)
                Text(stringResource(REACTIONS[i]), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Bar(count.toFloat() / most, Palette.moss, Modifier.weight(1f))
                Text("%d".format(locale(), count), Modifier.widthIn(min = 16.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
            }
        }
        val former = stringResource(R.string.former_student) // a student no longer in the Sheet
        item.pain.forEach { (name, note) ->
            Text("${stringResource(R.string.pain_flag)}: ${name ?: former}" + (note?.let { " · “$it”" } ?: ""),
                style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
        }
        item.notes.forEach { (name, text) ->
            Text("“$text” · ${name ?: former}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
