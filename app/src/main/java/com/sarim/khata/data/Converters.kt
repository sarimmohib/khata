package com.sarim.khata.data

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Lists are stored as JSON arrays so that a backup stays readable and a tag can
 * contain commas, pipes or anything else a person types.
 */
class Converters {

    @TypeConverter
    fun fromStringList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            GSON.fromJson(value, LIST_TYPE) ?: emptyList()
        } catch (_: Exception) {
            // A hand-edited file may contain a plain comma list; accept it.
            value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    @TypeConverter
    fun toStringList(value: List<String>?): String = GSON.toJson(value ?: emptyList<String>())

    companion object {
        private val GSON = Gson()
        private val LIST_TYPE = object : TypeToken<List<String>>() {}.type
    }
}

/** The same JSON helpers for code that is not a Room converter. */
object Json {

    private val gson = Gson()
    private val listType = object : TypeToken<List<String>>() {}.type

    fun encodeList(value: List<String>?): String = gson.toJson(value ?: emptyList<String>())

    fun decodeList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson(value, listType) ?: emptyList()
        } catch (_: Exception) {
            value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    fun toJson(value: Any?): String = gson.toJson(value)

    fun <T> fromJson(json: String?, type: Class<T>): T? {
        if (json.isNullOrBlank()) return null
        return try {
            gson.fromJson(json, type)
        } catch (_: Exception) {
            null
        }
    }
}
