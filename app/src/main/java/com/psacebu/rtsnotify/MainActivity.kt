package com.psacebu.rtsnotify

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.psacebu.rtsnotify.data.local.AppDatabase
import com.psacebu.rtsnotify.data.repository.ClientRepository
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.AppViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        AppVisibilityTracker.onActivityStarted()
    }

    override fun onStop() {
        AppVisibilityTracker.onActivityStopped()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(applicationContext)
        val repository = ClientRepository(
            clientDao = database.clientDao(),
            actionLogDao = database.actionLogDao(),
        )
        val factory = AppViewModelFactory(repository)

        setContent {
            val appViewModel: AppViewModel = viewModel(factory = factory)
            LaunchedEffect(Unit) {
                appViewModel.ensureInitialData(applicationContext)
            }
            RtsNotifierApp(viewModel = appViewModel)
        }
    }
}
