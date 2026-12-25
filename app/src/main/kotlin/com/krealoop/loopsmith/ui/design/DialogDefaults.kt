package com.krealoop.loopsmith.ui.design

import androidx.compose.ui.window.DialogProperties

/** All dialogs are button-dismissed only: system back and outside taps do nothing. */
val LockedDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
)
