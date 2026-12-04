package com.uvindu.linroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.uvindu.linroid.ui.screens.DevicesScreen
import com.uvindu.linroid.ui.theme.LinroidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LinroidTheme {
                DevicesScreen()
            }
        }
    }
}
