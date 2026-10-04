package com.example.data

import androidx.room.TypeConverter
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TaskTypeConverters {

    @TypeConverter
    fun fromOccurrences(list: List<ReminderOccurrence>?): String {
        if (list.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("timestamp", item.timestamp)
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toOccurrences(json: String?): List<ReminderOccurrence> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val result = mutableListOf<ReminderOccurrence>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(
                    ReminderOccurrence(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        timestamp = obj.getLong("timestamp")
                    )
                )
            }
            result.sortedBy { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
