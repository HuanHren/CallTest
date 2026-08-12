package com.huanhren.calltest

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.provider.CallLog

class CallLogRepository(
    private val contentResolver: ContentResolver,
) {
    fun listRecent(limit: Int = 100): Result<List<CallRecord>> = runCatching {
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.TYPE,
        )

        val result = mutableListOf<CallRecord>()
        contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${CallLog.Calls.DATE} DESC",
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
            val numberIndex = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val dateIndex = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durationIndex = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            val typeIndex = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)

            while (cursor.moveToNext() && result.size < limit) {
                result += CallRecord(
                    id = cursor.getLong(idIndex),
                    number = cursor.getString(numberIndex).orEmpty(),
                    dateMillis = cursor.getLong(dateIndex),
                    durationSeconds = cursor.getLong(durationIndex),
                    type = cursor.getInt(typeIndex),
                )
            }
        }
        result
    }

    fun insert(draft: CallDraft): Result<CallRecord> = runCatching {
        val values = valuesFor(draft)
        values.put(CallLog.Calls.NEW, 0)

        val insertedUri = checkNotNull(
            contentResolver.insert(CallLog.Calls.CONTENT_URI, values)
        ) { "系统 CallLog Provider 返回了 null，记录未写入" }

        val id = ContentUris.parseId(insertedUri)
        checkNotNull(readById(id)) { "写入成功但无法回读记录 id=$id" }
    }

    fun update(id: Long, draft: CallDraft): Result<Boolean> = runCatching {
        val count = contentResolver.update(
            CallLog.Calls.CONTENT_URI,
            valuesFor(draft),
            "${CallLog.Calls._ID}=?",
            arrayOf(id.toString()),
        )
        count > 0 && readById(id) != null
    }

    fun delete(id: Long): Result<Boolean> = runCatching {
        val count = contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            "${CallLog.Calls._ID}=?",
            arrayOf(id.toString()),
        )
        count > 0
    }

    fun readById(id: Long): CallRecord? {
        val uri = ContentUris.withAppendedId(CallLog.Calls.CONTENT_URI, id)
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.TYPE,
        )

        return contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            CallRecord(
                id = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls._ID)),
                number = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)).orEmpty(),
                dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)),
                durationSeconds = cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)),
                type = cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)),
            )
        }
    }

    private fun valuesFor(draft: CallDraft) = ContentValues().apply {
        put(CallLog.Calls.NUMBER, draft.number)
        put(CallLog.Calls.DATE, draft.dateMillis)
        put(CallLog.Calls.DURATION, draft.durationSeconds)
        put(CallLog.Calls.TYPE, draft.type)
    }
}
