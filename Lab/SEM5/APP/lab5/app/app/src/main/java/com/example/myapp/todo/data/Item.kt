package com.example.myapp.todo.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "items")
data class Item(
    @PrimaryKey val _id: String,
    val name: String,
    val currency: String,
    val date_opened: Date,
    val ammount: Double,
    @ColumnInfo(defaultValue = "0")
    val isPendingSync: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isNew: Boolean = false
)
