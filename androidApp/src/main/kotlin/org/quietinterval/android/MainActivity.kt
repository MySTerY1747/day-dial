package org.quietinterval.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.quietinterval.AndroidFocusScreen
import org.quietinterval.androidFocusController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AndroidFocusScreen(this) }
    }

    override fun onResume() {
        super.onResume()
        androidFocusController(this).refresh()
    }
}
