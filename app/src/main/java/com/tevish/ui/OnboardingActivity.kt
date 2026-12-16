package com.tevish.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.tevish.data.preferences.PreferencesManager

/**
 * Onboarding Activity - shown on first launch.
 *
 * Phase 3 will expand this with:
 *   - Accessibility setup guidance
 *   - Permission explanations
 *   - Feature tour (audio-based)
 *
 * For now, this redirects to MainActivity (disclaimer handled there).
 */
class OnboardingActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = PreferencesManager(this)

        if (prefs.isDisclaimerAcknowledged) {
            // Skip onboarding if already completed
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        // For Phase 1, redirect to MainActivity which handles the disclaimer
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
