package com.team1032.sehat5.ui.guide

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Box
import com.team1032.sehat5.R

/** The bear's faces, all cut from one picture so it stays the same bear. The soft shadow is part of the image. */
internal enum class BearFace(@DrawableRes val image: Int) {
    IDLE(R.drawable.guide_bear_idle), LISTEN(R.drawable.guide_bear_listen), UNSURE(R.drawable.guide_bear_unsure), POINT(R.drawable.guide_bear_point)
}

internal fun faceFor(s: GuideState): BearFace = when {
    s is GuideState.Open && s.listening -> BearFace.LISTEN
    s is GuideState.Open && s.unsure -> BearFace.UNSURE
    s is GuideState.Pointing -> BearFace.POINT
    else -> BearFace.IDLE
}

/** Just the bear and the shadow on the ground under it. No text: whoever shows it says what it does. */
@Composable
internal fun Bear(face: BearFace, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).drawBehind {
            val at = Offset(this.size.width / 2, this.size.height * 0.955f)
            scale(1f, 0.15f, at) {
                drawCircle(Brush.radialGradient(listOf(Color(0x6B1B2368), Color.Transparent), at, this.size.width * 0.34f), this.size.width * 0.34f, at)
            }
        },
    ) { Image(painterResource(face.image), contentDescription = null, modifier = Modifier.fillMaxSize()) }
}
