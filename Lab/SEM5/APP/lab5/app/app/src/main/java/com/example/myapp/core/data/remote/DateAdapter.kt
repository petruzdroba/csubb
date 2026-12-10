package com.example.myapp.core.data.remote

import android.os.Build
import androidx.annotation.RequiresApi
import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

class DateAdapter {

    @RequiresApi(Build.VERSION_CODES.O)
    private val formatter = DateTimeFormatter.ofPattern(
        "MMM d, yyyy HH:mm:ss",
        Locale.US
    )

    @RequiresApi(Build.VERSION_CODES.O)
    @FromJson
    fun fromJson(value: String): Date {
        val dateTime = LocalDateTime.parse(value, formatter)
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant())
    }

    @RequiresApi(Build.VERSION_CODES.O)
    @ToJson
    fun toJson(date: Date): String {
        return formatter.format(
            LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault())
        )
    }
}
