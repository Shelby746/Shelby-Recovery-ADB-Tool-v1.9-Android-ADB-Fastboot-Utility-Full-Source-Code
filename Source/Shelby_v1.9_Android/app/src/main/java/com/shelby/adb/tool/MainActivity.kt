package com.shelby.adb.tool

import android.content.Intent
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.shelby.adb.tool.ui.ShelbyRoot
import com.shelby.adb.tool.ui.ShelbyTheme
import com.shelby.adb.tool.ui.ShelbyViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ShelbyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent scrims so the AMOLED canvas runs edge to edge with no grey bar seam.
        // Icons stay light because every surface behind them is pure black.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ShelbyTheme {
                ShelbyRoot(viewModel)
            }
        }
        handleUsbIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleUsbIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDevices()
    }

    private fun handleUsbIntent(intent: Intent?) {
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            viewModel.refreshDevices()
        }
    }
}
