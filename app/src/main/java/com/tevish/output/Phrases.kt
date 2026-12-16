package com.tevish.output

import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket

/**
 * Localized phrase dictionary for TEVISH.
 *
 * Supports:
 *   - English (en)
 *   - Kannada (kn)
 *   - Hindi (hi)
 *
 * Uses concise, low-cognitive-load phrasing.
 * Example:
 *   English: "person, ahead, immediate"
 *   Kannada: "ವ್ಯಕ್ತಿ, ಮುಂದೆ, ತಕ್ಷಣ"
 *   Hindi:   "व्यक्ति, सामने, तुरंत"
 */
object Phrases {

    enum class SupportedLanguage(val code: String, val displayName: String) {
        ENGLISH("en", "English"),
        KANNADA("kn", "ಕನ್ನಡ (Kannada)"),
        HINDI("hi", "हिन्दी (Hindi)");

        companion object {
            fun fromCode(code: String): SupportedLanguage {
                return entries.find { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
            }
        }
    }

    private val DIRECTION_MAP = mapOf(
        SupportedLanguage.ENGLISH to mapOf(
            Direction.FAR_LEFT to "far left",
            Direction.LEFT to "left",
            Direction.AHEAD to "ahead",
            Direction.RIGHT to "right",
            Direction.FAR_RIGHT to "far right"
        ),
        SupportedLanguage.KANNADA to mapOf(
            Direction.FAR_LEFT to "ತೀರಾ ಎಡಕ್ಕೆ",
            Direction.LEFT to "ಎಡಕ್ಕೆ",
            Direction.AHEAD to "ಮುಂದೆ",
            Direction.RIGHT to "ಬಲಕ್ಕೆ",
            Direction.FAR_RIGHT to "ತೀರಾ ಬಲಕ್ಕೆ"
        ),
        SupportedLanguage.HINDI to mapOf(
            Direction.FAR_LEFT to "बहुत बाईं ओर",
            Direction.LEFT to "बाईं ओर",
            Direction.AHEAD to "सामने",
            Direction.RIGHT to "दाईं ओर",
            Direction.FAR_RIGHT to "बहुत दाईं ओर"
        )
    )

    private val DISTANCE_MAP = mapOf(
        SupportedLanguage.ENGLISH to mapOf(
            DistanceBucket.IMMEDIATE to "immediate",
            DistanceBucket.NEAR to "near",
            DistanceBucket.MID to "mid distance",
            DistanceBucket.FAR to "far"
        ),
        SupportedLanguage.KANNADA to mapOf(
            DistanceBucket.IMMEDIATE to "ತಕ್ಷಣ",
            DistanceBucket.NEAR to "ಹತ್ತಿರ",
            DistanceBucket.MID to "ಮಧ್ಯ ದೂರ",
            DistanceBucket.FAR to "ದೂರ"
        ),
        SupportedLanguage.HINDI to mapOf(
            DistanceBucket.IMMEDIATE to "तुरंत",
            DistanceBucket.NEAR to "पास",
            DistanceBucket.MID to "मध्यम दूरी",
            DistanceBucket.FAR to "दूर"
        )
    )

    private val OBJECT_MAP = mapOf(
        SupportedLanguage.ENGLISH to mapOf(
            "person" to "person",
            "chair" to "chair",
            "door" to "door",
            "car" to "car",
            "bus" to "bus",
            "truck" to "truck",
            "motorcycle" to "motorcycle",
            "bicycle" to "bicycle",
            "dog" to "dog",
            "bottle" to "bottle",
            "stairs" to "stairs",
            "traffic light" to "traffic light"
        ),
        SupportedLanguage.KANNADA to mapOf(
            "person" to "ವ್ಯಕ್ತಿ",
            "chair" to "ಕುರ್ಚಿ",
            "door" to "ಬಾಗಿಲು",
            "car" to "ಕಾರು",
            "bus" to "ಬಸ್ಸು",
            "truck" to "ಲಾರಿ",
            "motorcycle" to "ಬೈಕ್",
            "bicycle" to "ಸೈಕಲ್",
            "dog" to "ನಾಯಿ",
            "bottle" to "ಬಾಟಲಿ",
            "stairs" to "ಮೆಟ್ಟಿಲುಗಳು",
            "traffic light" to "ಟ್ರಾಫಿಕ್ ಸಿಗ್ನಲ್"
        ),
        SupportedLanguage.HINDI to mapOf(
            "person" to "व्यक्ति",
            "chair" to "कुर्सी",
            "door" to "दरवाजा",
            "car" to "गाड़ी",
            "bus" to "बस",
            "truck" to "ट्रक",
            "motorcycle" to "मोटरसाइकिल",
            "bicycle" to "साइकिल",
            "dog" to "कुत्ता",
            "bottle" to "बोतल",
            "stairs" to "सीढ़ियां",
            "traffic light" to "ट्रैफिक लाइट"
        )
    )

    private val SYSTEM_MESSAGES = mapOf(
        SupportedLanguage.ENGLISH to mapOf(
            "approaching" to "approaching",
            "ready" to "TEVISH ready",
            "paused" to "Detection paused",
            "resumed" to "Detection resumed",
            "sos_sent" to "Emergency SOS message sent",
            "sos_failed" to "Emergency SOS failed to send",
            "sos_triggered" to "Emergency alert triggered",
            "ocr_starting" to "Reading text",
            "ocr_none" to "No readable text detected",
            "find_started" to "Searching for",
            "find_found" to "Found",
            "device_flat" to "Device is flat, pausing vision",
            "device_upright" to "Vision active"
        ),
        SupportedLanguage.KANNADA to mapOf(
            "approaching" to "ಹತ್ತಿರ ಬರುತ್ತಿದೆ",
            "ready" to "ಟೆವಿಶ್ ಸಿದ್ಧವಾಗಿದೆ",
            "paused" to "ಗುರುತಿಸುವಿಕೆ ನಿಲ್ಲಿಸಲಾಗಿದೆ",
            "resumed" to "ಗುರುತಿಸುವಿಕೆ ಮುಂದುವರೆದಿದೆ",
            "sos_sent" to "ತುರ್ತು ಸಂದೇಶ ಕಳುಹಿಸಲಾಗಿದೆ",
            "sos_failed" to "ತುರ್ತು ಸಂದೇಶ ಕಳುಹಿಸಲು ವಿಫಲವಾಗಿದೆ",
            "sos_triggered" to "ತುರ್ತು ಎಚ್ಚರಿಕೆ ಸಕ್ರಿಯವಾಗಿದೆ",
            "ocr_starting" to "ಪಠ್ಯವನ್ನು ಓದಲಾಗುತ್ತಿದೆ",
            "ocr_none" to "ಯಾವುದೇ ಪಠ್ಯ ಕಂಡುಬಂದಿಲ್ಲ",
            "find_started" to "ಹುಡುಕಲಾಗುತ್ತಿದೆ",
            "find_found" to "ಸಿಕ್ಕಿದೆ",
            "device_flat" to "ಸಾಧನ ಕೆಳಗಿದೆ, ನಿಲ್ಲಿಸಲಾಗಿದೆ",
            "device_upright" to "ದೃಷ್ಟಿ ಸಕ್ರಿಯವಾಗಿದೆ"
        ),
        SupportedLanguage.HINDI to mapOf(
            "approaching" to "पास आ रहा है",
            "ready" to "टेविश तैयार है",
            "paused" to "पहचान रोकी गई",
            "resumed" to "पहचान फिर शुरू",
            "sos_sent" to "आपातकालीन संदेश भेजा गया",
            "sos_failed" to "आपातकालीन संदेश भेजने में विफल",
            "sos_triggered" to "आपातकालीन चेतावनी शुरू",
            "ocr_starting" to "पाठ पढ़ा जा रहा है",
            "ocr_none" to "कोई पाठ नहीं मिला",
            "find_started" to "खोजा जा रहा है",
            "find_found" to "मिल गया",
            "device_flat" to "डिवाइस सपाट है, दृष्टि रोकी गई",
            "device_upright" to "दृष्टि सक्रिय है"
        )
    )

    fun getDirectionPhrase(direction: Direction, lang: SupportedLanguage): String {
        return DIRECTION_MAP[lang]?.get(direction) ?: direction.label
    }

    fun getDirection(direction: Direction, lang: SupportedLanguage): String =
        getDirectionPhrase(direction, lang)

    fun getDistancePhrase(bucket: DistanceBucket, lang: SupportedLanguage): String {
        return DISTANCE_MAP[lang]?.get(bucket) ?: bucket.label
    }

    fun getDistance(bucket: DistanceBucket, lang: SupportedLanguage): String =
        getDistancePhrase(bucket, lang)

    fun getObjectPhrase(label: String, lang: SupportedLanguage): String {
        val normalized = label.lowercase().trim()
        return OBJECT_MAP[lang]?.get(normalized) ?: label
    }

    fun getObject(label: String, lang: SupportedLanguage): String =
        getObjectPhrase(label, lang)

    fun getSystemMessage(key: String, lang: SupportedLanguage): String {
        return SYSTEM_MESSAGES[lang]?.get(key)
            ?: SYSTEM_MESSAGES[SupportedLanguage.ENGLISH]?.get(key)
            ?: key
    }

    fun formatDetection(
        label: String,
        direction: Direction,
        distance: DistanceBucket,
        isApproaching: Boolean,
        lang: SupportedLanguage
    ): String {
        val obj = getObjectPhrase(label, lang)
        val dir = getDirectionPhrase(direction, lang)
        val dist = getDistancePhrase(distance, lang)

        return if (isApproaching) {
            val app = getSystemMessage("approaching", lang)
            "$obj, $dir, $app"
        } else {
            "$obj, $dir, $dist"
        }
    }
}
