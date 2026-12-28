package com.dailydua.tracker.ui

import com.dailydua.tracker.data.t
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dailydua.tracker.platform.Posters
import com.dailydua.tracker.platform.appContext

/** The poster, over the app, until it is closed. It fits any screen with Close always in view. */
@Composable
fun PosterDialog() {
    val poster = Posters.current ?: return
    val context = appContext()
    Dialog(onDismissRequest = { Posters.seen(context) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 32.dp).testTag("poster"), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                poster.picture,
                contentDescription = poster.text,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Pill(t("Close", "Fermer"), filled = true, horizontalPadding = 36.dp) { Posters.seen(context) }
        }
    }
}
