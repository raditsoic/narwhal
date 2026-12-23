package xyz.narwhal.shell

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import xyz.narwhal.shell.data.local.NarwhalDatabase
import xyz.narwhal.shell.data.remote.HubApiClient
import xyz.narwhal.shell.data.repository.NarwhalRepository
import xyz.narwhal.shell.ui.shell.NarwhalApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = NarwhalDatabase.getInstance(applicationContext)
        val api = HubApiClient(baseUrl = BuildConfig.HUB_BASE_URL)
        val repository = NarwhalRepository(dao = db.narwhalDao(), api = api)

        setContent {
            NarwhalApp(repository = repository)
        }
    }
}
