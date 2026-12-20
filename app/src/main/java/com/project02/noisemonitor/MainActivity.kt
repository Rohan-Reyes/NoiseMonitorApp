package com.project02.noisemonitor

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.project02.noisemonitor.data.NoiseMonitorApi
import com.project02.noisemonitor.ui.NoiseMonitorScreen
import com.project02.noisemonitor.ui.NoiseMonitorViewModel
import com.project02.noisemonitor.ui.theme.NoiseMonitorTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: NoiseMonitorViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedUrl = prefs.getString(KEY_BASE_URL, NoiseMonitorApi.DEFAULT_BASE_URL)
            ?: NoiseMonitorApi.DEFAULT_BASE_URL

        viewModel = ViewModelProvider(
            this,
            NoiseMonitorViewModel.factory(
                initialBaseUrl = savedUrl,
                onPersistBaseUrl = { url ->
                    prefs.edit().putString(KEY_BASE_URL, url).apply()
                }
            )
        )[NoiseMonitorViewModel::class.java]

        setContent {
            NoiseMonitorTheme {
                NoiseMonitorScreen(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.startPolling()
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopPolling()
    }

    companion object {
        private const val PREFS_NAME = "noise_monitor_prefs"
        private const val KEY_BASE_URL = "device_base_url"
    }
}
