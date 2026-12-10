package com.example.myapp.todo.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.myapp.todo.data.Item
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE isDeleted = 0 ORDER BY date_opened DESC")
    fun getAll(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE isDeleted = 0 ORDER BY date_opened DESC")
    suspend fun getAllOnce(): List<Item>

    @Query("SELECT * FROM items WHERE isPendingSync = 1")
    suspend fun getPendingSync(): List<Item>

    @Query("SELECT COUNT(*) FROM items WHERE isPendingSync = 1")
    fun getPendingCount(): Flow<Int>

    @Query("SELECT * FROM items WHERE _id = :id LIMIT 1")
    suspend fun findById(id: String): Item?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: Item)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Item>)

    @Update
    suspend fun update(item: Item)

    @Delete
    suspend fun delete(item: Item)

    @Query("DELETE FROM items WHERE _id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM items WHERE isPendingSync = 0")
    suspend fun deleteSyncedItems()

    @Query("DELETE FROM items")
    suspend fun deleteAll()
}
