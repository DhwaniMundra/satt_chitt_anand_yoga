package com.sattchittanand.yoga.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.R

/** The studio: its teacher, in his own photo and the studio's words, and what its name means. */
@Composable
fun StudioScreen(vm: AppViewModel) {
    val studio = vm.home?.studio ?: return Waiting(vm, vm::refresh)
    val words = vm.words()
    val photo = teacherPhoto()
    Column(Modifier.fillMaxSize().background(Palette.mossDeep).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(290.dp).background(Palette.clay), contentAlignment = Alignment.Center) {
            if (photo == null) Icon(painterResource(R.drawable.lotus), null, Modifier.padding(bottom = 24.dp).size(180.dp), tint = Palette.moss)
            else Image(painterResource(photo), stringResource(R.string.teacher_photo, words.teacher), Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            Canvas(Modifier.fillMaxWidth().height(40.dp).align(Alignment.BottomCenter)) { // the page's green rises over it as a hill
                drawPath(Path().apply {
                    moveTo(0f, size.height + 1)
                    lineTo(0f, size.height * 0.65f)
                    quadraticTo(size.width / 2, size.height * -0.55f, size.width, size.height * 0.65f)
                    lineTo(size.width, size.height + 1)
                }, Palette.mossDeep)
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (photo != null) Image(painterResource(R.drawable.lotus), null, Modifier.size(52.dp))
            Text("“${words.teacherHeading.trimEnd('।')}”", style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 31.sp, lineBreak = LineBreak.Heading), color = Palette.paper,
                textAlign = TextAlign.Center)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(studio.teacherName, style = MaterialTheme.typography.titleMedium, color = Palette.paper, textAlign = TextAlign.Center)
                Text(studio.teacherTitle, style = MaterialTheme.typography.bodyMedium, color = Palette.mossLight, textAlign = TextAlign.Center)
            }
            KnownFor(words.teacherKnownFor)
            HorizontalDivider(color = Palette.mossLight.copy(alpha = 0.3f))
            Text(stringResource(R.string.name_means), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = Palette.paper)
            NameParts(words.name)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnownFor(words: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        words.forEach { Pill(it, Palette.moss, Color.White) }
    }
}

/** The three parts of the name, each (Devanagari, Latin, meaning); one under another with a large font. */
@Composable
private fun NameParts(parts: List<Triple<String, String, String>>) {
    @Composable fun Part(part: Triple<String, String, String>, modifier: Modifier) {
        val (devanagari, latin, meaning) = part
        Column(modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(devanagari, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp, lineHeight = 42.sp), color = Palette.peach)
            Text(latin, style = MaterialTheme.typography.titleMedium, color = Palette.paper)
            meaning.split(" · ").forEach {
                WholeWords(it, Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.mossLight, TextAlign.Center)
            }
        }
    }
    if (largeFont()) Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { parts.forEach { Part(it, Modifier.fillMaxWidth()) } }
    else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { parts.forEach { Part(it, Modifier.weight(1f)) } }
}

/** The teacher's own photo, drawable-nodpi/teacher_photo, which the studio supplies; null in a build without it. */
@SuppressLint("DiscouragedApi") // a build without the photo has no id for it
@Composable
private fun teacherPhoto(): Int? {
    val context = LocalContext.current
    return remember { context.resources.getIdentifier("teacher_photo", "drawable", context.packageName).takeIf { it != 0 } }
}
