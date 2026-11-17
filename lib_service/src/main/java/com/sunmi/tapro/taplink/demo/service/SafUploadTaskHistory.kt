package com.sunmi.tapro.taplink.demo.service

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks Tapro-returned SAF upload task IDs so Demo UI screens can offer them in a dropdown
 * instead of requiring manual entry of long IDs.
 */
object SafUploadTaskHistory {
    private const val PREFS_NAME = "saf_upload_task_history"
    private const val KEY_TASK_IDS = "task_ids"
    private const val MAX_HISTORY_SIZE = 20

    private val _taskIds = MutableStateFlow<List<String>>(emptyList())
    val taskIds: StateFlow<List<String>> = _taskIds.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val appPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = appPrefs
        val stored = appPrefs.getString(KEY_TASK_IDS, "")
            .orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .toList()
        val merged = (_taskIds.value + stored)
            .distinct()
            .take(MAX_HISTORY_SIZE)
        _taskIds.value = merged
    }

    @Synchronized
    fun record(uploadTaskId: String?) {
        val normalized = uploadTaskId?.trim()?.takeIf(String::isNotBlank) ?: return
        val updated = (listOf(normalized) + _taskIds.value.filterNot { it == normalized })
            .take(MAX_HISTORY_SIZE)
        _taskIds.value = updated
        prefs?.edit {
            putString(KEY_TASK_IDS, updated.joinToString("\n"))
        }
    }

    @Synchronized
    fun clearForTest() {
        _taskIds.value = emptyList()
    }
}
