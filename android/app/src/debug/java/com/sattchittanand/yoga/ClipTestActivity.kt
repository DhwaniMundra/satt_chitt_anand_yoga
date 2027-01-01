package com.sattchittanand.yoga

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.clips.ClipsViewModel
import com.sattchittanand.yoga.ui.BackHeader
import com.sattchittanand.yoga.ui.Choices
import com.sattchittanand.yoga.ui.ClipToGive
import com.sattchittanand.yoga.ui.ClipToWatch
import com.sattchittanand.yoga.ui.Palette
import com.sattchittanand.yoga.ui.SectionCard
import com.sattchittanand.yoga.ui.YogaTheme
import com.sattchittanand.yoga.ui.errorText

/** The clips on a screen of their own, with the account the app is signed in to. */
class ClipTestActivity : ComponentActivity() {
    private val vm: ClipsViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.inAppLanguage())

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val teacher = Prefs(this).role == "teacher"
        setContent { YogaTheme { Surface(Modifier.fillMaxSize(), color = Palette.cream) { ClipTest(vm, teacher, ::finish) } } }
    }
}

private val ITEMS = listOf("bhujangasana" to R.string.clip_test_bhujangasana, "tadasana" to R.string.clip_test_tadasana, "vajrasana" to R.string.clip_test_vajrasana)

@Composable
private fun ClipTest(vm: ClipsViewModel, teacher: Boolean, close: () -> Unit) {
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val (item, name) = ITEMS[chosen]
    val title = stringResource(name)
    val clip = vm.clips[item]
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(stringResource(R.string.clip_test), close)
        Choices(ITEMS.map { stringResource(it.second) }, chosen) { chosen = it }
        SectionCard {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (clip == null) Text(stringResource(R.string.clip_test_none), color = Palette.muted)
            else if (vm.picked == null && vm.upload == null) ClipToWatch(vm, clip, title) { Icon(painterResource(R.drawable.ic_lotus), null, Modifier.size(72.dp), tint = Palette.moss) }
            if (teacher) ClipToGive(vm, item, clip)
        }
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        TextButton(onClick = { vm.refresh() }) { Text(stringResource(R.string.refresh)) }
    }
}
