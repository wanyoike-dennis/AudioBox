package com.inventsolutions.audiobox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.inventsolutions.audiobox.core.theme.AudioBoxTheme
import com.inventsolutions.audiobox.ui.AudioBoxApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AudioBoxTheme {
                AudioBoxApp()
            }
        }
    }
}
