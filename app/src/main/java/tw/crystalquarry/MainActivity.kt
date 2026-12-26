package tw.crystalquarry

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.lifecycle.ViewModelProvider
import tw.crystalquarry.ui.QuarryApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0xFF07141F.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF07141F.toInt()))
        val model = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory(application))[GameViewModel::class.java]
        setContent { QuarryApp(model) }
    }
}
