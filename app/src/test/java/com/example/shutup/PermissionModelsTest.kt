package com.example.shutup

import com.example.shutup.platform.OemFamily
import com.example.shutup.platform.PermissionKey
import com.example.shutup.platform.PermissionStateSnapshot
import com.example.shutup.platform.QuietMode
import com.example.shutup.platform.detectOemFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionModelsTest {

    @Test
    fun quietModeDefaultsToVibrate() {
        assertEquals(QuietMode.VIBRATE, QuietMode.DEFAULT)
        assertEquals(QuietMode.VIBRATE, QuietMode.fromStorageKey(null))
        assertEquals(QuietMode.VIBRATE, QuietMode.fromStorageKey("unknown_mode"))
        assertEquals(QuietMode.SILENT, QuietMode.fromStorageKey("silent"))
        assertEquals(QuietMode.DND, QuietMode.fromStorageKey("DND"))
    }

    @Test
    fun permissionSnapshotTracksRequiredVsOptional() {
        val empty = PermissionStateSnapshot()
        assertFalse(empty.allRequiredGranted)
        assertEquals(0, empty.requiredGrantedCount)
        assertEquals(6, empty.requiredTotalCount)
        assertEquals(0f, empty.progressFraction, 0.0001f)

        val requiredOnly = PermissionStateSnapshot(
            locationGranted = true,
            backgroundLocationGranted = true,
            nearbyWifiGranted = true,
            notificationPolicyGranted = true,
            activityRecognitionGranted = true,
            batteryUnrestricted = true,
            autoStartReviewed = false,
            notificationsGranted = false
        )
        assertTrue(requiredOnly.allRequiredGranted)
        assertTrue(requiredOnly.missingRequired.isEmpty())
        assertEquals(1f, requiredOnly.progressFraction, 0.0001f)
    }

    @Test
    fun permissionSnapshotReportsPartialProgress() {
        val partial = PermissionStateSnapshot(
            locationGranted = true,
            nearbyWifiGranted = true,
            notificationPolicyGranted = true
        )
        assertFalse(partial.allRequiredGranted)
        assertEquals(3, partial.requiredGrantedCount)
        assertEquals(0.5f, partial.progressFraction, 0.0001f)
        assertEquals(
            listOf(
                PermissionKey.BACKGROUND_LOCATION,
                PermissionKey.ACTIVITY_RECOGNITION,
                PermissionKey.BATTERY_OPTIMIZATION
            ),
            partial.missingRequired
        )
    }

    @Test
    fun detectOemFamilyClassifiesManufacturers() {
        assertEquals(OemFamily.XIAOMI, detectOemFamily("Xiaomi", "Redmi"))
        assertEquals(OemFamily.XIAOMI, detectOemFamily("POCO", "poco"))
        assertEquals(OemFamily.ONEPLUS_OPPO_REALME, detectOemFamily("OnePlus", "OnePlus"))
        assertEquals(OemFamily.ONEPLUS_OPPO_REALME, detectOemFamily("OPPO", "realme"))
        assertEquals(OemFamily.VIVO_IQOO, detectOemFamily("vivo", "iQOO"))
        assertEquals(OemFamily.SAMSUNG, detectOemFamily("samsung", "samsung"))
        assertEquals(OemFamily.HUAWEI_HONOR, detectOemFamily("HONOR", "honor"))
        assertEquals(OemFamily.ASUS, detectOemFamily("asus", "asus"))
        assertEquals(OemFamily.STANDARD_ANDROID, detectOemFamily("Google", "google"))
        assertEquals(OemFamily.STANDARD_ANDROID, detectOemFamily(null, null))
    }
}
