package com.dailydua.tracker.platform

import androidx.compose.ui.graphics.ImageBitmap

data class Poster(val id: String, val text: String, val picture: ImageBitmap)

/** Not on the iPhone yet. */
object Posters {
    val current: Poster? = null
    suspend fun check(context: AppContext) = Unit
    fun seen(context: AppContext) = Unit
}
