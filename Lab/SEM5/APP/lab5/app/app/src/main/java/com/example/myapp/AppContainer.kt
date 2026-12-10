package com.example.myapp

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.preferencesDataStore
import com.example.myapp.auth.data.AuthRepository
import com.example.myapp.auth.data.remote.AuthDataSource
import com.example.myapp.core.TAG
import com.example.myapp.core.data.UserPreferencesRepository
import com.example.myapp.core.data.remote.Api
import com.example.myapp.core.data.remote.HealthService
import com.example.myapp.todo.data.ItemRepository
import com.example.myapp.todo.data.remote.ItemService
import com.example.myapp.todo.data.remote.ItemWsClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

val Context.userPreferencesDataStore by preferencesDataStore(
    name = "user_preferences"
)

class AppContainer(val context: Context) {
    init {
        Log.d(TAG, "init")
    }

    private val itemService: ItemService =
        Api.retrofit.create(ItemService::class.java)

    private val itemWsClient: ItemWsClient =
        ItemWsClient(Api.okHttpClient)

    private val authDataSource: AuthDataSource =
        AuthDataSource()

    private val database: MyAppDatabase by lazy {
        MyAppDatabase.getDatabase(context)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context.userPreferencesDataStore)
    }

    private val healthService: HealthService =
        Api.retrofit.create(HealthService::class.java);

    val itemRepository: ItemRepository by lazy {
        ItemRepository(
            context.applicationContext,
            itemService,
            itemWsClient,
            database.itemDao(),
            userPreferencesRepository,
            healthService
        )
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(authDataSource)
    }

    private val monitorScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun startHealthMonitor() {
        monitorScope.launch {
            while (isActive) {
                itemRepository.checkServerAndSync()
                delay(6_000.milliseconds)
            }
        }
    }
}
