package com.vm.dialer.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.vm.dialer.core.model.BackupPayload
import com.vm.dialer.core.model.SimPrefDto
import com.vm.dialer.core.model.SpeedDialEntryDto
import com.vm.dialer.core.util.PermissionHelper
import com.vm.dialer.core.util.PhoneNumberNormalizer
import com.vm.dialer.core.util.SimHelper
import com.vm.dialer.data.db.ContactSimPreferenceEntity
import com.vm.dialer.data.db.SpeedDialEntity
import com.vm.dialer.data.db.VmDialerDatabase
import com.vm.dialer.data.prefs.SettingsDataStore
import com.vm.dialer.data.provider.CallLogRepository
import com.vm.dialer.data.provider.ContactsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DialerRepository(private val context: Context) {

    val database = VmDialerDatabase.getInstance(context)
    val speedDialDao = database.speedDialDao()
    val simPreferenceDao = database.contactSimPreferenceDao()
    val settingsStore = SettingsDataStore(context)
    val contactsRepository = ContactsRepository(context)
    val callLogRepository = CallLogRepository(context)

    @SuppressLint("MissingPermission")
    fun placeCall(rawNumber: String, simId: String? = null): Boolean {
        val cleaned = PhoneNumberNormalizer.stripFormatting(rawNumber)
        if (cleaned.isEmpty()) return false

        val uri = Uri.parse(PhoneNumberNormalizer.buildTelUriString(cleaned))
        val isEmergency = PhoneNumberNormalizer.isEmergencyNumber(cleaned)

        // Emergency calls always fall back safely to ACTION_DIAL/ACTION_CALL even without permissions
        if (isEmergency) {
            return runCatching {
                val intent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrElse {
                runCatching {
                    val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(dialIntent)
                    true
                }.getOrDefault(false)
            }
        }

        if (!PermissionHelper.isGranted(context, android.Manifest.permission.CALL_PHONE)) {
            return runCatching {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                true
            }.getOrDefault(false)
        }

        return runCatching {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (telecomManager != null) {
                val extras = Bundle()
                val handle = SimHelper.findPhoneAccountHandle(context, simId)
                if (handle != null) {
                    extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
                telecomManager.placeCall(uri, extras)
                true
            } else {
                false
            }
        }.getOrElse {
            // Safe fallback to ACTION_CALL
            runCatching {
                val intent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    fun getVoicemailNumber(): String? {
        if (!PermissionHelper.isGranted(context, android.Manifest.permission.READ_PHONE_STATE)) {
            return null
        }
        return runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            tm?.voiceMailNumber?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun openSmsApp(number: String) {
        runCatching {
            val uri = Uri.parse("smsto:${PhoneNumberNormalizer.stripFormatting(number)}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun shareText(text: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, null).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    suspend fun buildBackupPayload(): BackupPayload = withContext(Dispatchers.IO) {
        val settings = settingsStore.getSettings()
        val speedDials = speedDialDao.getAll().map {
            SpeedDialEntryDto(it.key, it.contactLookupKey, it.number)
        }
        val simPrefs = simPreferenceDao.getAll().map {
            SimPrefDto(it.contactLookupKey, it.simId)
        }
        BackupPayload(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            settings = settings,
            speedDials = speedDials,
            simPreferences = simPrefs
        )
    }

    suspend fun restoreBackup(payload: BackupPayload) = withContext(Dispatchers.IO) {
        settingsStore.applyBackup(payload.settings)
        speedDialDao.clearAll()
        if (payload.speedDials.isNotEmpty()) {
            speedDialDao.upsertAll(
                payload.speedDials.map { SpeedDialEntity(it.key, it.contactLookupKey, it.number) }
            )
        }
        simPreferenceDao.clearAll()
        if (payload.simPreferences.isNotEmpty()) {
            simPreferenceDao.upsertAll(
                payload.simPreferences.map { ContactSimPreferenceEntity(it.contactLookupKey, it.simId) }
            )
        }
    }

    suspend fun eraseAppDataOnly() = withContext(Dispatchers.IO) {
        speedDialDao.clearAll()
        simPreferenceDao.clearAll()
        settingsStore.clearAll()
    }
}
