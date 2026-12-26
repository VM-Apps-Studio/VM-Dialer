package com.vm.dialer

import android.app.Application
import com.vm.dialer.core.model.AppLanguage
import com.vm.dialer.core.util.LocaleHelper
import com.vm.dialer.data.repository.DialerRepository
import com.vm.dialer.telecom.CallNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VmDialerApp : Application() {

    lateinit var repository: DialerRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repository = DialerRepository(this)
        CallNotificationManager.ensureChannels(this)

        appScope.launch {
            val settings = runCatching { repository.settingsStore.getSettings() }.getOrNull()
            val lang = settings?.language ?: AppLanguage.HINDI
            LocaleHelper.applyLanguage(lang)
        }
    }
}
