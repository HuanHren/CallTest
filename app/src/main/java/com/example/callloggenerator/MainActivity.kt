package com.example.callloggenerator

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.callloggenerator.navigation.AppNavigation
import com.example.callloggenerator.ui.theme.CallLogGeneratorTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CallLogGeneratorTheme {
                AppNavigation()
            }
        }
    }
}
