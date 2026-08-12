package com.example.callloggenerator.data.systemcalllog

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountCandidate
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapper
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapping

class AndroidPhoneAccountResolver(private val context: Context) {
    @SuppressLint("MissingPermission")
    fun resolve(simSlot: SimSlot): PhoneAccountMapping? {
        if (simSlot == SimSlot.HIDDEN) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) return null

        return runCatching {
            val telecom = context.getSystemService(TelecomManager::class.java)
            val subscriptions = context.getSystemService(SubscriptionManager::class.java)
                .activeSubscriptionInfoList.orEmpty()
            val candidates = telecom.callCapablePhoneAccounts.map { handle ->
                val exactSubscription = subscriptions.firstOrNull {
                    handle.id == it.subscriptionId.toString()
                }
                PhoneAccountCandidate(
                    accountId = handle.id,
                    componentName = handle.componentName.flattenToString(),
                    slotIndex = exactSubscription?.simSlotIndex
                )
            }
            PhoneAccountMapper.select(candidates, simSlot)
        }.getOrNull()
    }
}
