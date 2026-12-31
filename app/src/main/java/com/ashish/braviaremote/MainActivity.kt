package com.ashish.braviaremote

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ashish.braviaremote.protocol.KeyDirection
import com.ashish.braviaremote.protocol.RemoteKeys
import com.ashish.braviaremote.ui.BraviaRemoteTheme
import com.ashish.braviaremote.ui.RemoteScreen
import com.ashish.braviaremote.ui.RemoteViewModel

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            BraviaRemoteTheme {
                RemoteScreen(vm)
            }
        }
    }

    // Use the phone's physical Volume Up/Down buttons to control TV volume!
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (vm.hwVolKeys.value && vm.state.value.connected) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    vm.sendKey(RemoteKeys.VOLUME_UP, KeyDirection.SHORT)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    vm.sendKey(RemoteKeys.VOLUME_DOWN, KeyDirection.SHORT)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
