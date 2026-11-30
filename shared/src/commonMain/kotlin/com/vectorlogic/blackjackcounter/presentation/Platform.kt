package com.vectorlogic.blackjackcounter.presentation

import androidx.compose.runtime.Composable

/** System back on Android. The desktop app has no back gesture, so it does nothing there. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** A practice result's date, such as "Nov 30", with the year only when it isn't this year. */
@Composable
expect fun practiceDateLabel(epochMs: Long): String
