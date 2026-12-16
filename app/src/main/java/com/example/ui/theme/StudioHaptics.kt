package com.example.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

class StudioHaptics(private val view: View) {
  fun tap() {
    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
  }

  fun tick() {
    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
  }

  fun confirm() {
    val constant =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
      } else {
        HapticFeedbackConstants.VIRTUAL_KEY
      }
    view.performHapticFeedback(constant)
  }
}

@Composable
fun rememberStudioHaptics(): StudioHaptics {
  val view = LocalView.current
  return remember(view) { StudioHaptics(view) }
}
