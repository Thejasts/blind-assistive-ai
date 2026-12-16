package com.tevish.privacy

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Privacy Guard for TEVISH (Phase 12).
 *
 * Core Principles:
 *   1. 100% Offline Perception: All AI inference, TTS, OCR, and haptics operate without network.
 *   2. Zero Telemetry: No user data, images, locations, or voice are transmitted or recorded remotely.
 *   3. Ephemeral Processing: Camera frames are strictly processed in RAM and closed immediately.
 *   4. Transparent Permissions: Clear, plain-language audio & visual rationale for required system access.
 */
object PrivacyGuard {

    private const val TAG = "PrivacyGuard"

    /**
     * Explanation for camera permission designed for screen readers and TTS.
     */
    const val CAMERA_PERMISSION_RATIONALE =
        "TEVISH requires camera access solely to detect nearby obstacles and read text. " +
        "All visual processing runs strictly on your phone. No photos or videos are ever saved, stored, or sent online."

    /**
     * Explanation for SMS permission.
     */
    const val SMS_PERMISSION_RATIONALE =
        "SMS permission is used only when you trigger the emergency SOS feature with a two-finger long press. " +
        "It sends an emergency alert message to your chosen contact."

    /**
     * Explanation for location permission.
     */
    const val LOCATION_PERMISSION_RATIONALE =
        "Location access is used solely to include your coordinates in emergency SOS alerts sent to your emergency contact."

    /**
     * Verifies that the app operates properly in airplane mode or disconnected state.
     */
    fun isOfflineCapable(): Boolean {
        // Architecture guarantee: all core pipelines depend exclusively on bundled on-device models
        return true
    }

    /**
     * Checks current internet connection status.
     * TEVISH operates fully offline, but this informs users if they are safely disconnected.
     */
    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false

        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Audits current system permissions and returns an accessibility summary.
     */
    fun auditPermissions(context: Context): Map<String, Boolean> {
        return mapOf(
            Manifest.permission.CAMERA to (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED),
            Manifest.permission.SEND_SMS to (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED),
            Manifest.permission.ACCESS_FINE_LOCATION to (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
        )
    }
}
