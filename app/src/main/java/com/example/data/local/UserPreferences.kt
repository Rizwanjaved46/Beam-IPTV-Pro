package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.beamDataStore: DataStore<Preferences> by preferencesDataStore(name = "beam_prefs")

enum class ThemeMode(val label: String) {
    MIDNIGHT_GLASS("Midnight Glass"),
    AMOLED("AMOLED"),
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

/** Tinted Liquid Glass themes (Patch 09). Graphite = current default look. */
enum class GlassTheme(val label: String) {
    GRAPHITE("Graphite"),
    FROSTED("Frosted"),
    SILK("Silk"),
    CERAMIC_GLAZE("Ceramic Glaze"),
    VELVET("Velvet"),
    LIQUID_CHROME("Liquid Chrome")
}

/**
 * Animated Nav label modes (Patch 11, trimmed Patch 12).
 * Two modes only: Selected label (default) or Icons only.
 * A stored legacy "LABELS" value no longer matches an entry and
 * migrates to SELECTED_LABEL on read below.
 */
enum class NavLabelMode(val label: String) {
    SELECTED_LABEL("Selected label"),
    ICONS_ONLY("Icons only")
}

enum class AccentSwatch(val label: String) {
    ELECTRIC_BLUE("Electric Blue"),
    CINEMA_RED("Cinema Red"),
    EMERALD("Emerald"),
    AMBER("Amber Gold"),
    VIOLET("Violet Glow")
}

enum class BufferProfile(
    val label: String,
    val description: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int
) {
    FAST_ZAP(
        label = "Fast Zap",
        description = "Instant channel switching on strong Wi-Fi",
        minBufferMs = 2500,
        maxBufferMs = 15000,
        bufferForPlaybackMs = 750,
        bufferForPlaybackAfterRebufferMs = 1500
    ),
    BALANCED(
        label = "Balanced",
        description = "Smooth default for daily IPTV viewing",
        minBufferMs = 6000,
        maxBufferMs = 30000,
        bufferForPlaybackMs = 1500,
        bufferForPlaybackAfterRebufferMs = 3000
    ),
    HIGH_STABILITY(
        label = "High Stability",
        description = "Deep buffer for unstable mobile or distant servers",
        minBufferMs = 15000,
        maxBufferMs = 60000,
        bufferForPlaybackMs = 3500,
        bufferForPlaybackAfterRebufferMs = 6000
    )
}

enum class LiveStreamFormat(val extension: String, val label: String) {
    TS("ts", "MPEG-TS (.ts)")
}

enum class UserAgentPreset(val label: String, val headerValue: String) {
    IPTV_SMARTERS("IPTVSmartersPro", "IPTVSmartersPro"),
    XCIPTV("XCIPTV", "XCIPTV"),
    LAVF("Lavf/FFmpeg", "Lavf/60.3.100"),
    OKHTTP("okhttp", "okhttp/4.12.0"),
    VLC("VLC", "VLC/3.0.18 LibVLC/3.0.18"),
    DALVIK("Dalvik", "Dalvik/2.1.0 (Linux; U; Android 14)")
}

data class AccountProfile(
    val profileName: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val status: String = "",
    val expiryEpochSec: Long = 0L,
    val activeConnections: Int = 0,
    val maxConnections: Int = 1,
    val lastSyncedMs: Long = 0L
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    val displayName: String
        get() = profileName.trim().ifBlank { username.ifBlank { "Beam" } }

    val avatarLetter: String
        get() = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "B"
}

data class BeamPreferences(
    val account: AccountProfile = AccountProfile(),
    val themeMode: ThemeMode = ThemeMode.MIDNIGHT_GLASS,
    val accentSwatch: AccentSwatch = AccentSwatch.ELECTRIC_BLUE,
    val glassTheme: GlassTheme = GlassTheme.GRAPHITE,
    val navLabelMode: NavLabelMode = NavLabelMode.SELECTED_LABEL,
    val dynamicColor: Boolean = false,
    val auroraBackground: Boolean = true,
    val categoriesPinned: Boolean = true, // Option A default ("categories stay")
    val defaultLiveFormat: LiveStreamFormat = LiveStreamFormat.TS,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val userAgentPreset: UserAgentPreset = UserAgentPreset.IPTV_SMARTERS,
    val autoRefresh7Days: Boolean = true,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateTag: String = "",
    val recentSearches: List<String> = emptyList()
) {
    companion object {
        const val DEFAULT_GITHUB_REPO = "Rizwanjaved46/Beam-IPTV-Pro"
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val ENC_SERVER_URL = stringPreferencesKey("enc_server_url")
        val ENC_USERNAME = stringPreferencesKey("enc_username")
        val ENC_PASSWORD = stringPreferencesKey("enc_password")
        // Legacy plaintext keys (migrated automatically to Android Keystore-encrypted keys and deleted)
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val ACCOUNT_STATUS = stringPreferencesKey("account_status")
        val EXPIRY_EPOCH = longPreferencesKey("expiry_epoch")
        val ACTIVE_CONS = intPreferencesKey("active_cons")
        val MAX_CONS = intPreferencesKey("max_cons")
        val LAST_SYNCED = longPreferencesKey("last_synced")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_SWATCH = stringPreferencesKey("accent_swatch")
        val GLASS_THEME = stringPreferencesKey("glass_theme")
        val NAV_LABEL_MODE = stringPreferencesKey("nav_label_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AURORA_BACKGROUND = booleanPreferencesKey("aurora_background")
        val CATEGORIES_PINNED = booleanPreferencesKey("categories_pinned")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val USER_AGENT = stringPreferencesKey("user_agent")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh_7_days")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SKIPPED_UPDATE_TAG = stringPreferencesKey("skipped_update_tag")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val preferences: Flow<BeamPreferences> = context.beamDataStore.data.map { prefs ->
        val serverUrl = prefs[Keys.ENC_SERVER_URL]?.let(CredentialCipher::decrypt)
            .takeUnless { it.isNullOrBlank() }
            ?: prefs[Keys.SERVER_URL].orEmpty()
        val username = prefs[Keys.ENC_USERNAME]?.let(CredentialCipher::decrypt)
            .takeUnless { it.isNullOrBlank() }
            ?: prefs[Keys.USERNAME].orEmpty()
        val password = prefs[Keys.ENC_PASSWORD]?.let(CredentialCipher::decrypt)
            .takeUnless { it.isNullOrBlank() }
            ?: prefs[Keys.PASSWORD].orEmpty()

        BeamPreferences(
            account = AccountProfile(
                profileName = prefs[Keys.PROFILE_NAME].orEmpty(),
                serverUrl = serverUrl,
                username = username,
                password = password,
                status = prefs[Keys.ACCOUNT_STATUS].orEmpty(),
                expiryEpochSec = prefs[Keys.EXPIRY_EPOCH] ?: 0L,
                activeConnections = prefs[Keys.ACTIVE_CONS] ?: 0,
                maxConnections = prefs[Keys.MAX_CONS] ?: 1,
                lastSyncedMs = prefs[Keys.LAST_SYNCED] ?: 0L
            ),
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.MIDNIGHT_GLASS,
            accentSwatch = prefs[Keys.ACCENT_SWATCH]?.let { name ->
                AccentSwatch.entries.firstOrNull { it.name == name }
            } ?: AccentSwatch.ELECTRIC_BLUE,
            glassTheme = prefs[Keys.GLASS_THEME]?.let { name ->
                GlassTheme.entries.firstOrNull { it.name == name }
            } ?: GlassTheme.GRAPHITE,
            navLabelMode = prefs[Keys.NAV_LABEL_MODE]?.let { name ->
                NavLabelMode.entries.firstOrNull { it.name == name }
            } ?: NavLabelMode.SELECTED_LABEL,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            auroraBackground = prefs[Keys.AURORA_BACKGROUND] ?: true,
            categoriesPinned = prefs[Keys.CATEGORIES_PINNED] ?: true,
            defaultLiveFormat = LiveStreamFormat.TS,
            bufferProfile = prefs[Keys.BUFFER_PROFILE]?.let { name ->
                BufferProfile.entries.firstOrNull { it.name == name }
            } ?: BufferProfile.BALANCED,
            userAgentPreset = prefs[Keys.USER_AGENT]?.let { name ->
                UserAgentPreset.entries.firstOrNull { it.name == name }
            } ?: UserAgentPreset.IPTV_SMARTERS,
            autoRefresh7Days = prefs[Keys.AUTO_REFRESH] ?: true,
            // Update source is pinned; any previously stored value is ignored.
            githubRepo = BeamPreferences.DEFAULT_GITHUB_REPO,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            skippedUpdateTag = prefs[Keys.SKIPPED_UPDATE_TAG].orEmpty(),
            recentSearches = prefs[Keys.RECENT_SEARCHES]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        )
    }.flowOn(Dispatchers.IO)

    suspend fun saveAccount(account: AccountProfile) {
        val cleanServer = account.serverUrl.trim().trimEnd('/')
        val cleanUser = account.username.trim()
        val cleanPass = account.password.trim()
        context.beamDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = account.profileName.trim()
            prefs[Keys.ENC_SERVER_URL] = CredentialCipher.encrypt(cleanServer)
            prefs[Keys.ENC_USERNAME] = CredentialCipher.encrypt(cleanUser)
            prefs[Keys.ENC_PASSWORD] = CredentialCipher.encrypt(cleanPass)
            // Always remove legacy plaintext keys
            prefs.remove(Keys.SERVER_URL)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.PASSWORD)
            prefs[Keys.ACCOUNT_STATUS] = account.status
            prefs[Keys.EXPIRY_EPOCH] = account.expiryEpochSec
            prefs[Keys.ACTIVE_CONS] = account.activeConnections
            prefs[Keys.MAX_CONS] = account.maxConnections.coerceAtLeast(1)
            if (account.lastSyncedMs > 0L) {
                prefs[Keys.LAST_SYNCED] = account.lastSyncedMs
            }
        }
    }

    suspend fun migrateLegacyPlaintextCredentialsIfNeeded() = withContext(Dispatchers.IO) {
        val snapshot = context.beamDataStore.data.first()
        if (snapshot[Keys.SERVER_URL] == null &&
            snapshot[Keys.USERNAME] == null &&
            snapshot[Keys.PASSWORD] == null
        ) {
            return@withContext
        }
        context.beamDataStore.edit { prefs ->
            val legacyServer = prefs[Keys.SERVER_URL]
            val legacyUser = prefs[Keys.USERNAME]
            val legacyPass = prefs[Keys.PASSWORD]
            var migrated = false
            if (!legacyServer.isNullOrBlank()) {
                if (prefs[Keys.ENC_SERVER_URL].isNullOrBlank()) {
                    prefs[Keys.ENC_SERVER_URL] = CredentialCipher.encrypt(legacyServer)
                }
                prefs.remove(Keys.SERVER_URL)
                migrated = true
            }
            if (!legacyUser.isNullOrBlank()) {
                if (prefs[Keys.ENC_USERNAME].isNullOrBlank()) {
                    prefs[Keys.ENC_USERNAME] = CredentialCipher.encrypt(legacyUser)
                }
                prefs.remove(Keys.USERNAME)
                migrated = true
            }
            if (!legacyPass.isNullOrBlank()) {
                if (prefs[Keys.ENC_PASSWORD].isNullOrBlank()) {
                    prefs[Keys.ENC_PASSWORD] = CredentialCipher.encrypt(legacyPass)
                }
                prefs.remove(Keys.PASSWORD)
                migrated = true
            }
            if (migrated) {
                // Ensure no empty leftover plaintext keys remain
                prefs.remove(Keys.SERVER_URL)
                prefs.remove(Keys.USERNAME)
                prefs.remove(Keys.PASSWORD)
            }
        }
    }

    suspend fun updateProfileName(profileName: String) {
        context.beamDataStore.edit { it[Keys.PROFILE_NAME] = profileName.trim() }
    }

    suspend fun updateLastSynced(timestampMs: Long) {
        context.beamDataStore.edit { it[Keys.LAST_SYNCED] = timestampMs }
    }

    suspend fun clearAccount() {
        context.beamDataStore.edit { prefs ->
            prefs.remove(Keys.PROFILE_NAME)
            prefs.remove(Keys.ENC_SERVER_URL)
            prefs.remove(Keys.ENC_USERNAME)
            prefs.remove(Keys.ENC_PASSWORD)
            prefs.remove(Keys.SERVER_URL)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.PASSWORD)
            prefs.remove(Keys.ACCOUNT_STATUS)
            prefs.remove(Keys.EXPIRY_EPOCH)
            prefs.remove(Keys.ACTIVE_CONS)
            prefs.remove(Keys.MAX_CONS)
            prefs.remove(Keys.LAST_SYNCED)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.beamDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentSwatch(swatch: AccentSwatch) {
        context.beamDataStore.edit { it[Keys.ACCENT_SWATCH] = swatch.name }
    }

    suspend fun setGlassTheme(theme: GlassTheme) {
        context.beamDataStore.edit { it[Keys.GLASS_THEME] = theme.name }
    }

    suspend fun setNavLabelMode(mode: NavLabelMode) {
        context.beamDataStore.edit { it[Keys.NAV_LABEL_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.beamDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAuroraBackground(enabled: Boolean) {
        context.beamDataStore.edit { it[Keys.AURORA_BACKGROUND] = enabled }
    }

    suspend fun setCategoriesPinned(pinned: Boolean) {
        context.beamDataStore.edit { it[Keys.CATEGORIES_PINNED] = pinned }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.beamDataStore.edit { it[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun setUserAgentPreset(preset: UserAgentPreset) {
        context.beamDataStore.edit { it[Keys.USER_AGENT] = preset.name }
    }

    suspend fun setAutoRefresh7Days(enabled: Boolean) {
        context.beamDataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun setGithubRepo(repoSlug: String) {
        context.beamDataStore.edit { prefs ->
            prefs[Keys.GITHUB_REPO] = repoSlug.trim()
            prefs.remove(Keys.SKIPPED_UPDATE_TAG)
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.beamDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setSkippedUpdateTag(tag: String) {
        context.beamDataStore.edit { it[Keys.SKIPPED_UPDATE_TAG] = tag.trim() }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("|", " ")
        if (clean.length < 2) return
        context.beamDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("|")
                ?.filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
                ?: emptyList()
            prefs[Keys.RECENT_SEARCHES] = (listOf(clean) + current).take(8).joinToString("|")
        }
    }

    suspend fun clearRecentSearches() {
        context.beamDataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

}
