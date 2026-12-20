package com.team1032.sehat5.ui.guide

import android.view.View
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics

private val GuideOwn = SemanticsPropertyKey<Boolean>("GuideOwn")

/** Marks the helper's own parts, so the bear does not try to avoid itself. */
internal fun Modifier.guideOwn(): Modifier = semantics { set(GuideOwn, true) }

/**
 * The buttons and texts now on the screen, from the same tree TalkBack reads. This way the bear keeps clear
 * of every screen's buttons without those screens knowing about it. Empty if the tree can't be read.
 * The unmerged tree, so a card read out as one (mergeDescendants) counts its text lines, not its whole
 * area with the picture; a card you can tap still counts whole, since the tap sits on the card itself.
 */
internal fun View.guideObstacles(): List<GuideObstacle> {
    val root = runCatching { (this as? RootForTest)?.semanticsOwner?.unmergedRootSemanticsNode }.getOrNull() ?: return emptyList()
    val out = mutableListOf<GuideObstacle>()
    fun visit(n: SemanticsNode) {
        if (n.config.getOrNull(GuideOwn) == true) return
        val b: Rect = n.boundsInRoot
        val button = n.config.getOrNull(SemanticsActions.OnClick) != null || n.config.getOrNull(SemanticsActions.SetText) != null
        // An empty label (the reskin's step line on Home) takes no room on screen.
        val text = n.config.getOrNull(SemanticsProperties.Text)?.any { it.isNotBlank() } == true
        if ((button || text) && b.width > 0f && b.height > 0f) out += GuideObstacle(b, button)
        n.children.forEach(::visit)
    }
    runCatching { visit(root) }
    return out
}
