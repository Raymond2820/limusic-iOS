package com.simohypers.limusic.expect.ui

import androidx.compose.runtime.Composable

/**
 * Opens the system's own output picker, for platforms where the app can't list and pick outputs
 * itself (iOS: AVRoutePickerView, with the speaker, Bluetooth and AirPlay). Null where the output
 * sheet lists them (Android).
 */
@Composable
expect fun rememberSystemOutputPicker(): (() -> Unit)?
