package com.vm.dialer.core.util

import android.annotation.SuppressLint
import android.content.Context
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import com.vm.dialer.R
import com.vm.dialer.core.model.SimAccountInfo

object SimHelper {

    @SuppressLint("MissingPermission")
    fun getActiveSims(context: Context): List<SimAccountInfo> {
        if (!PermissionHelper.isGranted(context, android.Manifest.permission.READ_PHONE_STATE)) {
            return emptyList()
        }
        return runCatching {
            val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val activeSubs = subManager?.activeSubscriptionInfoList.orEmpty()
            val handles = telecomManager?.callCapablePhoneAccounts.orEmpty()

            activeSubs.mapIndexed { idx, info ->
                val slotNum = info.simSlotIndex + 1
                val carrier = info.carrierName?.toString().orEmpty()
                val label = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                    ?: carrier.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.sim_label_slot, slotNum)
                val matchingHandle = handles.firstOrNull { handle ->
                    handle.id == info.iccId || handle.id == info.subscriptionId.toString()
                } ?: handles.getOrNull(idx)

                SimAccountInfo(
                    id = info.subscriptionId.toString(),
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    displayName = label,
                    carrierName = carrier.ifBlank { label },
                    phoneAccountHandleId = matchingHandle?.id
                )
            }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun findPhoneAccountHandle(context: Context, simId: String?): PhoneAccountHandle? {
        if (simId.isNullOrBlank()) return null
        if (!PermissionHelper.isGranted(context, android.Manifest.permission.READ_PHONE_STATE)) {
            return null
        }
        return runCatching {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val handles = telecomManager?.callCapablePhoneAccounts.orEmpty()
            val activeSims = getActiveSims(context)
            val sim = activeSims.firstOrNull { it.id == simId }
            if (sim?.phoneAccountHandleId != null) {
                handles.firstOrNull { it.id == sim.phoneAccountHandleId }
            } else {
                handles.firstOrNull { it.id == simId }
            }
        }.getOrNull()
    }
}
