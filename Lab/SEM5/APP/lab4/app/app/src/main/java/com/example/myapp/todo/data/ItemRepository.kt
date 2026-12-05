package com.example.myapp.todo.data

import android.util.Log
import com.example.myapp.core.TAG
import com.example.myapp.core.data.remote.Api
import com.example.myapp.todo.data.local.ItemDao
import com.example.myapp.todo.data.remote.ItemEvent
import com.example.myapp.todo.data.remote.ItemService
import com.example.myapp.todo.data.remote.ItemWsClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

class ItemRepository(
    private val itemService: ItemService,
    private val itemWsClient: ItemWsClient,
    private val itemDao: ItemDao
) {
    private var token: String? = null

    val itemStream by lazy { itemDao.getAll() }

    init {
        Log.d(TAG, "init")
    }

    private fun getBearerToken() = "Bearer ${Api.tokenInterceptor.token}"

    suspend fun refresh() {
        Log.d(TAG, "refresh started")
        try {
            val items = itemService.find(authorization = getBearerToken())
            Log.d(TAG, "Received ${items.size} items: $items")

            itemDao.deleteAll()
            items.forEach { itemDao.insert(it) }

            Log.d(TAG, "Items inserted into Room")
        } catch (e: Exception) {
            Log.e(TAG, "refresh failed", e)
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
                Log.d(TAG, "Item event collected $result")

                if (result.isSuccess) {
                    val itemEvent = result.getOrNull()

                    when (itemEvent?.type) {
                        "created" -> handleItemCreated(itemEvent.payload)
                        "updated" -> handleItemUpdated(itemEvent.payload)
                        "deleted" -> handleItemDeleted(itemEvent.payload)
                    }
                }
            }
        }
    }

    suspend fun closeWsClient() {
        Log.d(TAG, "closeWsClient")

        withContext(Dispatchers.IO) {
            itemWsClient.closeSocket()
        }
    }

    suspend fun getItemEvents(): Flow<Result<ItemEvent>> = callbackFlow {
        Log.d(TAG, "getItemEvents started")

        val currentToken = token
        if (currentToken.isNullOrEmpty()) {
            close(IllegalStateException("Cannot open WebSocket without a token"))
            return@callbackFlow
        }

        itemWsClient.openSocket(
            token = currentToken,
            onEvent = { itemEvent ->
                Log.d(TAG, "onEvent $itemEvent")

                if (itemEvent != null) {
                    trySend(Result.success(itemEvent))
                }
            },
            onClosed = {
                close()
            },
            onFailure = {
                close()
            }
        )

        awaitClose {
            itemWsClient.closeSocket()
        }
    }

    suspend fun update(item: Item): Item {
        Log.d(TAG, "update $item...")

        val updatedItem = itemService.update(
            itemId = item._id,
            item = item,
            authorization = getBearerToken()
        )

        handleItemUpdated(updatedItem)
        Log.d(TAG, "update succeeded")

        return updatedItem
    }

    suspend fun save(item: Item): Item {
        Log.d(TAG, "save $item...")

        val createdItem = itemService.create(
            item = item,
            authorization = getBearerToken()
        )

        handleItemCreated(createdItem)
        Log.d(TAG, "save succeeded")

        return createdItem
    }

    private suspend fun handleItemDeleted(item: Item) {
        Log.d(TAG, "handleItemDeleted $item")
        itemDao.delete(item)
    }

    private suspend fun handleItemUpdated(item: Item) {
        Log.d(TAG, "handleItemUpdated $item")
        itemDao.update(item)
    }

    private suspend fun handleItemCreated(item: Item) {
        Log.d(TAG, "handleItemCreated $item")
        itemDao.insert(item)
    }

    suspend fun deleteAll() {
        itemDao.deleteAll()
    }

    fun setToken(token: String) {
        this.token = token
    }
}
