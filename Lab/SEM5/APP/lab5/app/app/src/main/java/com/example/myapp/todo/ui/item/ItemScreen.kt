package com.example.myapp.todo.ui.item

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapp.core.Result
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemScreen(itemId: String?, onClose: () -> Unit) {
    val itemViewModel = viewModel<ItemViewModel>(
        factory = ItemViewModel.Factory(itemId)
    )

    val state = itemViewModel.uiState

    var name by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("") }
    var dateOpened by rememberSaveable {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    var amount by rememberSaveable { mutableStateOf("") }

    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(state.loadResult) {
        if (!initialized && state.loadResult is Result.Success) {
            name = state.item.name
            currency = state.item.currency
            dateOpened = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.getDefault()
            ).format(state.item.date_opened)
            amount = if (itemId == null) "" else state.item.ammount.toString()
            initialized = true
        }
    }

    LaunchedEffect(state.submitResult) {
        if (state.submitResult is Result.Success) {
            onClose()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Item") },
                actions = {
                    Button(
                        onClick = {
                            itemViewModel.saveOrUpdateItem(
                                name,
                                currency,
                                dateOpened,
                                amount
                            )
                        },
                        enabled = state.submitResult !is Result.Loading
                    ) {
                        Text("Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            if (state.loadResult is Result.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                if (state.submitResult is Result.Loading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                TextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("Currency") },
                    modifier = Modifier.fillMaxWidth()
                )

                TextField(
                    value = dateOpened,
                    onValueChange = { dateOpened = it },
                    label = { Text("Date opened (yyyy-MM-dd)") },
                    modifier = Modifier.fillMaxWidth()
                )

                TextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.submitResult is Result.Error) {
                    Text(
                        text = "Failed to save item: ${
                            (state.submitResult as Result.Error).exception?.message
                        }"
                    )
                }

                if (state.loadResult is Result.Error) {
                    Text("Failed to load item")
                }
            }
        }
    }
}
