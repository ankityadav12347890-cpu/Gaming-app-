package com.example.data.model

import com.squareup.moshi.JsonClass
import org.json.JSONArray
import org.json.JSONObject

@JsonClass(generateAdapter = true)
data class SubjectMark(
    val subject: String,
    val marks: Int,
    val maxMarks: Int = 100
) {
    companion object {
        fun listToJson(list: List<SubjectMark>): String {
            val array = JSONArray()
            list.forEach { item ->
                val obj = JSONObject()
                obj.put("subject", item.subject)
                obj.put("marks", item.marks)
                obj.put("maxMarks", item.maxMarks)
                array.put(obj)
            }
            return array.toString()
        }

        fun listFromJson(json: String): List<SubjectMark> {
            return try {
                val array = JSONArray(json)
                (0 until array.length()).map { idx ->
                    val obj = array.getJSONObject(idx)
                    SubjectMark(
                        subject = obj.optString("subject", "Subject"),
                        marks = obj.optInt("marks", 0),
                        maxMarks = obj.optInt("maxMarks", 100)
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

enum class AppLanguage(val code: String) {
    ENGLISH("EN"),
    HINDI("HI")
}

enum class UserRole(val key: String) {
    PARENT("PARENT"),
    TEACHER("TEACHER"),
    ADMIN("ADMIN")
}

object GradeCalculator {
    fun computeGrade(percentage: Double): String {
        return when {
            percentage >= 91.0 -> "A1"
            percentage >= 81.0 -> "A2"
            percentage >= 71.0 -> "B1"
            percentage >= 61.0 -> "B2"
            percentage >= 51.0 -> "C1"
            percentage >= 41.0 -> "C2"
            percentage >= 33.0 -> "D"
            else -> "E (Needs Improvement)"
        }
    }
}
