package com.example.core

import android.content.Context

/**
 * Keeps custom third-party AI provider API keys, discovered model lists,
 * guest/local-email session state, and UI preferences strictly on-device.
 * Never persists API keys to Firestore or logs them.
 */
class LocalKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "openwill_local_prefs",
        Context.MODE_PRIVATE
    )

    // --- API KEYS (STRICTLY LOCAL) ---
    fun saveApiKey(providerId: String, apiKey: String) {
        prefs.edit().putString("api_key_$providerId", apiKey.trim()).apply()
    }

    fun getApiKey(providerId: String): String =
        prefs.getString("api_key_$providerId", "").orEmpty()

    fun deleteApiKey(providerId: String) {
        prefs.edit().remove("api_key_$providerId").apply()
    }

    // --- LOCAL SESSION MODE ("", "guest", "email_local") ---
    fun setLocalSessionMode(mode: String) {
        prefs.edit().putString("local_session_mode", mode).apply()
    }

    fun getLocalSessionMode(): String =
        prefs.getString("local_session_mode", "").orEmpty()

    fun setLocalProfileEmail(email: String) {
        prefs.edit().putString("local_profile_email", email.trim()).apply()
    }

    fun getLocalProfileEmail(): String =
        prefs.getString("local_profile_email", "").orEmpty()

    fun clearLocalSession() {
        prefs.edit()
            .remove("local_session_mode")
            .remove("local_profile_email")
            .apply()
    }

    // --- UI PREFERENCES ---
    fun setOfflineMode(enabled: Boolean) {
        prefs.edit().putBoolean("offline_mode", enabled).apply()
    }

    fun isOfflineMode(): Boolean =
        prefs.getBoolean("offline_mode", false)

    fun setSnowEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("snow_enabled", enabled).apply()
        if (!enabled) setSkyMode("OFF")
    }

    fun isSnowEnabled(): Boolean =
        prefs.getBoolean("snow_enabled", false)

    fun setSkyMode(mode: String) {
        prefs.edit()
            .putString("ambient_sky_mode", mode)
            .putBoolean("snow_enabled", mode != "OFF")
            .apply()
    }

    fun getSkyMode(): String =
        prefs.getString("ambient_sky_mode", "OFF") ?: "OFF"

    // --- SKILLS ---
    fun setActiveSkillIds(ids: Set<String>) {
        prefs.edit().putStringSet("active_skill_ids", ids).apply()
    }

    fun getActiveSkillIds(): Set<String> =
        prefs.getStringSet("active_skill_ids", emptySet())?.toSet() ?: emptySet()

    fun saveCustomSkillsJson(json: String) {
        prefs.edit().putString("custom_skills_json", json).apply()
    }

    fun getCustomSkillsJson(): String =
        prefs.getString("custom_skills_json", "[]") ?: "[]"

    // --- SECURITY AUDIT POLICY (ALWAYS-ON BY DEFAULT: POWER_STRICT) ---
    fun setAuditPolicy(mode: String) {
        prefs.edit().putString("security_audit_policy", mode).apply()
    }

    fun getAuditPolicy(): String =
        prefs.getString("security_audit_policy", "POWER_STRICT") ?: "POWER_STRICT"

    // --- GITHUB SELF-UPDATE CHECKER ---
    fun setUpdateJsonUrl(url: String) {
        prefs.edit().putString("update_json_url", url.trim()).apply()
    }

    fun getUpdateJsonUrl(): String =
        prefs.getString("update_json_url", "").orEmpty()

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_update_check_enabled", enabled).apply()
    }

    fun isAutoUpdateCheckEnabled(): Boolean =
        prefs.getBoolean("auto_update_check_enabled", true)

    fun setActiveSelection(providerId: String, modelId: String) {
        prefs.edit()
            .putString("active_provider_id", providerId)
            .putString("active_model_id", modelId)
            .apply()
    }

    fun getActiveProviderId(): String =
        prefs.getString("active_provider_id", BUILT_IN_PROVIDER_ID) ?: BUILT_IN_PROVIDER_ID

    fun getActiveModelId(): String =
        prefs.getString("active_model_id", DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL

    fun setActiveWorkspaceId(workspaceId: String) {
        prefs.edit().putString("active_workspace_id", workspaceId).apply()
    }

    fun getActiveWorkspaceId(): String =
        prefs.getString("active_workspace_id", "").orEmpty()

    fun setActiveThreadId(threadId: String) {
        prefs.edit().putString("active_thread_id", threadId).apply()
    }

    fun getActiveThreadId(): String =
        prefs.getString("active_thread_id", "").orEmpty()

    fun setEditorFontSize(sizeSp: Int) {
        prefs.edit().putInt("editor_font_size", sizeSp.coerceIn(11, 20)).apply()
    }

    fun getEditorFontSize(): Int =
        prefs.getInt("editor_font_size", 13)

    // --- ONBOARDING ---
    fun setOnboardingDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean("onboarding_dismissed", dismissed).apply()
    }

    fun isOnboardingDismissed(): Boolean =
        prefs.getBoolean("onboarding_dismissed", false)

    companion object {
        const val BUILT_IN_PROVIDER_ID = "builtin_gemini"
        const val DEFAULT_GEMINI_MODEL = "gemini-4-hydrogen"
        const val SESSION_GUEST = "guest"
        const val SESSION_EMAIL_LOCAL = "email_local"
    }
}
