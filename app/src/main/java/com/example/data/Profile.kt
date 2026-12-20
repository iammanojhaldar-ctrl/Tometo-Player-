package com.example.data

import android.content.Context

// The original unscoped files belong to the offline guest.
internal fun Context.profileSuffix(): String {
    val id = getSharedPreferences("gemini_secret", 0).getString("uid", null) ?: return ""
    return "_" + java.util.UUID.fromString(id)
}
