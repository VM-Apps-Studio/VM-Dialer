package com.vm.dialer.ui.navigation

import android.net.Uri

object NavRoutes {
    const val ONBOARDING = "onboarding"
    const val DIALPAD = "dialpad"
    const val RECENTS = "recents"
    const val CONTACTS = "contacts"
    const val FAVOURITES = "favourites"
    const val SETTINGS = "settings"
    const val SPEED_DIAL = "speed_dial"
    const val BACKUP_IMPORT = "backup_import"

    const val CONTACT_DETAIL = "contact_detail/{lookupKey}"
    fun contactDetail(lookupKey: String): String =
        "contact_detail/${Uri.encode(lookupKey)}"

    const val CONTACT_EDITOR = "contact_editor?lookupKey={lookupKey}&phone={phone}"
    fun contactEditor(lookupKey: String? = null, phone: String? = null): String {
        val lk = Uri.encode(lookupKey.orEmpty())
        val ph = Uri.encode(phone.orEmpty())
        return "contact_editor?lookupKey=$lk&phone=$ph"
    }
}
