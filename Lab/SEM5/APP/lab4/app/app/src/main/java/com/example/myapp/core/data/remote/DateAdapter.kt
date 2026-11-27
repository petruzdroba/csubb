package com.example.myapp.core.data.remote

import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import java.util.Date

class DateAdapter {
    @ToJson
    fun toJson(date: Date): String = date.toInstant().toString()

    @FromJson
    fun fromJson(value: String): Date =
        Date.from(java.time.Instant.parse(value))
}