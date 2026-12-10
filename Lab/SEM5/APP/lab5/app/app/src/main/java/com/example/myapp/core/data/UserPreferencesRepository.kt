package com.example.myapp.core.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.myapp.core.TAG
import com.example.myapp.todo.data.Item
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    private object PreferencesKeys {
        val username = stringPreferencesKey("username")
        val token = stringPreferencesKey("token")
        val itemsCache = stringPreferencesKey("items_cache")
    }

    private val gson = Gson()

    init {
        Log.d(TAG, "init")
    }

    val userPreferencesStream: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { mapUserPreferences(it) }

    suspend fun save(userPreferences: UserPreferences) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.username] = userPreferences.username
            preferences[PreferencesKeys.token] = userPreferences.token
        }
    }

    suspend fun saveItemsCache(items: List<Item>) {
        val json = gson.toJson(items)

        dataStore.edit { preferences ->
            preferences[PreferencesKeys.itemsCache] = json
        }
    }

    suspend fun readItemsCache(): List<Item> {
        val json = dataStore.data.first()[PreferencesKeys.itemsCache]
            ?: return emptyList()

        return try {
            val type = object : TypeToken<List<Item>>() {}.type
            gson.fromJson<List<Item>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Could not read items cache", e)
            emptyList()
        }
    }

    private fun mapUserPreferences(preferences: Preferences) =
        UserPreferences(
            username = preferences[PreferencesKeys.username] ?: "",
            token = preferences[PreferencesKeys.token] ?: ""
        )
}
