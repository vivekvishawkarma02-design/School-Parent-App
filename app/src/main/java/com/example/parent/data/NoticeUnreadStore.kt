package com.example.parent.data

import android.content.Context
import android.content.SharedPreferences
import com.example.parent.model.NoticeItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Strictly local SharedPreferences store for per-user, per-child read notice IDs.
 * Never writes to Firestore. Capped at [MAX_STORED_IDS] IDs per (uid, childId) bucket.
 */
class NoticeUnreadStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun readIds(uid: String?, childId: String): Set<String> {
        val raw = prefs.getString(bucketKey(uid, childId), null) ?: return emptySet()
        return parseOrderedIds(raw).toSet()
    }

    fun isUnread(uid: String?, childId: String, noticeId: String): Boolean {
        val cleanId = noticeId.trim()
        if (cleanId.isEmpty()) return false
        return cleanId !in readIds(uid, childId)
    }

    fun unreadCount(uid: String?, childId: String, notices: List<NoticeItem>): Int {
        if (notices.isEmpty()) return 0
        val read = readIds(uid, childId)
        return notices.count { item -> item.id.isNotBlank() && item.id !in read }
    }

    fun markRead(uid: String?, childId: String, noticeId: String) {
        val cleanId = noticeId.trim()
        if (cleanId.isEmpty()) return
        markAllRead(uid, childId, listOf(cleanId))
    }

    fun markAllRead(uid: String?, childId: String, noticeIds: List<String>) {
        val incoming = noticeIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (incoming.isEmpty()) return
        val key = bucketKey(uid, childId)
        val existing = parseOrderedIds(prefs.getString(key, null))
        val merged = LinkedHashSet<String>(existing.size + incoming.size)
        // Re-insert existing minus incoming so newly marked IDs are freshest, then keep newest MAX_STORED_IDS
        val incomingSet = incoming.toHashSet()
        for (id in existing) {
            if (id !in incomingSet) {
                merged.add(id)
            }
        }
        for (id in incoming) {
            merged.add(id)
        }
        val capped = if (merged.size > MAX_STORED_IDS) {
            merged.toList().takeLast(MAX_STORED_IDS)
        } else {
            merged.toList()
        }
        val encoded = JSONArray(capped).toString()
        prefs.edit().putString(key, encoded).apply()
        _revision.value = _revision.value + 1
    }

    fun clearChild(uid: String?, childId: String) {
        val cleanChild = childId.trim()
        if (cleanChild.isEmpty()) return
        prefs.edit()
            .remove(bucketKey(uid, cleanChild))
            .remove(diaryBucketKey(uid, cleanChild))
            .apply()
        _revision.value = _revision.value + 1
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _revision.value = _revision.value + 1
    }

    fun clearChild(uid: String?, childId: String) {
        val cleanChild = childId.trim()
        if (cleanChild.isEmpty()) return
        prefs.edit()
            .remove(bucketKey(uid, cleanChild))
            .remove(diaryBucketKey(uid, cleanChild))
            .apply()
        _revision.value = _revision.value + 1
    }

    fun readDiaryIds(uid: String?, childId: String): Set<String> {
        val raw = prefs.getString(diaryBucketKey(uid, childId), null) ?: return emptySet()
        return parseOrderedIds(raw).toSet()
    }

    fun isDiaryUnread(uid: String?, childId: String, diaryId: String): Boolean {
        val cleanId = diaryId.trim()
        if (cleanId.isEmpty()) return false
        return cleanId !in readDiaryIds(uid, childId)
    }

    fun markDiaryRead(uid: String?, childId: String, diaryId: String) {
        val cleanId = diaryId.trim()
        if (cleanId.isEmpty()) return
        val key = diaryBucketKey(uid, childId)
        val existing = parseOrderedIds(prefs.getString(key, null))
        if (existing.lastOrNull() == cleanId) return
        val merged = LinkedHashSet<String>(existing.size + 1)
        for (id in existing) {
            if (id != cleanId) merged.add(id)
        }
        merged.add(cleanId)
        val capped = if (merged.size > MAX_STORED_IDS) merged.toList().takeLast(MAX_STORED_IDS) else merged.toList()
        prefs.edit().putString(key, JSONArray(capped).toString()).apply()
        _revision.value = _revision.value + 1
    }

    private fun parseOrderedIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<String>(array.length())
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) {
                    result.add(value)
                }
            }
            result
        }.getOrElse { emptyList() }
    }

    private fun bucketKey(uid: String?, childId: String): String {
        val safeUid = uid?.trim().orEmpty().ifBlank { "anon" }
        val safeChild = childId.trim().ifBlank { "default" }
        return "${KEY_PREFIX}${safeUid}_$safeChild"
    }

    private fun diaryBucketKey(uid: String?, childId: String): String {
        val safeUid = uid?.trim().orEmpty().ifBlank { "anon" }
        val safeChild = childId.trim().ifBlank { "default" }
        return "${DIARY_KEY_PREFIX}${safeUid}_$safeChild"
    }

    companion object {
        const val PREFS_NAME = "parent_notice_read_store"
        const val KEY_PREFIX = "read_notice_ids_"
        const val DIARY_KEY_PREFIX = "read_diary_ids_"
        const val MAX_STORED_IDS = 200
    }
}
