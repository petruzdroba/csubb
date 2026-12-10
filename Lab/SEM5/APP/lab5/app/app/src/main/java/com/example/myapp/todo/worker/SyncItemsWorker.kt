
package com.example.myapp.todo.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.myapp.MyApplication
import com.example.myapp.core.data.remote.Api
import com.example.myapp.core.notifications.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class SyncItemsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as MyApplication
            val container = app.container

            if (!container.itemRepository.hasPendingSync()) {
                return Result.success()
            }

            val preferences = container.userPreferencesRepository
                .userPreferencesStream
                .first()

            if (preferences.token.isBlank()) {
                Log.d(TAG, "No authenticated user; skipping background sync")
                return Result.success()
            }

            Api.tokenInterceptor.token = preferences.token

            container.itemRepository.syncPending()

            if (container.itemRepository.hasPendingSync()) {
                Log.w(TAG, "Some items remain pending; retrying")

                NotificationHelper.showSyncFailure(applicationContext)

                Result.retry()
            } else {
                Log.d(TAG, "Background synchronization completed")

                NotificationHelper.showSyncSuccess(applicationContext)

                Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Background synchronization failed", e)

            NotificationHelper.showSyncFailure(applicationContext)

            Result.retry()
        }
    }

    companion object {
        private const val TAG = "SyncItemsWorker"
    }
}
