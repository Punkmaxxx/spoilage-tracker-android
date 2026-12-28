package com.grocerysuite.spoilage

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.grocerysuite.core.scanner.HidCapture
import com.grocerysuite.core.ui.AuthGate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuthGate(appTitle = "Spoilage Tracker") { session, actions ->
                SpoilageApp(session, actions)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (HidCapture.handle(event)) return true
        return super.dispatchKeyEvent(event)
    }
}
