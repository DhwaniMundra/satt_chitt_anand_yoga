package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.Curricula
import com.sattchittanand.yoga.ItemFeedback
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.PoseArt
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.keyOf

/** An item's still on a light tile, as large as [modifier] makes it: a picture beside the item's name, so a screen reader
 *  passes over it. [sequence]: the one it is shown in, which may have a still of its own. */
@Composable
fun PosePicture(item: String, modifier: Modifier = Modifier, sequence: String? = null, background: Color = Palette.mossLight) {
    val context = LocalContext.current
    val still = remember(item, sequence) { PoseArt.still(context, item, sequence) }
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(percent = 24)).background(background), contentAlignment = Alignment.Center) {
        Image(painterResource(still), null, Modifier.fillMaxSize().padding(4.dp))
    }
}

/** Items in a line, after the words [before]: each as its name, as the server gives it, and what to write for it. A small
 *  icon stands before each, in place of the comma, and goes to the next line with its name; a screen reader hears commas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PoseNames(before: String, names: List<Pair<String, String>>, curricula: Curricula?, style: TextStyle = MaterialTheme.typography.bodyMedium, color: Color = Palette.ink) {
    val context = LocalContext.current
    val icon = with(LocalDensity.current) { style.fontSize.toDp() * 1.3f }
    FlowRow(Modifier.clearAndSetSemantics { contentDescription = before + names.joinToString(", ") { it.second } }, horizontalArrangement = Arrangement.spacedBy(7.dp),
        itemVerticalAlignment = Alignment.CenterVertically) {
        if (before.isNotEmpty()) Text(before.trimEnd(), style = style, color = color)
        names.forEach { (name, written) ->
            val key = curricula?.keyOf(name) ?: "generic"
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(painterResource(remember(key) { PoseArt.icon(context, key) }), null, Modifier.size(icon), tint = color)
                Text(written, style = style, color = color)
            }
        }
    }
}

/** An item as a tile to tap: its still, its name and one line under it. [chosen]: picked among others, with a tick; null
 *  for a tile that only opens something. [mark]: what stands in its corner. */
@Composable
fun PoseTile(item: String, name: String, modifier: Modifier = Modifier, line: String = "", sequence: String? = null, chosen: Boolean? = null,
    mark: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val tap = if (chosen == null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.toggleable(chosen, role = Role.Checkbox) { onClick() }
    Column(
        modifier.clip(MaterialTheme.shapes.medium).then(tap).padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            PosePicture(item, Modifier.fillMaxWidth(), sequence, if (chosen == true) Palette.saffronLight else Palette.mossLight)
            if (chosen == true) {
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).background(Palette.moss, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = Color.White)
                }
            }
            if (mark != null) Box(Modifier.align(Alignment.TopEnd)) { mark() }
        }
        WholeWords(name, Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            textAlign = TextAlign.Center)
        if (line.isNotEmpty()) {
            WholeWords(line, Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.muted, TextAlign.Center)
        }
    }
}

/** How many [PoseTile]s go side by side. */
@Composable
fun tilesInARow() = if (largeFont()) 2 else 3

// ---------- the four answers ----------

/** The four answers as a plant that grows: a sprout, a bud, a flower opening, the lotus. */
private val PLANTS = listOf(R.drawable.answer_1, R.drawable.answer_2, R.drawable.answer_3, R.drawable.lotus)

/** An answer's plant ([reaction], 1 to 4); its word stands beside it, or is given as [description]. */
@Composable
fun Plant(reaction: Int, modifier: Modifier = Modifier, size: Dp = 30.dp, color: Color = Palette.moss, description: String? = null) {
    Icon(painterResource(PLANTS[(reaction - 1).coerceIn(0, 3)]), description, modifier.size(size), tint = color)
}

/** How it went: the four answers, each its plant and its word, side by side; two to a row with a large font. A tap picks
 *  one, and a second tap takes it back (null). */
@Composable
fun Answers(reaction: Int?, pick: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..4).chunked(if (largeFont()) 2 else 4).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { answer ->
                    val on = answer == reaction
                    Surface(
                        selected = on, onClick = { pick(if (on) null else answer) }, modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(14.dp), color = if (on) Palette.moss else Palette.paper,
                        border = BorderStroke(1.5.dp, if (on) Palette.moss else Palette.edge),
                    ) {
                        Column(Modifier.heightIn(min = 80.dp).padding(horizontal = 2.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                            Plant(answer, color = if (on) Color.White else Palette.moss)
                            WholeWords(stringResource(REACTIONS[answer - 1]), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.sp, lineHeight = 16.sp), color = if (on) Color.White else Palette.ink, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

/** Strain or pain, felt or not, beside the way to add a note, which opens under them. */
@Composable
fun StrainAndNote(f: ItemFeedback, change: (ItemFeedback) -> Unit) {
    var noting by rememberSaveable(f.item) { mutableStateOf(f.note.isNotEmpty()) } // open when changing a note said before
    LaunchedEffect(f.note.isNotEmpty()) { if (f.note.isNotEmpty()) noting = true } // and when one comes with the day
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StrainToggle(f.pain, Modifier.weight(1f).fillMaxHeight()) { change(f.copy(pain = !f.pain)) }
            Toggle(stringResource(R.string.add_note), f.note.isNotBlank(), Palette.moss, Modifier.weight(1f).fillMaxHeight(), Icons.Filled.EditNote) { noting = !noting || f.note.isNotEmpty() }
        }
        if (noting) LimitedField(f.note, { change(f.copy(note = it)) }, Limits.NOTE, minLines = 2)
    }
}

/** "Strain or pain", in red once felt. */
@Composable
fun StrainToggle(on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Toggle(stringResource(R.string.mark_strain), on, Palette.danger, modifier, Icons.Filled.Healing, onClick)

/** A choice by itself, on or off: outlined in [color], and filled with it when on. */
@Composable
fun Toggle(words: String, on: Boolean, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    Surface(on, onClick, modifier, shape = CircleShape, color = if (on) color else Color.Transparent, border = BorderStroke(1.5.dp, if (on) color else color.copy(alpha = 0.45f))) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            icon?.let { Icon(it, null, Modifier.size(20.dp), tint = if (on) Color.White else color) }
            WholeWords(words, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp), color = if (on) Color.White else color, textAlign = TextAlign.Center)
        }
    }
}
