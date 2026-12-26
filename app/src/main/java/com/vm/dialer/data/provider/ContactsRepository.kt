package com.vm.dialer.data.provider

import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import com.vm.dialer.R
import com.vm.dialer.core.model.AccountOption
import com.vm.dialer.core.model.ContactDetail
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.EmailItem
import com.vm.dialer.core.model.PhoneNumberItem
import com.vm.dialer.core.model.VcfContactDraft
import com.vm.dialer.core.util.PermissionHelper
import com.vm.dialer.core.util.PhoneNumberNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

class ContactsRepository(private val context: Context) {

    private val resolver = context.contentResolver

    fun hasReadPermission(): Boolean =
        PermissionHelper.isGranted(context, android.Manifest.permission.READ_CONTACTS)

    fun hasWritePermission(): Boolean =
        PermissionHelper.isGranted(context, android.Manifest.permission.WRITE_CONTACTS)

    /**
     * Emits Unit whenever the system Contacts Provider changes.
     */
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        trySend(Unit)
        runCatching {
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        }
        awaitClose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    /**
     * Loads all contacts with phone numbers efficiently in two single queries
     * so 5,000+ contacts load smoothly without N+1 queries.
     */
    suspend fun loadAllContacts(): List<ContactSummary> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()

        val numbersByContactId = HashMap<Long, MutableList<PhoneNumberItem>>()
        runCatching {
            val phoneProjection = arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.LABEL,
                ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
            )
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                phoneProjection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
                val cidIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)
                val primIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val number = cursor.getString(numIdx)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val contactId = cursor.getLong(cidIdx)
                    val norm = PhoneNumberNormalizer.canonicalKey(number)
                    val list = numbersByContactId.getOrPut(contactId) { mutableListOf() }
                    if (list.none { it.normalizedNumber == norm && norm.isNotEmpty() }) {
                        list.add(
                            PhoneNumberItem(
                                id = cursor.getLong(idIdx),
                                number = number,
                                normalizedNumber = norm,
                                labelType = cursor.getInt(typeIdx),
                                customLabel = cursor.getString(labelIdx),
                                isDefault = cursor.getInt(primIdx) != 0
                            )
                        )
                    }
                }
            }
        }

        val contacts = ArrayList<ContactSummary>()
        runCatching {
            val projection = arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
                ContactsContract.Contacts.STARRED,
                ContactsContract.Contacts.TIMES_CONTACTED
            )
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                "${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1",
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
                val countIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.TIMES_CONTACTED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val lookupKey = cursor.getString(lookupIdx).orEmpty()
                    if (lookupKey.isEmpty()) continue
                    val nums = numbersByContactId[id].orEmpty()
                    val displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }
                        ?: nums.firstOrNull()?.number
                        ?: continue
                    val primary = nums.firstOrNull { it.isDefault }?.number
                        ?: nums.firstOrNull()?.number.orEmpty()

                    contacts.add(
                        ContactSummary(
                            id = id,
                            lookupKey = lookupKey,
                            displayName = displayName,
                            photoUri = cursor.getString(photoIdx),
                            starred = cursor.getInt(starIdx) != 0,
                            timesContacted = cursor.getInt(countIdx),
                            primaryNumber = primary,
                            numbers = nums,
                            sortKey = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                        )
                    )
                }
            }
        }
        contacts
    }

    suspend fun getContactDetail(lookupKey: String): ContactDetail? = withContext(Dispatchers.IO) {
        if (!hasReadPermission() || lookupKey.isBlank()) return@withContext null

        val lookupUri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, lookupKey)
        var contactId = -1L
        var displayName = ""
        var photoUri: String? = null
        var starred = false

        runCatching {
            val proj = arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.PHOTO_URI,
                ContactsContract.Contacts.STARRED
            )
            resolver.query(lookupUri, proj, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    contactId = cursor.getLong(0)
                    displayName = cursor.getString(1).orEmpty()
                    photoUri = cursor.getString(2)
                    starred = cursor.getInt(3) != 0
                }
            }
        }
        if (contactId < 0L) return@withContext null

        val numbers = mutableListOf<PhoneNumberItem>()
        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone._ID,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.LABEL,
                    ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val number = cursor.getString(1)?.trim().orEmpty()
                    if (number.isNotEmpty()) {
                        numbers.add(
                            PhoneNumberItem(
                                id = cursor.getLong(0),
                                number = number,
                                normalizedNumber = PhoneNumberNormalizer.canonicalKey(number),
                                labelType = cursor.getInt(2),
                                customLabel = cursor.getString(3),
                                isDefault = cursor.getInt(4) != 0
                            )
                        )
                    }
                }
            }
        }

        val emails = mutableListOf<EmailItem>()
        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.ADDRESS,
                    ContactsContract.CommonDataKinds.Email.TYPE
                ),
                "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val addr = cursor.getString(0)?.trim().orEmpty()
                    if (addr.isNotEmpty()) emails.add(EmailItem(addr, cursor.getInt(1)))
                }
            }
        }

        var note: String? = null
        runCatching {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Note.NOTE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(contactId.toString(), ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) note = cursor.getString(0)
            }
        }

        ContactDetail(
            id = contactId,
            lookupKey = lookupKey,
            displayName = displayName.ifBlank { numbers.firstOrNull()?.number.orEmpty() },
            photoUri = photoUri,
            starred = starred,
            note = note,
            numbers = numbers,
            emails = emails
        )
    }

    suspend fun loadAllContactDetailsForExport(): List<ContactDetail> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()
        val summaries = loadAllContacts()
        summaries.mapNotNull { getContactDetail(it.lookupKey) }
    }

    suspend fun findContactByNumber(number: String): ContactSummary? = withContext(Dispatchers.IO) {
        if (!hasReadPermission() || number.isBlank()) return@withContext null
        val targetKey = PhoneNumberNormalizer.canonicalKey(number)
        if (targetKey.isEmpty()) return@withContext null

        val all = loadAllContacts()
        all.firstOrNull { summary ->
            summary.numbers.any { PhoneNumberNormalizer.canonicalKey(it.number) == targetKey }
        }
    }

    suspend fun toggleStarred(lookupKey: String, starred: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, lookupKey)
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
            }
            resolver.update(uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun setDefaultNumber(contactId: Long, phoneDataId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            val ops = ArrayList<ContentProviderOperation>()
            ops.add(
                ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(contactId.toString(), ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY, 0)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newUpdate(
                    ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, phoneDataId)
                )
                    .withValue(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY, 1)
                    .withValue(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY, 1)
                    .build()
            )
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }.getOrDefault(false)
    }

    suspend fun deleteContact(lookupKey: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, lookupKey)
            resolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun saveContact(
        existingContactId: Long?,
        displayName: String,
        numbers: List<Pair<String, Int>>,
        email: String?,
        note: String?,
        accountName: String?,
        accountType: String?,
        photoBytes: ByteArray?
    ): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        val cleanName = displayName.trim()
        val validNumbers = numbers.mapNotNull { (num, type) ->
            num.trim().takeIf { it.isNotEmpty() }?.to(type)
        }
        if (cleanName.isEmpty() && validNumbers.isEmpty()) return@withContext false

        runCatching {
            val ops = ArrayList<ContentProviderOperation>()
            if (existingContactId == null) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, accountType)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, accountName)
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                        .withValue(
                            ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                            cleanName.ifBlank { validNumbers.first().first }
                        )
                        .build()
                )
                validNumbers.forEachIndexed { idx, (num, type) ->
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, num)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, type)
                            .withValue(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY, if (idx == 0) 1 else 0)
                            .build()
                    )
                }
                if (!email.isNullOrBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.trim())
                            .withValue(
                                ContactsContract.CommonDataKinds.Email.TYPE,
                                ContactsContract.CommonDataKinds.Email.TYPE_HOME
                            )
                            .build()
                    )
                }
                if (!note.isNullOrBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note.trim())
                            .build()
                    )
                }
                if (photoBytes != null && photoBytes.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                            .build()
                    )
                }
            } else {
                // Find first raw contact ID for this contact
                val rawId = resolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts._ID),
                    "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                    arrayOf(existingContactId.toString()),
                    null
                )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return@withContext false

                // Clear editable fields and re-insert cleanly
                ops.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection(
                            "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN (?, ?, ?, ?)",
                            arrayOf(
                                rawId.toString(),
                                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                        )
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                        .build()
                )
                validNumbers.forEachIndexed { idx, (num, type) ->
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, num)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, type)
                            .withValue(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY, if (idx == 0) 1 else 0)
                            .build()
                    )
                }
                if (!email.isNullOrBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.trim())
                            .withValue(
                                ContactsContract.CommonDataKinds.Email.TYPE,
                                ContactsContract.CommonDataKinds.Email.TYPE_HOME
                            )
                            .build()
                    )
                }
                if (!note.isNullOrBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note.trim())
                            .build()
                    )
                }
                if (photoBytes != null && photoBytes.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection(
                                "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                                arrayOf(rawId.toString(), ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                            )
                            .build()
                    )
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                            .build()
                    )
                }
            }
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }.getOrDefault(false)
    }

    suspend fun importVcfDrafts(drafts: List<VcfContactDraft>): Int = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext 0
        var imported = 0
        for (draft in drafts) {
            val ok = saveContact(
                existingContactId = null,
                displayName = draft.displayName,
                numbers = draft.numbers.map { it to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE },
                email = draft.emails.firstOrNull(),
                note = draft.note,
                accountName = null,
                accountType = null,
                photoBytes = null
            )
            if (ok) imported++
        }
        imported
    }

    fun getAvailableAccounts(): List<AccountOption> {
        val options = mutableListOf(
            AccountOption(
                name = null,
                type = null,
                displayLabel = context.getString(R.string.editor_account_phone)
            )
        )
        runCatching {
            val accounts = AccountManager.get(context).accounts
            accounts
                .filter { it.type.contains("google", ignoreCase = true) || it.type.contains("exchange", ignoreCase = true) }
                .distinctBy { "${it.type}:${it.name}" }
                .forEach { acc ->
                    options.add(
                        AccountOption(
                            name = acc.name,
                            type = acc.type,
                            displayLabel = acc.name
                        )
                    )
                }
        }
        return options
    }
}
