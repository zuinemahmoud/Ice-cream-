package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.IceApp
import com.example.ui.IceViewModel
import com.example.ui.LibraryViewModel
import com.example.ui.theme.IceAiHybridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: IceViewModel = viewModel()
            val libraryVm: LibraryViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            IceAiHybridTheme(themeMode = settings.themeMode) {
                IceApp(viewModel = vm, libraryViewModel = libraryVm)
            }
        }
    }
}
