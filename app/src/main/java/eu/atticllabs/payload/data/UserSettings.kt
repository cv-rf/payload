package eu.atticllabs.payload.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VisibilityMode(val label: String, val description: String) {
    EVERYONE("Everyone", "Visible to all nearby devices"),
    MY_DEVICES("My devices", "Visible only to signed-in & trusted devices"),
    CONTACTS("Contacts", "Visible only to saved contacts")
}

object UserSettings {
    private const val PREFS_NAME = "payload_user_prefs"

    private const val KEY_POPUPS_ENABLED = "popups_enabled"
    private const val KEY_DIRECT_OPEN_LINKS = "direct_open_links"
    private const val KEY_VISIBILITY_MODE = "visibility_mode"
    private const val KEY_TEMP_VISIBILITY_END = "temp_visibility_end"
    private const val KEY_ONE_UI_THEME = "one_ui_theme"
    private const val KEY_SHOW_RECENTS = "show_recents"
    private const val KEY_SHOW_NEARBY_DEVICES = "show_nearby_devices"
    private const val KEY_SHOW_DEVICE_DETAILS = "show_device_details"

    private var prefs: SharedPreferences? = null

    private val _popupsEnabled = MutableStateFlow(true)
    val popupsEnabled: StateFlow<Boolean> = _popupsEnabled.asStateFlow()

    private val _directOpenLinks = MutableStateFlow(false)
    val directOpenLinks: StateFlow<Boolean> = _directOpenLinks.asStateFlow()

    private val _visibilityMode = MutableStateFlow(VisibilityMode.EVERYONE)
    val visibilityMode: StateFlow<VisibilityMode> = _visibilityMode.asStateFlow()

    private val _tempVisibilityEndTime = MutableStateFlow(0L)
    val tempVisibilityEndTime: StateFlow<Long> = _tempVisibilityEndTime.asStateFlow()

    private val _oneUiThemeEnabled = MutableStateFlow(false)
    val oneUiThemeEnabled: StateFlow<Boolean> = _oneUiThemeEnabled.asStateFlow()

    private val _showRecents = MutableStateFlow(true)
    val showRecents: StateFlow<Boolean> = _showRecents.asStateFlow()

    private val _showNearbyDevices = MutableStateFlow(true)
    val showNearbyDevices: StateFlow<Boolean> = _showNearbyDevices.asStateFlow()

    private val _showDeviceDetails = MutableStateFlow(true)
    val showDeviceDetails: StateFlow<Boolean> = _showDeviceDetails.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val shared = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = shared

        _popupsEnabled.value = shared.getBoolean(KEY_POPUPS_ENABLED, true)
        _directOpenLinks.value = shared.getBoolean(KEY_DIRECT_OPEN_LINKS, false)
        val modeStr = shared.getString(KEY_VISIBILITY_MODE, VisibilityMode.EVERYONE.name)
        _visibilityMode.value = try { VisibilityMode.valueOf(modeStr ?: VisibilityMode.EVERYONE.name) } catch (e: Exception) { VisibilityMode.EVERYONE }
        _tempVisibilityEndTime.value = shared.getLong(KEY_TEMP_VISIBILITY_END, 0L)
        _oneUiThemeEnabled.value = shared.getBoolean(KEY_ONE_UI_THEME, false)
        _showRecents.value = shared.getBoolean(KEY_SHOW_RECENTS, true)
        _showNearbyDevices.value = shared.getBoolean(KEY_SHOW_NEARBY_DEVICES, true)
        _showDeviceDetails.value = shared.getBoolean(KEY_SHOW_DEVICE_DETAILS, true)
    }

    fun setPopupsEnabled(enabled: Boolean) {
        _popupsEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_POPUPS_ENABLED, enabled)?.apply()
    }

    fun setDirectOpenLinks(enabled: Boolean) {
        _directOpenLinks.value = enabled
        prefs?.edit()?.putBoolean(KEY_DIRECT_OPEN_LINKS, enabled)?.apply()
    }

    fun setVisibilityMode(mode: VisibilityMode) {
        _visibilityMode.value = mode
        prefs?.edit()?.putString(KEY_VISIBILITY_MODE, mode.name)?.apply()
    }

    fun enableTemporaryVisibilityFor10Min() {
        val endTime = System.currentTimeMillis() + (10 * 60 * 1000L)
        _tempVisibilityEndTime.value = endTime
        prefs?.edit()?.putLong(KEY_TEMP_VISIBILITY_END, endTime)?.apply()
    }

    fun setOneUiThemeEnabled(enabled: Boolean) {
        _oneUiThemeEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_ONE_UI_THEME, enabled)?.apply()
    }

    fun setShowRecents(show: Boolean) {
        _showRecents.value = show
        prefs?.edit()?.putBoolean(KEY_SHOW_RECENTS, show)?.apply()
    }

    fun setShowNearbyDevices(show: Boolean) {
        _showNearbyDevices.value = show
        prefs?.edit()?.putBoolean(KEY_SHOW_NEARBY_DEVICES, show)?.apply()
    }

    fun setShowDeviceDetails(show: Boolean) {
        _showDeviceDetails.value = show
        prefs?.edit()?.putBoolean(KEY_SHOW_DEVICE_DETAILS, show)?.apply()
    }

    fun isTemporaryVisibilityActive(): Boolean {
        return System.currentTimeMillis() < _tempVisibilityEndTime.value
    }

    fun getEffectiveVisibilityMode(): VisibilityMode {
        return if (isTemporaryVisibilityActive()) VisibilityMode.EVERYONE else _visibilityMode.value
    }
}
