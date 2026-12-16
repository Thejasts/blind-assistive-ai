package com.tevish.ui

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tevish.data.preferences.PreferencesManager
import com.tevish.databinding.ActivitySettingsBinding

/**
 * Settings screen for TEVISH.
 *
 * Allows a sighted helper (or the user themselves) to configure:
 *   - Emergency contact phone number (for SOS)
 *   - (Future: language, confidence threshold)
 *
 * Designed for one-time setup: large touch targets, high contrast,
 * content descriptions on every interactive element.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var preferences: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        preferences = PreferencesManager(this)

        setupUI()
        loadCurrentValues()
    }

    private fun setupUI() {
        // Phone number field: numeric keyboard, no autocorrect
        binding.editEmergencyContact.inputType = InputType.TYPE_CLASS_PHONE
        binding.editEmergencyContact.imeOptions = EditorInfo.IME_ACTION_DONE

        // Save button
        binding.btnSaveSettings.setOnClickListener {
            saveSettings()
        }

        // Back button
        binding.btnBackSettings.setOnClickListener {
            finish()
        }

        // Done on keyboard
        binding.editEmergencyContact.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveSettings()
                true
            } else false
        }
    }

    private fun loadCurrentValues() {
        val saved = preferences.emergencyContact
        if (saved.isNotBlank()) {
            binding.editEmergencyContact.setText(saved)
        }
    }

    private fun saveSettings() {
        val number = binding.editEmergencyContact.text?.toString()?.trim() ?: ""
        if (number.isBlank()) {
            Toast.makeText(this, "Please enter an emergency contact number.", Toast.LENGTH_SHORT).show()
            return
        }
        // Basic sanity: at least 7 digits
        val digitsOnly = number.filter { it.isDigit() }
        if (digitsOnly.length < 7) {
            Toast.makeText(this, "Please enter a valid phone number.", Toast.LENGTH_SHORT).show()
            return
        }

        preferences.emergencyContact = number
        Toast.makeText(this, "Emergency contact saved.", Toast.LENGTH_SHORT).show()
        finish()
    }
}
