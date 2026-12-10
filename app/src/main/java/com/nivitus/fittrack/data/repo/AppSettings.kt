package com.nivitus.fittrack.data.repo

import android.content.Context

/** Small device-level settings that don't belong to any profile. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("fittrack_settings", Context.MODE_PRIVATE)

    var activeProfileId: Long?
        get() = prefs.getLong(K_ACTIVE, -1L).takeIf { it > 0 }
        set(value) {
            prefs.edit().apply { if (value == null) remove(K_ACTIVE) else putLong(K_ACTIVE, value) }.apply()
        }

    private companion object {
        const val K_ACTIVE = "active_profile_id"
    }
}
