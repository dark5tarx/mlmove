package com.mlmove.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mlmove.app.sync.SyncScheduler
import com.mlmove.app.ui.HomeScreen
import com.mlmove.app.ui.HomeViewModel
import com.mlmove.app.ui.MlMoveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MlMoveTheme {
                val viewModel: HomeViewModel = viewModel()
                HomeScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SyncScheduler.catchUpIfNeeded(this)
    }
}
}
