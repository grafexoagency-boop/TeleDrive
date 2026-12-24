package com.drdisagree.teledrive.presentation.applock

actual fun elapsedRealtimeMs(): Long = System.nanoTime() / 1_000_000L
