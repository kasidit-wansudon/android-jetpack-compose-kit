package com.oakstack.composekit

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag

/** What is on the screen where this node is. `captureToImage` waits for a redraw that Robolectric never does. */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.pictureOf(tag: String): PixelMap {
    val area = onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
    val whole = runOnIdle {
        val view = activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }
    return Bitmap.createBitmap(whole, area.left.toInt(), area.top.toInt(), area.width.toInt(), area.height.toInt())
        .asImageBitmap().toPixelMap()
}
