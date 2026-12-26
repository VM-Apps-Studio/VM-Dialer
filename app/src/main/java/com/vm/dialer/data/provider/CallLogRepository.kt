package com.vm.dialer.data.provider

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.CallType
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.SimAccountInfo
import com.vm.dialer.core.util.PermissionHelper
import com.vm.dialer.core.util.PhoneNumberNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

class CallLogRepository(private val context: Context) {

    private val resolver = context.contentResolver

    fun hasReadPermission(): Boolean =
        PermissionHelper.isGranted(context, android.Manifest.permission.READ_CALL_LOG)

    fun hasWritePermission(): Boolean =
        PermissionHelper.isGranted(context, android.Manifest.permission.WRITE_CALL_LOG)

    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        trySend(Unit)
        runCatching {
            resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
        }
        awaitClose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun loadCallLogs(
        contactsByNormalizedNumber: Map<String, ContactSummary>,
        sims: List<SimAccountInfo>,
        limit: Int = 5000
    ): List<CallLogEntry> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()

        val simLabelMap = sims.associateBy({ it.id }, { it.displayName })
        val simHandleMap = sims.mapNotNull { sim ->
            sim.phoneAccountHandleId?.let { it to sim.displayName }
        }.toMap()

        val entries = ArrayList<CallLogEntry>()
        runCatching {
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.PHONE_ACCOUNT_ID,
                CallLog.Calls.IS_READ
            )
            val sortOrder = "${CallLog.Calls.DATE} DESC"
            resolver.query(CallLog.Calls.CONTENT_URI, projection, null, null, sortOrder)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                val accIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)
                val readIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.IS_READ)

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val number = cursor.getString(numIdx).orEmpty()
                    val normalized = PhoneNumberNormalizer.canonicalKey(number)
                    val matchedContact = if (normalized.isNotEmpty()) {
                        contactsByNormalizedNumber[normalized]
                    } else null
                    val accId = cursor.getString(accIdx)
                    val simLabel = accId?.let { simLabelMap[it] ?: simHandleMap[it] }

                    entries.add(
                        CallLogEntry(
                            id = cursor.getLong(idIdx),
                            number = number,
                            normalizedNumber = normalized,
                            cachedName = matchedContact?.displayName ?: cursor.getString(nameIdx)?.takeIf { it.isNotBlank() },
                            contactLookupKey = matchedContact?.lookupKey,
                            photoUri = matchedContact?.photoUri,
                            callType = CallType.fromProviderType(cursor.getInt(typeIdx)),
                            timestamp = cursor.getLong(dateIdx),
                            durationSeconds = cursor.getLong(durIdx),
                            simAccountId = accId,
                            simLabel = simLabel,
                            isRead = cursor.getInt(readIdx) != 0
                        )
                    )
                    count++
                }
            }
        }
        entries
    }

    suspend fun getLastOutgoingNumber(): String? = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext null
        runCatching {
            CallLog.Calls.getLastOutgoingCall(context)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun getUnreadMissedCount(): Int = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext 0
        runCatching {
            resolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.IS_READ} = 0",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
                null
            )?.use { it.count } ?: 0
        }.getOrDefault(0)
    }

    suspend fun markMissedCallsAsRead(): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            val values = ContentValues().apply { put(CallLog.Calls.IS_READ, 1) }
            resolver.update(
                CallLog.Calls.CONTENT_URI,
                values,
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.IS_READ} = 0",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString())
            ) >= 0
        }.getOrDefault(false)
    }

    suspend fun deleteByIds(ids: List<Long>): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission() || ids.isEmpty()) return@withContext false
        runCatching {
            ids.chunked(200).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                resolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    "${CallLog.Calls._ID} IN ($placeholders)",
                    chunk.map { it.toString() }.toTypedArray()
                )
            }
            true
        }.getOrDefault(false)
    }

    suspend fun deleteAll(): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            resolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
        }.getOrDefault(false)
    }
}
