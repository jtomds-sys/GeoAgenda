package com.geoagenda.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.geoagenda.app.geofence.NotificationHelper
import com.geoagenda.app.ui.main.GeoAgendaScreen
import com.geoagenda.app.ui.theme.GeoAgendaTheme
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Configuration.getInstance().userAgentValue = packageName
        NotificationHelper.ensureChannel(this)

        enableEdgeToEdge()
        setContent {
            GeoAgendaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GeoAgendaScreen()
                }
            }
        }
    }
}
