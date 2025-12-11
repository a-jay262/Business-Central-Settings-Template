package com.example.settingstemplate.model

import androidx.room.TypeConverter

class Converters {

    @TypeConverter
    fun fromList(value: List<String>?): String {
        return value?.joinToString(",") ?: ""
    }

    @TypeConverter
    fun toList(value: String?): MutableList<String> {
        return value?.split(",")?.toMutableList() ?: mutableListOf()
    }
}
