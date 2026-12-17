package com.team1032.sehat5

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team1032.sehat5.ui.theme.Sehat5Theme

// Single activity. AppCompatActivity (not ComponentActivity) so the per-app Hindi locale
// also applies on Android 8 to 12.
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Sehat5Theme { HomePlaceholder() }
        }
    }
}

// TODO(Sahil): replace with Navigation Compose host (home, onboarding, consent, check, results).
@Composable
private fun HomePlaceholder() {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.home_title), fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.home_tagline), fontSize = 24.sp)
            Text(stringResource(R.string.screening_disclaimer), fontSize = 24.sp)
        }
    }
}
