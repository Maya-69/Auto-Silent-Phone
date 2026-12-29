package com.example.shutup.platform

/**
 * Sound modes ShutUp can apply when entering a saved quiet room or building.
 * VIBRATE is the default product choice per user specification.
 */
enum class QuietMode(
    val displayName: String,
    val shortDescription: String
) {
    VIBRATE("Vibrate", "Calls & alerts vibrate quietly"),
    SILENT("Silent", "No ring and no vibration"),
    DND("DND", "Do Not Disturb priority rules"),
    RING("Ring", "Keep normal ring sound on");

    companion object {
        val DEFAULT: QuietMode = VIBRATE

        fun fromStorageKey(raw: String?): QuietMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
    }
}

enum class PermissionKey(
    val title: String,
    val description: String,
    val requiredForCore: Boolean
) {
    LOCATION(
        title = "Precise Location",
        description = "Detects when you arrive at a saved campus or building.",
        requiredForCore = true
    ),
    NEARBY_WIFI(
        title = "Nearby Wi-Fi Devices",
        description = "Reads multi-AP Wi-Fi signals for room-level accuracy.",
        requiredForCore = true
    ),
    NOTIFICATION_POLICY(
        title = "Do Not Disturb Access",
        description = "Lets ShutUp switch Vibrate, Silent, DND, and Ring cleanly.",
        requiredForCore = true
    ),
    BACKGROUND_LOCATION(
        title = "Background Location",
        description = "Recommended: set to \"Allow all the time\" for screen-off switching.",
        requiredForCore = false
    ),
    BATTERY_OPTIMIZATION(
        title = "Unrestricted Battery",
        description = "Recommended: stops Android from pausing background checks.",
        requiredForCore = false
    ),
    ACTIVITY_RECOGNITION(
        title = "Physical Activity",
        description = "Optional: improves short 4–10 step walk detection between rooms.",
        requiredForCore = false
    ),
    AUTO_START(
        title = "AutoStart & Background",
        description = "Optional: helpful on Xiaomi, OnePlus, Oppo, Vivo & Samsung phones.",
        requiredForCore = false
    ),
    POST_NOTIFICATIONS(
        title = "Notifications",
        description = "Optional: shows status alerts during room transitions.",
        requiredForCore = false
    )
}

data class PermissionStateSnapshot(
    val locationGranted: Boolean = false,
    val backgroundLocationGranted: Boolean = false,
    val nearbyWifiGranted: Boolean = false,
    val notificationPolicyGranted: Boolean = false,
    val activityRecognitionGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val autoStartReviewed: Boolean = false,
    val notificationsGranted: Boolean = false
) {
    fun isGranted(key: PermissionKey): Boolean = when (key) {
        PermissionKey.LOCATION -> locationGranted
        PermissionKey.BACKGROUND_LOCATION -> backgroundLocationGranted
        PermissionKey.NEARBY_WIFI -> nearbyWifiGranted
        PermissionKey.NOTIFICATION_POLICY -> notificationPolicyGranted
        PermissionKey.ACTIVITY_RECOGNITION -> activityRecognitionGranted
        PermissionKey.BATTERY_OPTIMIZATION -> batteryUnrestricted
        PermissionKey.AUTO_START -> autoStartReviewed
        PermissionKey.POST_NOTIFICATIONS -> notificationsGranted
    }

    val requiredKeys: List<PermissionKey>
        get() = PermissionKey.entries.filter { it.requiredForCore }

    val optionalKeys: List<PermissionKey>
        get() = PermissionKey.entries.filterNot { it.requiredForCore }

    val requiredGrantedCount: Int
        get() = requiredKeys.count { isGranted(it) }

    val requiredTotalCount: Int
        get() = requiredKeys.size

    val optionalGrantedCount: Int
        get() = optionalKeys.count { isGranted(it) }

    val optionalTotalCount: Int
        get() = optionalKeys.size

    val missingRequired: List<PermissionKey>
        get() = requiredKeys.filterNot { isGranted(it) }

    val allRequiredGranted: Boolean
        get() = missingRequired.isEmpty()

    val progressFraction: Float
        get() = if (requiredTotalCount == 0) 1f else requiredGrantedCount.toFloat() / requiredTotalCount.toFloat()
}

enum class OemFamily(val displayLabel: String) {
    XIAOMI("Xiaomi / Redmi / POCO"),
    ONEPLUS_OPPO_REALME("OnePlus / Oppo / Realme"),
    VIVO_IQOO("Vivo / iQOO"),
    SAMSUNG("Samsung"),
    HUAWEI_HONOR("Huawei / Honor"),
    ASUS("ASUS"),
    STANDARD_ANDROID("Standard Android")
}

/**
 * Pure Kotlin manufacturer classifier (unit-testable without Robolectric).
 */
fun detectOemFamily(manufacturer: String?, brand: String?): OemFamily {
    val combined = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
    return when {
        "xiaomi" in combined || "redmi" in combined || "poco" in combined -> OemFamily.XIAOMI
        "oneplus" in combined || "oppo" in combined || "realme" in combined -> OemFamily.ONEPLUS_OPPO_REALME
        "vivo" in combined || "iqoo" in combined -> OemFamily.VIVO_IQOO
        "samsung" in combined -> OemFamily.SAMSUNG
        "huawei" in combined || "honor" in combined -> OemFamily.HUAWEI_HONOR
        "asus" in combined -> OemFamily.ASUS
        else -> OemFamily.STANDARD_ANDROID
    }
}
