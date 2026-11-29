package com.example.intra

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)

    companion object {
        const val KEY_USERNAME = "current_username"
        const val KEY_AUTH_TOKEN = "jwt_auth_token"

        // 🆕 NEW: Server Config Keys
        const val KEY_SERVER_IP = "server_ip"
        const val KEY_SERVER_PORT = "server_port"
        const val KEY_MY_PHOTO = "my_profile_photo" // 🆕 NEW KEY
        const val KEY_BACKGROUND_SERVICE = "background_service_enabled" // ✅ NEW KEY
        const val KEY_SHOW_LUMIR = "show_lumir_assistant" // 🤖 NEW KEY
        const val KEY_LOCATION_ENABLED = "location_services_enabled" // 📍 NEW KEY
        const val KEY_IPTV_ENABLED = "iptv_hub_enabled" // 📺 IPTV KEY
        const val KEY_IPTV_PLAYLIST_URL = "iptv_playlist_url"
        const val DEFAULT_IPTV_PLAYLIST_URL = ""
        const val KEY_LEFT_HAND_MODE = "left_hand_mode_enabled" // 🖐️ Left-Handed Mode KEY
        const val KEY_SWIPE_TO_CALL_ENABLED = "swipe_to_call_enabled" // 📞 Swipe to Call KEY
        const val KEY_THUMB_ARC_KNOB_ENABLED = "thumb_arc_knob_enabled" // 🎛️ Thumb Arc Knob KEY
        const val KEY_CORNER_JOG_DIAL_ENABLED = "corner_jog_dial_enabled" // 🎛️ Corner Jog Dial KEY
        const val KEY_HAS_SEEN_ONBOARDING = "has_seen_onboarding" // 🚀 Onboarding Tour KEY
        const val KEY_CHAT_WALLPAPER_ENABLED = "chat_wallpaper_enabled" // 🎨 Chat Wallpaper KEY
        const val KEY_CHAT_WALLPAPER_TYPE = "chat_wallpaper_type" // "preset_moon" | "custom"
        const val KEY_CHAT_WALLPAPER_DIM = "chat_wallpaper_dim" // 0.0f..0.85f
    }

    // --- EXISTING AUTH METHODS ---
    fun getToken(): String? = prefs.getString(KEY_AUTH_TOKEN, null)
    fun getUsername(): String? = prefs.getString(KEY_USERNAME, null)

    fun saveAuthDetails(username: String, token: String) {
        prefs.edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_AUTH_TOKEN, token)
            .apply()
    }

    fun clearAuthDetails() {
        prefs.edit()
            .remove(KEY_USERNAME)
            .remove(KEY_AUTH_TOKEN)
            .apply()
    }

    fun isLoggedIn(): Boolean {
        return !getUsername().isNullOrEmpty() && !getToken().isNullOrEmpty()
    }

    // --- 🆕 NEW: SERVER CONFIG METHODS ---

    // Default IP wahi rakhenge jo abhi tera hai
    fun getServerIp(): String {
        return prefs.getString(KEY_SERVER_IP, "192.168.31.104") ?: "192.168.31.104"
    }

    fun getServerPort(): String {
        return prefs.getString(KEY_SERVER_PORT, "8000") ?: "8000"
    }

    // IP aur Port save karne ka function
    fun saveServerConfig(ip: String, port: String) {
        prefs.edit()
            .putString(KEY_SERVER_IP, ip.trim())
            .putString(KEY_SERVER_PORT, port.trim())
            .apply()
    }

    // Helper to get full Base URL (http://192.168.x.x:8000/)
    fun getBaseUrl(): String {
        val ip = getServerIp()
        val port = getServerPort()
        return "http://$ip:$port/"
    }
    fun saveMyPhoto(url: String?) {
        prefs.edit().putString(KEY_MY_PHOTO, url).apply()
    }

    // 🆕 Get My Photo URL
    fun getMyPhoto(): String? {
        return prefs.getString(KEY_MY_PHOTO, null)
    }

    // ✅ NEW METHODS
    fun isBackgroundServiceEnabled(): Boolean {
        return prefs.getBoolean(KEY_BACKGROUND_SERVICE, false) // Default OFF rakha hai
    }

    fun setBackgroundService(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_SERVICE, enabled).apply()
    }

    // 🤖 LUMIR VISIBILITY
    fun isShowLumirEnabled(): Boolean {
        return prefs.getBoolean(KEY_SHOW_LUMIR, true) // Default ON
    }

    fun setShowLumir(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LUMIR, enabled).apply()
    }

    // 📍 LOCATION SERVICES (For Weather)
    fun isLocationEnabled(): Boolean {
        return prefs.getBoolean(KEY_LOCATION_ENABLED, false) // Default OFF
    }

    fun setLocationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCATION_ENABLED, enabled).apply()
    }

    // 📺 LIVE TV (IPTV HUB)
    fun isIptvEnabled(): Boolean {
        return prefs.getBoolean(KEY_IPTV_ENABLED, false) // Default OFF
    }

    fun setIptvEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IPTV_ENABLED, enabled).apply()
    }

    fun getIptvPlaylistUrl(): String {
        return prefs.getString(KEY_IPTV_PLAYLIST_URL, DEFAULT_IPTV_PLAYLIST_URL) ?: DEFAULT_IPTV_PLAYLIST_URL
    }

    fun setIptvPlaylistUrl(url: String) {
        prefs.edit().putString(KEY_IPTV_PLAYLIST_URL, url.trim()).apply()
    }

    fun resetIptvPlaylistUrl() {
        prefs.edit().putString(KEY_IPTV_PLAYLIST_URL, DEFAULT_IPTV_PLAYLIST_URL).apply()
    }

    // 🖐️ LEFT-HANDED MODE
    fun isLeftHandModeEnabled(): Boolean {
        return prefs.getBoolean(KEY_LEFT_HAND_MODE, false) // Default OFF
    }

    fun setLeftHandModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LEFT_HAND_MODE, enabled).apply()
    }

    // 📞 SWIPE TO CALL (SAMSUNG J2 STYLE - EXPERIMENTAL)
    fun isSwipeToCallEnabled(): Boolean {
        return prefs.getBoolean(KEY_SWIPE_TO_CALL_ENABLED, true) // Default ON
    }

    fun setSwipeToCallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SWIPE_TO_CALL_ENABLED, enabled).apply()
    }

    // 🎛️ THUMB ARC KNOB (EXPERIMENTAL)
    fun isThumbArcKnobEnabled(): Boolean {
        return prefs.getBoolean(KEY_THUMB_ARC_KNOB_ENABLED, false) // Default OFF
    }

    fun setThumbArcKnobEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_THUMB_ARC_KNOB_ENABLED, enabled).apply()
    }

    // 🎛️ CORNER JOG DIAL (EXPERIMENTAL)
    fun isCornerJogDialEnabled(): Boolean {
        return prefs.getBoolean(KEY_CORNER_JOG_DIAL_ENABLED, true) // Default ON (Promoted to official hero feature!)
    }

    fun setCornerJogDialEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CORNER_JOG_DIAL_ENABLED, enabled).apply()
    }

    // 🚀 ONBOARDING WELCOME TOUR
    fun hasSeenOnboarding(): Boolean {
        return prefs.getBoolean(KEY_HAS_SEEN_ONBOARDING, false)
    }

    fun setHasSeenOnboarding(seen: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_SEEN_ONBOARDING, seen).apply()
    }

    // 🎨 CHAT WALLPAPER
    fun isChatWallpaperEnabled(): Boolean {
        return prefs.getBoolean(KEY_CHAT_WALLPAPER_ENABLED, true) // Default ON
    }

    fun setChatWallpaperEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHAT_WALLPAPER_ENABLED, enabled).apply()
    }

    fun getChatWallpaperType(): String {
        return prefs.getString(KEY_CHAT_WALLPAPER_TYPE, "preset_moon") ?: "preset_moon"
    }

    fun setChatWallpaperType(type: String) {
        prefs.edit().putString(KEY_CHAT_WALLPAPER_TYPE, type).apply()
    }

    fun getChatWallpaperDim(): Float {
        return prefs.getFloat(KEY_CHAT_WALLPAPER_DIM, 0.35f)
    }

    fun setChatWallpaperDim(dim: Float) {
        prefs.edit().putFloat(KEY_CHAT_WALLPAPER_DIM, dim.coerceIn(0f, 0.85f)).apply()
    }
}
