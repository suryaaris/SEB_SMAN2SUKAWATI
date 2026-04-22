package com.example.safeexambrowser

import android.content.Context
import android.content.SharedPreferences

class ExamStateManager(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("exam_prefs", Context.MODE_PRIVATE)

    var examUrl: String
        get() = prefs.getString("st_exam_url", "https://belajar.sman2sukawati.sch.id") ?: ""
        set(value) = prefs.edit().putString("st_exam_url", value).apply()

    var teacherNote: String
        get() = prefs.getString("st_teacher_note", "-") ?: "-"
        set(value) = prefs.edit().putString("st_teacher_note", value).apply()

    var exitToken: String
        get() = prefs.getString("st_exit_token", "1234") ?: ""
        set(value) = prefs.edit().putString("st_exit_token", value).apply()

    var violationCount: Int
        get() = prefs.getInt("violation_count", 0)
        set(value) {
            prefs.edit().putInt("violation_count", value).commit()
        }

    var configData: String?
        get() = prefs.getString("config_data", null)
        set(value) {
            prefs.edit().putString("config_data", value).apply()
        }

    var isInExam: Boolean
        get() = prefs.getBoolean("st_is_in_exam", false)
        set(value) = prefs.edit().putBoolean("st_is_in_exam", value).apply()

    var isPenalized: Boolean
        get() = prefs.getBoolean("st_is_penalized", false)
        set(value) {
            prefs.edit().putBoolean("st_is_penalized", value).commit()
        }

    var penaltyEndTime: Long
        get() = prefs.getLong("st_penalty_end_time", 0L)
        set(value) {
            prefs.edit().putLong("st_penalty_end_time", value).apply()
        }

    var startTime: Long
        get() = prefs.getLong("exam_start_time", 0L)
        set(value) = prefs.edit().putLong("exam_start_time", value).apply()

    var minStayTime: Int
        get() = prefs.getInt("st_min_stay_time", 0)
        set(value) {
            prefs.edit().putInt("st_min_stay_time", value).apply()
        }

    var remainingMillis: Long
        get() = prefs.getLong("st_rem_millis", 0L)
        set(value) = prefs.edit().putLong("st_rem_millis", value).apply()


    fun resetViolation() {
        prefs.edit()
            .putInt("violation_count", 0)
            .putLong("st_penalty_end_time", 0L)
            .putBoolean("st_is_penalized", false)
            .commit() // Pakai commit agar instan
    }

    fun clearPenaltyData() {
        prefs.edit()
            .putLong("st_penalty_end_time", 0L)
            .putBoolean("st_is_penalized", false)
            .commit()
    }

    fun loadNewConfig(url: String, token: String, minStay: Int, note: String) {
        prefs.edit()
            .putString("st_exam_url", url)
            .putString("st_exit_token", token)
            .putInt("st_min_stay_time", minStay)
            .putString("st_teacher_note", note)
            .putBoolean("st_is_in_exam", true) // Kunci keamanan
            .putInt("violation_count", 0)
            .putBoolean("st_is_penalized", false)
            .putLong("exam_start_time", System.currentTimeMillis())
            .commit()
    }
}
