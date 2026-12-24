package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
actual fun TutorialPlayer(
    videoId: String,
    modifier: Modifier,
    autoPlay: Boolean,
    controller: TutorialPlayerController?
) {
    LaunchedEffect(autoPlay) { controller?.onWarmed?.invoke(); if (autoPlay) controller?.onPlaying?.invoke() }
    Box(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        Text("Tutorial video", color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
actual fun rememberTutorialOrientation(): (Boolean) -> Unit = {}

/** Desktop has no in-app player, so there is nothing to preload. */
@Composable
actual fun TutorialPreloader(videoIds: List<String>, thumbnailUrls: List<String>) {
}
