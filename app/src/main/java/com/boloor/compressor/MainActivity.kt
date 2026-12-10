package com.boloor.compressor

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.boloor.compressor.ui.BoloorScreen
import com.boloor.compressor.ui.CompressorViewModel
import com.boloor.compressor.ui.theme.BoloorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            BoloorTheme {
                val vm: CompressorViewModel = viewModel()
                BoloorScreen(viewModel = vm)
            }
        }
    }
}
