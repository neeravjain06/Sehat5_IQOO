package com.team1032.sehat5.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.theme.SehatTheme

// Light + dark previews of every shared component. Text here is preview-only sample copy.

@Preview(name = "Light", widthDp = 390)
@Preview(name = "Dark", widthDp = 390, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class LightDark

@Composable
private fun Frame(content: @Composable () -> Unit) = SehatTheme {
    Surface(color = Sehat.colors.background) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() } }
}

@LightDark @Composable
private fun ButtonsPreview() = Frame {
    BigButton("Start check", {}, leading = { PlayIcon() })
    BigButton("My results", {}, outlined = true)
    BigButton("Disabled", {}, enabled = false)
    ElderLink("Not now", {})
}

@LightDark @Composable
private fun TilesPreview() = Frame {
    ChoiceTile("Family", selected = true, onClick = {}, sub = "One person at home")
    ChoiceTile("ASHA", selected = false, onClick = {}, sub = "Several people")
    ElderTextField("", {}, "Name")
}

@LightDark @Composable
private fun CardPreview() = Frame {
    ElderCard {
        ElderRow("Today's medicines", divider = false, bold = true)
        ElderRow("Morning") { Text("Taken", color = Sehat.colors.ok, style = MaterialTheme.typography.titleLarge) }
        ElderRow("Night") { Text("9:00 PM", color = Sehat.colors.muted) }
    }
    NoteBox("Before you start", "Clear space around the chair.")
    Badge("Needs attention", Sehat.colors.stop)
}

@LightDark @Composable
private fun BannerPreview() = SehatTheme { DemoBanner() }

@LightDark @Composable
private fun StepFramePreview() = SehatTheme {
    Box(Modifier.padding(0.dp)) {
        StepFrame(index = 2, attempt = 0, total = 8, title = "Standing up", onStop = {}, onRepeat = {}) {
            Text("Stand up, sit down. Arms crossed.")
        }
    }
}

@LightDark @Composable
private fun ScenePreview() = SehatTheme {
    Surface(color = Sehat.colors.background) {
        Box {
            MountainHeader()
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Buddy(BuddyKind.Sun, 72.dp); Buddy(BuddyKind.Blob, 72.dp); Buddy(BuddyKind.Calm, 72.dp)
                ThemeCord({})
            }
        }
    }
}
