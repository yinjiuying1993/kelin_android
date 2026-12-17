package com.kelin.app.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Tap empty space to dismiss the soft keyboard / clear focus.
 * Uses detectTapGestures so scroll / drag children are not stolen.
 */
fun Modifier.kelinDismissKeyboardOnTap(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    pointerInput(focusManager, keyboard) {
        detectTapGestures {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }
}
