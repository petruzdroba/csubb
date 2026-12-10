package com.example.myapp.todo.data

import android.util.Log
import com.example.myapp.core.TAG
import com.example.myapp.core.data.UserPreferencesRepository
import com.example.myapp.core.data.remote.Api
import com.example.myapp.core.data.remote.HealthService
import com.example.myapp.todo.data.local.ItemDao
import com.example.myapp.todo.data.remote.ItemEvent
import com.example.myapp.todo.data.remote.ItemService
import com.example.myapp.todo.data.remote.ItemWsClient
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.Context
import com.example.myapp.todo.worker.SyncWorkScheduler

class ItemRepository(
    private val context: Context,
    private val itemService: ItemService,
    private val itemWsClient: ItemWsClient,
    private val itemDao: ItemDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val healthService: HealthService
) {
    private var token: String? = null
    private val syncMutex = Mutex()

    val itemStream by lazy { itemDao.getAll() }
    val pendingCount by lazy { itemDao.getPendingCount() }

    private val _isOnline = MutableStateFlow<Boolean?>(null)
    val isOnline: StateFlow<Boolean?> = _isOnline.asStateFlow()

    private fun getBearerToken(): String {
        val currentToken = Api.tokenInterceptor.token
            ?: throw IllegalStateException("Authentication token not available")

        return "Bearer $currentToken"
    }

    private suspend fun updateItemsCache() {
        preferencesRepository.saveItemsCache(itemDao.getAllOnce())
    }


    suspend fun refresh() {
        Log.d(TAG, "refresh started")

        try {
            syncPending()

            val serverItems = itemService.find(
                authorization = getBearerToken(),
                limit = 100
            )

            val pendingItems = itemDao.getPendingSync()
            val pendingIds = pendingItems.map { it._id }.toSet()

            itemDao.deleteSyncedItems()

            val itemsToInsert = serverItems
                .filter { it._id !in pendingIds }
                .map {
                    it.copy(
                        isPendingSync = false,
                        isDeleted = false,
                        isNew = false
                    )
                }

            itemDao.insertAll(itemsToInsert)
            updateItemsCache()

            Log.d(TAG, "Refresh completed: ${serverItems.size} server items")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "refresh failed; using local data", e)

            val localItems = itemDao.getAllOnce()
            if (localItems.isEmpty()) {
                val cachedItems = preferencesRepository.readItemsCache()
                if (cachedItems.isNotEmpty()) {
                    itemDao.insertAll(cachedItems)
                }
            }
        }
    }

    suspend fun save(item: Item): Item {
        val localItem = item.copy(
            _id = UUID.randomUUID().toString(),
            isPendingSync = true,
            isDeleted = false,
            isNew = true
        )

        if (!isServerAvailable()) {
            itemDao.insert(localItem)
            updateItemsCache()
            scheduleBackgroundSync()
            Log.d(TAG, "save stored locally; server unavailable")
            return localItem
        }

        return try {
            val createdItem = itemService.create(
                item = localItem,
                authorization = getBearerToken()
            ).copy(
                isPendingSync = false,
                isDeleted = false,
                isNew = false
            )

            itemDao.insert(createdItem)
            updateItemsCache()
            Log.d(TAG, "save succeeded on server")
            createdItem
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "save failed; storing item locally", e)
            itemDao.insert(localItem)
            updateItemsCache()
            scheduleBackgroundSync()
            localItem
        }
    }

    suspend fun update(item: Item): Item {
        val existing = itemDao.findById(item._id)
        val isNew = existing?.isNew == true

        val updatedLocal = item.copy(
            isPendingSync = true,
            isDeleted = false,
            isNew = isNew
        )

        if (!isServerAvailable()) {
            itemDao.insert(updatedLocal)
            updateItemsCache()
            scheduleBackgroundSync()
            Log.d(TAG, "update stored locally; server unavailable")
            return updatedLocal
        }

        return try {
            val serverItem = (
                    if (isNew) {
                        itemService.create(
                            item = updatedLocal,
                            authorization = getBearerToken()
                        )
                    } else {
                        itemService.update(
                            itemId = updatedLocal._id,
                            item = updatedLocal,
                            authorization = getBearerToken()
                        )
                    }
                    ).copy(
                    isPendingSync = false,
                    isDeleted = false,
                    isNew = false
                )

            if (isNew) {
                itemDao.deleteById(updatedLocal._id)
            }

            itemDao.insert(serverItem)
            updateItemsCache()
            Log.d(TAG, "update succeeded on server")
            serverItem
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "update failed; storing item locally", e)
            itemDao.insert(updatedLocal)
            updateItemsCache()
            scheduleBackgroundSync()
            updatedLocal
        }
    }

    suspend fun delete(item: Item) {
        if (item.isNew) {
            itemDao.deleteById(item._id)
            updateItemsCache()
            return
        }

        if (!isServerAvailable()) {
            itemDao.insert(
                item.copy(
                    isPendingSync = true,
                    isDeleted = true
                )
            )
            updateItemsCache()
            scheduleBackgroundSync()
            Log.d(TAG, "delete marked pending; server unavailable")
            return
        }

        try {
            itemService.delete(
                itemId = item._id,
                authorization = getBearerToken()
            )

            itemDao.deleteById(item._id)
            Log.d(TAG, "delete succeeded on server")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "delete failed; marking item pending", e)

            itemDao.insert(
                item.copy(
                    isPendingSync = true,
                    isDeleted = true
                )
            )

            scheduleBackgroundSync()
        }

        updateItemsCache()
    }

    suspend fun hasPendingSync(): Boolean {
        return itemDao.getPendingSync().isNotEmpty()
    }

    suspend fun syncPending() {
        if (!isServerAvailable()) {
            Log.w(TAG, "Cannot sync: server unavailable")
            return
        }

        syncMutex.withLock {
            val pendingItems = itemDao.getPendingSync()

            Log.d(TAG, "Starting sync: ${pendingItems.size} pending items")

            for (pending in pendingItems) {
                val current = itemDao.findById(pending._id) ?: continue
                if (!current.isPendingSync) continue

                try {
                    when {
                        current.isDeleted -> {
                            if (!current.isNew) {
                                itemService.delete(
                                    itemId = current._id,
                                    authorization = getBearerToken()
                                )
                            }

                            itemDao.deleteById(current._id)
                        }

                        current.isNew -> {
                            val created = itemService.create(
                                item = current,
                                authorization = getBearerToken()
                            ).copy(
                                isPendingSync = false,
                                isDeleted = false,
                                isNew = false
                            )

                            itemDao.deleteById(current._id)
                            itemDao.insert(created)
                        }

                        else -> {
                            val updated = itemService.update(
                                itemId = current._id,
                                item = current,
                                authorization = getBearerToken()
                            ).copy(
                                isPendingSync = false,
                                isDeleted = false,
                                isNew = false
                            )

                            itemDao.insert(updated)
                        }
                    }

                    Log.d(TAG, "Successfully synced item ${current._id}")

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(
                        TAG,
                        "Sync failed for item ${current._id}: ${e.message}",
                        e
                    )
                }
            }

            updateItemsCache()

            val remaining = itemDao.getPendingSync()

            Log.d(
                TAG,
                "Sync finished: ${remaining.size} pending items remain"
            )
        }
    }

    suspend fun openWsClient() {
        Log.d(TAG, "openWsClient")

        val currentToken = token
        if (currentToken.isNullOrEmpty()) {
            Log.d(TAG, "WebSocket not started: token not available")
            return
        }

        withContext(Dispatchers.IO) {
            getItemEvents().collect { result ->
                if (result.isSuccess) {
                    val event = result.getOrNull()

                    when (event?.type) {
                        "created" -> handleItemCreated(event.payload)
                        "updated" -> handleItemUpdated(event.payload)
                        "deleted" -> handleItemDeleted(event.payload)
                    }
                }
            }
        }
    }

    suspend fun closeWsClient() {
        withContext(Dispatchers.IO) {
            itemWsClient.closeSocket()
        }
    }

    suspend fun getItemEvents(): Flow<Result<ItemEvent>> = callbackFlow {
        val currentToken = token
        if (currentToken.isNullOrEmpty()) {
            close(IllegalStateException("Cannot open WebSocket without a token"))
            return@callbackFlow
        }

        itemWsClient.openSocket(
            onEvent = { event ->
                if (event != null) {
                    trySend(Result.success(event))
                }
            },
            onClosed = { close() },
            onFailure = { close() }
        )

        itemWsClient.authorize(currentToken)

        awaitClose {
            itemWsClient.closeSocket()
        }
    }

    private suspend fun handleItemDeleted(item: Item) {
        val local = itemDao.findById(item._id)
        if (local?.isPendingSync != true) {
            itemDao.deleteById(item._id)
            updateItemsCache()
        }
    }

    private suspend fun handleItemUpdated(item: Item) {
        val local = itemDao.findById(item._id)
        if (local?.isPendingSync != true) {
            itemDao.insert(item.copy(isPendingSync = false, isNew = false))
            updateItemsCache()
        }
    }

    private suspend fun handleItemCreated(item: Item) {
        val local = itemDao.findById(item._id)
        if (local?.isPendingSync != true) {
            itemDao.insert(item.copy(isPendingSync = false, isNew = false))
            updateItemsCache()
        }
    }

    suspend fun deleteAll() {
        itemDao.deleteAll()
        preferencesRepository.saveItemsCache(emptyList())
    }

    fun setToken(token: String) {
        this.token = token
    }

    suspend fun isServerAvailable(): Boolean {
        val available = try {
            healthService.check().isSuccessful
        } catch (e: Exception) {
            Log.d(TAG, "Server unavailable: ${e.message}")
            false
        }

        _isOnline.value = available
        return available
    }

    suspend fun checkServerAndSync() {
        if (isServerAvailable()) {
            syncPending()
        }
    }

    private fun scheduleBackgroundSync() {
        SyncWorkScheduler.enqueueNow(context)
    }
}
