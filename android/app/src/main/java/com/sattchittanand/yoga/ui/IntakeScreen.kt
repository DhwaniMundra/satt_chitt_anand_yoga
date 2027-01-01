package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Intake
import com.sattchittanand.yoga.IntakeRating
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R

val FOODS = listOf("vegetarian" to R.string.food_vegetarian, "eggetarian" to R.string.food_eggetarian,
    "non_vegetarian" to R.string.food_non_vegetarian, "vegan" to R.string.food_vegan)
val PAIN_AREAS = listOf("knee" to R.string.pain_knee, "back" to R.string.pain_back, "neck" to R.string.pain_neck,
    "shoulder" to R.string.pain_shoulder, "hip" to R.string.pain_hip, "other" to R.string.pain_other)

/** The pain areas ticked, kept through a rotation. */
private val PainSaver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { it.toMutableStateList() })

/** The self-assessment, kept through a rotation: each pose as [item, reaction (0 for none), strain or pain]. */
private val RatingsSaver = listSaver<SnapshotStateList<IntakeRating>, List<Any>>(
    save = { ratings -> ratings.map { listOf(it.item, it.reaction ?: 0, it.pain) } },
    restore = { saved -> saved.map { (item, reaction, pain) -> IntakeRating(item as String, (reaction as Int).takeIf { it > 0 }, pain as Boolean) }.toMutableStateList() },
)

/** The intake: a student's answers about themselves, for the teacher. Every one is the student's to give or not, now
 *  or later, from the waiting card or the Me tab: nothing waits on them. It opens with the answers already given, and
 *  a send replaces them, so an answer cleared here is taken back. */
@Composable
fun IntakeScreen(vm: AppViewModel, close: () -> Unit) {
    BackHandler(onBack = close)
    LaunchedEffect(Unit) { vm.loadIntake() }
    if (!vm.intakeRead) return Waiting(vm, vm::loadIntake)
    IntakeForm(vm, vm.intake, close)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntakeForm(vm: AppViewModel, before: Intake?, close: () -> Unit) {
    val teacher = LocalTeacher.current
    val curricula = vm.curricula
    val assessment = remember { vm.assessment() }
    var age by rememberSaveable { mutableStateOf(before?.age?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(before?.heightCm?.toString().orEmpty()) }
    var weight by rememberSaveable { mutableStateOf(before?.weightKg?.toString().orEmpty()) }
    var food by rememberSaveable { mutableStateOf(before?.food) }
    var meals by rememberSaveable { mutableStateOf(before?.meals.orEmpty()) }
    val pain = rememberSaveable(saver = PainSaver) { mutableStateListOf<String>().apply { before?.pain?.let { addAll(it) } } }
    var painNote by rememberSaveable { mutableStateOf(before?.painNote.orEmpty()) }
    val ratings = rememberSaveable(saver = RatingsSaver) {
        mutableStateListOf<IntakeRating>().apply {
            assessment.forEach { (item, _) -> add(before?.ratings?.firstOrNull { it.item == item } ?: IntakeRating(item, null, false)) }
        }
    }
    val thanks = stringResource(R.string.intake_thanks, teacher)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(stringResource(R.string.intake_title), close)
        // Who sees these answers, and what for, before any is given.
        Text(stringResource(R.string.intake_consent, teacher), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        NumberField(age, { age = it }, Icons.Filled.Cake, R.string.age, Limits.AGE)
        NumberField(height, { height = it }, Icons.Filled.Straighten, R.string.height_cm, Limits.HEIGHT_CM)
        NumberField(weight, { weight = it }, Icons.Filled.MonitorWeight, R.string.weight_kg, Limits.WEIGHT_KG)
        Heading(Icons.Filled.Restaurant, R.string.food_title)
        Choices(FOODS.map { stringResource(it.second) }, FOODS.indexOfFirst { it.first == food }.takeIf { it >= 0 }, perRow = 2) { i ->
            food = FOODS[i].first.takeIf { it != food } // a second tap takes the answer back
        }
        LimitedField(meals, { meals = it }, Limits.MEALS, placeholder = { Text(stringResource(R.string.meals_hint)) })
        Heading(Icons.Filled.Healing, R.string.pain_title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PAIN_AREAS.forEach { (key, label) -> Toggle(stringResource(label), key in pain, Palette.danger) { if (key in pain) pain.remove(key) else pain.add(key) } }
        }
        LimitedField(painNote, { painNote = it }, Limits.PAIN_NOTE, placeholder = { Text(stringResource(R.string.pain_note_hint)) })
        Heading(Icons.Filled.SelfImprovement, R.string.assessment_title)
        Text(stringResource(R.string.assessment_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        assessment.forEachIndexed { i, (item, how) ->
            val r = ratings[i]
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PosePicture(item, Modifier.size(64.dp))
                    Column(Modifier.weight(1f)) {
                        Text(curricula?.library?.get(item)?.short(vm.prefs.lang) ?: item, style = MaterialTheme.typography.titleMedium)
                        Text(how, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    }
                }
                Answers(r.reaction) { ratings[i] = r.copy(reaction = it) }
                StrainToggle(r.pain) { ratings[i] = r.copy(pain = !r.pain) }
            }
        }
        // A number may be left empty; one typed is checked as the server checks it.
        val inRange = listOf(age to Limits.AGE, height to Limits.HEIGHT_CM, weight to Limits.WEIGHT_KG).all { (typed, range) ->
            typed.isEmpty() || typed.toIntOrNull() in range
        }
        val intake = Intake(age.toIntOrNull(), height.toIntOrNull(), weight.toIntOrNull(), food, meals.trim().ifEmpty { null }, pain.toList(),
            painNote.trim().ifEmpty { null }, ratings.toList())
        val given = intake.age != null || intake.heightCm != null || intake.weightKg != null || intake.food != null || intake.meals != null ||
            intake.pain.isNotEmpty() || intake.painNote != null || intake.ratings.any { it.said }
        // Something to send: an answer, or answers given before that are now all taken back.
        val ready = inRange && (given || before != null)
        val saving = vm.saving("intake")
        Button(
            onClick = { if (!saving) vm.saveIntake(intake, thanks, close) },
            enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { SavingLabel(stringResource(R.string.send_to, teacher), saving) }
    }
}

@Composable
private fun Heading(icon: ImageVector, words: Int) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = Palette.rust)
        Text(stringResource(words), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    }
}

/** A whole number checked as the server checks it: outside [range], the field says the range. */
@Composable
private fun NumberField(typed: String, set: (String) -> Unit, icon: ImageVector, label: Int, range: IntRange) {
    val outside = typed.toIntOrNull()?.let { it !in range } == true
    OutlinedTextField(
        typed, { set(it.filter(Char::isDigit).take(3)) }, label = { Text(stringResource(label)) }, singleLine = true, leadingIcon = { Icon(icon, null, tint = Palette.rust) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), isError = outside, colors = fieldColors(),
        supportingText = if (outside) ({ Text(stringResource(R.string.range_hint, range.first, range.last)) }) else null,
    )
}
