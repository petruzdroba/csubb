package com.example.myapp.todo.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "items")
data class Item(
    @PrimaryKey val _id: String,
    val name: String,
    val currency: String,
    val date_opened: Date,
    val ammount: Double
)