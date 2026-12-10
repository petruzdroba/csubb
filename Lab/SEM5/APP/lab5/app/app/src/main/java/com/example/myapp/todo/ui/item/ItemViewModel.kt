package com.example.myapp.todo.ui.item

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.myapp.MyApplication
import com.example.myapp.core.Result
import com.example.myapp.core.TAG
import com.example.myapp.todo.data.Item
import com.example.myapp.todo.data.ItemRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

data class ItemUiState(
    val itemId: String? = null,
    val item: Item = Item("", "", "", Date(), 0.0),
    var loadResult: Result<Item>? = null,
    var submitResult: Result<Item>? = null,
)

class ItemViewModel(
    private val itemId: String?,
    private val itemRepository: ItemRepository
) : ViewModel() {

    var uiState: ItemUiState by mutableStateOf(
        ItemUiState(loadResult = Result.Loading)
    )
        private set

    init {
        Log.d(TAG, "init")

        if (itemId != null) {
            loadItem()
        } else {
            uiState = uiState.copy(loadResult = Result.Success(uiState.item))
        }
    }

    fun loadItem() {
        viewModelScope.launch {
            itemRepository.itemStream.collect { items ->
                if (uiState.loadResult !is Result.Loading) return@collect

                val item = items.find { it._id == itemId }
                    ?: uiState.item

                uiState = uiState.copy(
                    item = item,
                    loadResult = Result.Success(item)
                )
            }
        }
    }

    fun saveOrUpdateItem(
        name: String,
        currency: String,
        dateOpened: String,
        amount: String
    ) {
        viewModelScope.launch {
            try {
                uiState = uiState.copy(submitResult = Result.Loading)

                val date = SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.getDefault()
                ).apply {
                    isLenient = false
                }.parse(dateOpened) ?: throw IllegalArgumentException("Invalid date")

                val item = uiState.item.copy(
                    _id = itemId ?: "",
                    name = name,
                    currency = currency,
                    date_opened = date,
                    ammount = amount.toDouble()
                )

                val savedItem = if (itemId == null) {
                    itemRepository.save(item)
                } else {
                    itemRepository.update(item)
                }

                uiState = uiState.copy(
                    item = savedItem,
                    submitResult = Result.Success(savedItem)
                )
            } catch (e: Exception) {
                Log.e(TAG, "saveOrUpdateItem failed", e)
                uiState = uiState.copy(submitResult = Result.Error(e))
            }
        }
    }

    companion object {
        fun Factory(itemId: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val app =
                        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                                as MyApplication

                    ItemViewModel(itemId, app.container.itemRepository)
                }
            }
    }
}
