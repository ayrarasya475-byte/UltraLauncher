package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.database.AppDatabase
import com.example.data.repository.LauncherRepository
import com.example.ui.LauncherViewModel
import com.example.ui.UltraLauncherApp
import com.example.ui.ViewModelFactory

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: LauncherViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Setup local Room DB
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = LauncherRepository(applicationContext, database.launcherDao())
        
        // Instantiate ViewModel
        val factory = ViewModelFactory(application as Application, repository)
        viewModel = ViewModelProvider(this, factory)[LauncherViewModel::class.java]

        setContent {
            UltraLauncherApp(viewModel = viewModel)
        }
    }
}
