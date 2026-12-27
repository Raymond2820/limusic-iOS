package com.simohypers.limusic.expect.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.simohypers.limusic.expect.topViewController
import com.simohypers.limusic.logger.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVKit.AVRoutePickerView
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIControl
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIView

/**
 * iOS has no API to list or pick Bluetooth and AirPlay outputs, only Apple's route picker. It has no
 * API to open it either, so an invisible AVRoutePickerView is put in the key window and its button is
 * tapped for it. Not under the SwiftUI host's view: UIKit warns against that. If a future iOS gives the
 * picker no button, the tap does nothing and app.log says so.
 */
@Composable
actual fun rememberSystemOutputPicker(): (() -> Unit)? = remember { { SystemRoutePicker.show() } }

private const val TAG = "OutputPicker"
private const val SIZE = 44.0

private object SystemRoutePicker {
    private var picker: AVRoutePickerView? = null

    @OptIn(ExperimentalForeignApi::class)
    fun show() {
        val host = topViewController()?.view?.window
        if (host == null) {
            Logger.w(TAG, "no window to show the route picker from")
            return
        }
        val view =
            picker ?: AVRoutePickerView(frame = CGRectMake(0.0, 0.0, SIZE, SIZE)).also {
                it.prioritizesVideoDevices = false
                it.alpha = 0.011
                it.userInteractionEnabled = false
                picker = it
            }
        if (view.superview != host) {
            view.removeFromSuperview()
            host.addSubview(view)
        }
        // Bottom centre, where the players' controls are, in case iOS anchors its menu to the button.
        host.bounds.useContents {
            view.setFrame(CGRectMake((size.width - SIZE) / 2, size.height - SIZE * 3, SIZE, SIZE))
        }
        val button = view.firstControl()
        if (button == null) {
            Logger.w(TAG, "route picker has no button to tap")
            return
        }
        button.sendActionsForControlEvents(UIControlEventTouchUpInside)
        Logger.i(TAG, "route picker opened")
    }

    private fun UIView.firstControl(): UIControl? {
        subviews.forEach { sub ->
            val view = sub as? UIView ?: return@forEach
            (view as? UIControl)?.let { return it }
            view.firstControl()?.let { return it }
        }
        return null
    }
}
