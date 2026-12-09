package com.nivitus.fittrack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.nivitus.fittrack.ui.AppViewModel
import com.nivitus.fittrack.ui.FitTrackApp
import com.nivitus.fittrack.ui.theme.FitTrackTheme

class MainActivity : ComponentActivity() {

    // Survives rotation; scoped to the activity so every screen shares one instance.
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FitTrackTheme {
                FitTrackApp(vm)
            }
        }
    }
}
