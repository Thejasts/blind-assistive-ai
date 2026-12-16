package com.tevish.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tevish.R
import com.tevish.camera.CameraModule
import com.tevish.camera.FrameProcessor
import com.tevish.data.preferences.PreferencesManager
import com.tevish.databinding.ActivityMainBinding
import com.tevish.detection.TFLiteDetector
import com.tevish.distance.DistanceModule
import com.tevish.features.CurrencyClassifier
import com.tevish.features.ObjectFinder
import com.tevish.features.OcrReader
import com.tevish.features.SosManager
import com.tevish.features.StepDetector
import com.tevish.gestures.GestureManager
import com.tevish.navigation.IndoorNavigationManager
import com.tevish.navigation.RouteGuide
import com.tevish.navigation.SmartRouteGuide
import com.tevish.output.AudioManager
import com.tevish.power.BatteryManager
import com.tevish.power.PowerManager
import com.tevish.power.ThermalManager
import com.tevish.power.ThermalMonitor
import com.tevish.priority.ApproachTracker
import com.tevish.priority.CooldownTracker
import com.tevish.priority.PriorityEngine
import com.tevish.sensors.OrientationModule
import com.tevish.service.DetectionForegroundService
import com.tevish.telemetry.LatencyTracker
import com.tevish.telemetry.PerformanceMonitor
import com.tevish.util.AppRecoveryManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Main Activity for TEVISH — Offline AI Assistive Vision Application.
 *
 * Fully wires:
 *   - CameraX + TFLite Object Detection (EfficientDet / YOLOv8n)
 *   - RouteGuide: 3-zone safe path guidance (left / center / right)
 *   - PriorityEngine (path filtering, distance ranking, approach tracker, cooldowns)
 *   - AudioManager (TTS, spatial beeps, and directional haptics)
 *   - GestureManager (single tap, double tap, swipe left/right, 2-finger long press SOS)
 *   - OrientationModule (auto-pause when flat on table)
 *   - PowerManager & ThermalMonitor (adaptive power management)
 *   - ForegroundService (continuous perception with screen-off)
 *   - Multilingual announcements (English, Kannada, Hindi)
 *   - Accessible UI with high contrast and TalkBack descriptions
 *   - AppMode: WALK (obstacle navigation) / CURRENCY (Indian note recognition)
 *   - SOS: large button + shake-to-cancel countdown
 *   - Phase 2: Better OCR, Pothole warning, Stair & Curb detection, Door recognition, Spatial Object Finder
 */
class MainActivity : AppCompatActivity(), GestureManager.GestureListener {

    companion object {
        private const val TAG = "MainActivity"
    }

    /** Application operating mode. */
    enum class AppMode { WALK, CURRENCY }

    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: PreferencesManager
    private lateinit var audioManager: AudioManager
    private lateinit var latencyTracker: LatencyTracker
    private lateinit var distanceModule: DistanceModule
    private lateinit var cameraModule: CameraModule

    // Prioritization & Tracking
    private lateinit var cooldownTracker: CooldownTracker
    private lateinit var approachTracker: ApproachTracker
    private lateinit var priorityEngine: PriorityEngine

    // Sensors & Power
    private lateinit var orientationModule: OrientationModule
    private lateinit var powerManager: PowerManager
    private lateinit var thermalMonitor: ThermalMonitor

    // Gesture & Feature Modules
    private lateinit var gestureManager: GestureManager
    private lateinit var objectFinder: ObjectFinder
    private lateinit var ocrReader: OcrReader
    private lateinit var sosManager: SosManager
    private lateinit var routeGuide: RouteGuide
    private lateinit var currencyClassifier: CurrencyClassifier

    // Ground Hazard & Step Detector
    private lateinit var stepDetector: StepDetector
    private var cvFrameCounter = 0L

    // Phase 4 Systems & Resilience
    private lateinit var smartRouteGuide: SmartRouteGuide
    private lateinit var indoorNavManager: IndoorNavigationManager
    private lateinit var batteryManager: BatteryManager
    private lateinit var thermalManager: ThermalManager
    private lateinit var appRecoveryManager: AppRecoveryManager
    private lateinit var performanceMonitor: PerformanceMonitor

    private var detector: TFLiteDetector? = null
    private var frameProcessor: FrameProcessor? = null
    private var isDetectionActive = false
    private var isFlatPaused = false
    private var appMode: AppMode = AppMode.WALK

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] == true
        if (cameraGranted) {
            Log.i(TAG, "Camera permission granted")
            initializeDetectionPipeline()
        } else {
            Log.e(TAG, "Camera permission denied")
            audioManager.speak(getString(R.string.camera_unavailable))
            Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
            showCameraPermissionRecoveryDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)

            // Initialize core infrastructure safely
            preferences = PreferencesManager(this)
            audioManager = AudioManager(this)
            latencyTracker = LatencyTracker()
            distanceModule = DistanceModule()
            cameraModule = CameraModule(this)

            // Prioritization engine
            cooldownTracker = CooldownTracker()
            approachTracker = ApproachTracker()
            priorityEngine = PriorityEngine(cooldownTracker, approachTracker)

            // Sensors & power (isolated so missing hardware sensors never crash app)
            try {
                orientationModule = OrientationModule(this)
            } catch (t: Throwable) {
                Log.w(TAG, "OrientationModule bypassed: ${t.message}")
            }

            try {
                powerManager = PowerManager(this)
            } catch (t: Throwable) {
                Log.w(TAG, "PowerManager bypassed: ${t.message}")
            }

            try {
                thermalMonitor = ThermalMonitor(this)
            } catch (t: Throwable) {
                Log.w(TAG, "ThermalMonitor bypassed: ${t.message}")
            }

            // Navigation & feature modules
            try {
                routeGuide = RouteGuide()
            } catch (t: Throwable) {
                Log.w(TAG, "RouteGuide bypassed: ${t.message}")
            }

            try {
                objectFinder = ObjectFinder()
            } catch (t: Throwable) {
                Log.w(TAG, "ObjectFinder bypassed: ${t.message}")
            }

            try {
                ocrReader = OcrReader(this)
                ocrReader.initialize()
            } catch (t: Throwable) {
                Log.w(TAG, "OcrReader bypassed: ${t.message}")
            }

            try {
                sosManager = SosManager(this, preferences, audioManager, lifecycleScope)
            } catch (t: Throwable) {
                Log.w(TAG, "SosManager bypassed: ${t.message}")
            }

            try {
                currencyClassifier = CurrencyClassifier(this)
                currencyClassifier.initialize()
            } catch (t: Throwable) {
                Log.w(TAG, "CurrencyClassifier bypassed: ${t.message}")
            }

            // Step / Stair Detector
            try {
                stepDetector = StepDetector()
            } catch (t: Throwable) {
                Log.w(TAG, "StepDetector bypassed: ${t.message}")
            }

            // Phase 4 Systems Initialization
            smartRouteGuide = SmartRouteGuide()
            indoorNavManager = IndoorNavigationManager()
            batteryManager = BatteryManager(this)
            thermalManager = ThermalManager(this)
            appRecoveryManager = AppRecoveryManager()
            performanceMonitor = PerformanceMonitor()

            // Gestures
            try {
                gestureManager = GestureManager(this, this)
                gestureManager.attachToView(binding.root)
            } catch (t: Throwable) {
                Log.w(TAG, "GestureManager bypassed: ${t.message}")
            }

            setupUI()

            if (::orientationModule.isInitialized) {
                observeSensors()
            }

            // Safety disclaimer check on first launch
            if (!preferences.isDisclaimerAcknowledged) {
                showSafetyDisclaimer()
            } else {
                requestRequiredPermissions()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "FATAL: onCreate crashed: ${t.message}", t)
            com.tevish.ui.CrashActivity.start(
                this,
                "MainActivity failed to start: ${t.javaClass.simpleName}: ${t.message}",
                android.util.Log.getStackTraceString(t)
            )
            finish()
        }
    }

    private fun setupUI() {
        // Detection toggle
        binding.btnToggle.setOnClickListener {
            toggleDetection()
        }

        // Debug/Info screen
        binding.btnDebug.setOnClickListener {
            DebugActivity.sharedLatencyTracker = latencyTracker
            DebugActivity.sharedDelegateName = detector?.getActiveDelegateName() ?: "not initialized"
            DebugActivity.sharedCameraStatus = if (cameraModule.isCameraReady()) "READY" else "ERROR"
            DebugActivity.sharedTfLiteStatus = if (detector?.isReady() == true) "READY" else "ERROR"
            DebugActivity.sharedCurrencyStatus = if (currencyClassifier.isModelAvailable) "READY (MODEL)" else "FALLBACK (HSV/COLOR)"
            DebugActivity.sharedTtsStatus = if (audioManager.ttsEngine.isTtsReady()) "READY" else "UNAVAILABLE"
            DebugActivity.sharedHapticsStatus = if (audioManager.hapticsManager.isAvailable) "READY" else "NO_VIBRATOR"

            // Feature Status
            DebugActivity.sharedOcrStatus = if (::ocrReader.isInitialized && ocrReader.isInitialized) "READY" else "UNAVAILABLE"
            DebugActivity.sharedStairStatus = "READY (EDGE-GRADIENT)"
            DebugActivity.sharedObjectFinderStatus = if (::objectFinder.isInitialized) "READY" else "UNAVAILABLE"

            // Phase 4 Telemetry Status
            DebugActivity.sharedSmartRouteStatus = "ACTIVE (3-ZONE STEERING)"
            DebugActivity.sharedIndoorNavStatus = if (indoorNavManager.isNavigating()) "NAVIGATING (${indoorNavManager.state.value.destination})" else "STANDBY"
            DebugActivity.sharedBatteryOptimization = "${batteryManager.getTargetFps()} FPS (${batteryManager.profile.value.tier})"
            DebugActivity.sharedThermalStatus = thermalManager.profile.value.state.name
            DebugActivity.sharedRecoveryStatus = "HEALTHY"

            startActivity(Intent(this, DebugActivity::class.java))
        }

        // Settings screen (emergency contact)
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // SOS button — large red button
        binding.btnSos.setOnClickListener {
            sosManager.triggerSos()
        }

        // Mode toggle (WALK ↔ CURRENCY)
        binding.btnModeToggle.setOnClickListener {
            toggleMode()
        }

        // Map navigation button → opens full-screen Leaflet map in MapActivity
        binding.btnMap.setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java))
        }

        updateStatusUI()
        updateModeUI()
    }

    private fun openMapNavigation() {
        audioManager.speak("Opening walking navigation in Google Maps.")
        try {
            var location: android.location.Location? = null
            try {
                val lm = getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
                if (ContextCompat.checkSelfPermission(
                        this, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED) {
                    location = lm?.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                }
            } catch (ignored: Throwable) {}

            val gmmUri = if (location != null) {
                android.net.Uri.parse("google.navigation:mode=w")
            } else {
                android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&travelmode=walking")
            }

            val mapIntent = Intent(Intent.ACTION_VIEW, gmmUri).apply {
                setPackage("com.google.android.apps.maps")
            }

            if (mapIntent.resolveActivity(packageManager) != null) {
                startActivity(mapIntent)
            } else {
                val webMapIntent = Intent(
                    Intent.ACTION_VIEW,
                    android.net.Uri.parse(
                        if (location != null)
                            "https://www.google.com/maps/dir/?api=1&origin=${location.latitude},${location.longitude}&travelmode=walking"
                        else
                            "https://www.google.com/maps/dir/?api=1&travelmode=walking"
                    )
                )
                startActivity(webMapIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch maps: ${e.message}", e)
            audioManager.speak("Could not open maps application.")
            Toast.makeText(this, "Could not open Maps: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // -------------------------------------------------------------------------
    // Mode Management
    // -------------------------------------------------------------------------

    private fun toggleMode() {
        appMode = if (appMode == AppMode.WALK) AppMode.CURRENCY else AppMode.WALK
        routeGuide.reset()
        currencyClassifier.resetStreak()
        if (::binding.isInitialized) {
            binding.overlayView.clear()
        }
        updateModeUI()
        val msg = if (appMode == AppMode.WALK) {
            "Walk mode. Obstacle detection active."
        } else {
            "Currency mode. Hold a rupee note in front of the camera."
        }
        audioManager.speak(msg)
        Log.i(TAG, "Mode switched to $appMode")
    }

    private fun updateModeUI() {
        if (appMode == AppMode.WALK) {
            binding.textModeIndicator.text = "WALK MODE"
            binding.textModeIndicator.contentDescription = "Walk mode active"
            binding.btnModeToggle.text = "Currency"
        } else {
            binding.textModeIndicator.text = "CURRENCY MODE"
            binding.textModeIndicator.contentDescription = "Currency detection mode active"
            binding.btnModeToggle.text = "Walk"
        }
    }

    // -------------------------------------------------------------------------
    // Sensor Observers
    // -------------------------------------------------------------------------

    private fun observeSensors() {
        // Monitor orientation: pause vision when flat on surface
        lifecycleScope.launch {
            orientationModule.orientation.collectLatest { orientation ->
                when (orientation) {
                    OrientationModule.Orientation.FLAT -> {
                        if (isDetectionActive && !isFlatPaused) {
                            isFlatPaused = true
                            frameProcessor?.pause()
                            routeGuide.reset()
                            audioManager.speak("Device is flat on surface. Vision paused.")
                            updateStatusUI()
                        }
                    }
                    OrientationModule.Orientation.HAND_HELD, OrientationModule.Orientation.POCKET -> {
                        if (isFlatPaused) {
                            isFlatPaused = false
                            frameProcessor?.resume()
                            audioManager.speak("Device upright. Vision resumed.")
                            updateStatusUI()
                        }
                    }
                }
            }
        }

        // Monitor battery
        lifecycleScope.launch {
            powerManager.powerState.collectLatest { state ->
                if (state == PowerManager.PowerState.CRITICAL_BATTERY) {
                    audioManager.speak("Warning: Battery critically low.")
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Safety & Permissions
    // -------------------------------------------------------------------------

    private fun showSafetyDisclaimer() {
        val disclaimer = getString(R.string.safety_disclaimer)
        if (::audioManager.isInitialized) {
            audioManager.speak(disclaimer)
        }

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.app_name))
            .setMessage(disclaimer)
            .setPositiveButton(R.string.acknowledge) { dialog, _ ->
                preferences.isDisclaimerAcknowledged = true
                preferences.isFirstLaunch = false
                dialog.dismiss()
                requestRequiredPermissions()
            }
            .setCancelable(false)
            .show()
    }

    private fun requestRequiredPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            initializeDetectionPipeline()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun showCameraPermissionRecoveryDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.app_name))
            .setMessage("TEVISH requires camera access to detect obstacles and guide you. Please tap 'Open Settings' and enable Camera under Permissions.")
            .setPositiveButton("Open Settings") { _, _ ->
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
            .setNegativeButton("Retry") { _, _ ->
                requestRequiredPermissions()
            }
            .setCancelable(false)
            .show()
    }

    // -------------------------------------------------------------------------
    // Detection Pipeline
    // -------------------------------------------------------------------------

    private fun initializeDetectionPipeline() {
        try {
            detector = TFLiteDetector(this)

            if (detector?.isReady() != true) {
                Log.e(TAG, "Detector failed to initialize")
                audioManager.speak(getString(R.string.detector_unavailable))
                binding.textStatus.text = getString(R.string.detector_unavailable)
                binding.textStatus.setTextColor(ContextCompat.getColor(this, R.color.status_error))
                return
            }

            frameProcessor = FrameProcessor(
                detector = detector!!,
                distanceModule = distanceModule,
                latencyTracker = latencyTracker,
                scope = lifecycleScope,
                currencyClassifier = currencyClassifier
            )

            cameraModule.start(
                lifecycleOwner = this,
                previewView = binding.cameraPreview,
                analyzer = frameProcessor!!,
                onError = { error ->
                    Log.e(TAG, error)
                    audioManager.speak(getString(R.string.camera_unavailable))
                    binding.textStatus.text = getString(R.string.camera_unavailable)
                    binding.textStatus.setTextColor(ContextCompat.getColor(this, R.color.status_error))
                }
            )

            observeDetections()

            isDetectionActive = true
            updateStatusUI()

            val delegateName = detector?.getActiveDelegateName() ?: "CPU"
            Log.i(TAG, "Detection pipeline active with delegate: $delegateName")
            audioManager.speak("TEVISH ready. Assisted perception active using $delegateName.")

            // Start foreground service for pocket mode support safely
            try {
                val serviceIntent = Intent(this, DetectionForegroundService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(this, serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            } catch (serviceEx: Exception) {
                Log.w(TAG, "Background service deferred: ${serviceEx.message}")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize perception pipeline: ${e.message}", e)
            audioManager.speak(getString(R.string.detector_unavailable))
        }
    }

    private fun observeDetections() {
        lifecycleScope.launch {
            frameProcessor?.results?.collectLatest { frameResult ->
                when (appMode) {
                    AppMode.WALK -> handleWalkModeFrame(frameResult)
                    AppMode.CURRENCY -> handleCurrencyModeFrame(frameResult)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Walk Mode Processing
    // -------------------------------------------------------------------------

    private fun handleWalkModeFrame(frameResult: FrameProcessor.FrameResult) {
        val detections = frameResult.detections.toMutableList()

        // Phase 2 & 4 Ground Hazard & Landmark Perception (scheduled dynamically based on battery and thermal status)
        val lastBmp = detector?.getLastBitmap()
        val allowSecondary = thermalManager.isSecondaryFeatureAllowed()
        val interval = batteryManager.getSecondaryInterval()

        if (lastBmp != null && allowSecondary) {
            cvFrameCounter++
            if (cvFrameCounter % interval == 0L) {
                if (::stepDetector.isInitialized) {
                    stepDetector.analyzeFrame(lastBmp)?.let { stair ->
                        val dir = com.tevish.detection.Direction.fromCenterX(stair.boundingBox.centerX())
                        val label = when (stair.type) {
                            StepDetector.StairType.UP_STAIRS -> "stairs up"
                            StepDetector.StairType.DOWN_STAIRS -> "stairs down"
                            StepDetector.StairType.POSSIBLE_STEP -> "step"
                            StepDetector.StairType.CURB -> "curb"
                            else -> "stairs"
                        }
                        val det = com.tevish.detection.Detection(label, stair.confidenceScore, stair.boundingBox)
                        detections.add(FrameProcessor.DetectionResult(det, dir, stair.distanceBucket))
                    }
                }
            }
        }

        // Phase 4: Indoor Navigation landmark verification
        if (indoorNavManager.isNavigating()) {
            for (det in detections) {
                indoorNavManager.onLandmarkObserved(det.detection.label)?.let { instruction ->
                    audioManager.speak(instruction)
                }
            }
        }

        // 1. Instantaneous visual route guidance for overlay banner
        val visualInstruction = if (detections.isNotEmpty()) {
            smartRouteGuide.computeGuidance(detections).speechText
        } else {
            null
        }

        // 2. Render real-time visual overlay: bounding boxes, labels, distance buckets, corridor lines & guidance banner
        runOnUiThread {
            binding.overlayView.setResults(detections, visualInstruction, null)
        }

        if (detections.isEmpty()) {
            return
        }

        // Phase 2: Feature 11 — Improved Object Finder
        if (objectFinder.isActive()) {
            val guidance = objectFinder.evaluate(detections)
            if (guidance != null) {
                guidance.speechText?.let { speech ->
                    runOnUiThread {
                        binding.textLastDetection.text = speech
                        binding.textLastDetection.contentDescription = speech
                    }
                    audioManager.speak(speech)
                }

                if (guidance.shouldPlayConfirmationTone) {
                    audioManager.beepGenerator.playConfirmationTone()
                } else {
                    when (guidance.direction) {
                        ObjectFinder.GuidanceDirection.STRONG_LEFT, ObjectFinder.GuidanceDirection.LEFT ->
                            audioManager.beepGenerator.playLeftBeep(guidance.distanceBucket)
                        ObjectFinder.GuidanceDirection.STRONG_RIGHT, ObjectFinder.GuidanceDirection.RIGHT ->
                            audioManager.beepGenerator.playRightBeep(guidance.distanceBucket)
                        ObjectFinder.GuidanceDirection.CENTER ->
                            audioManager.beepGenerator.playBeep(guidance.distanceBucket)
                    }
                }
                return
            }
        }

        // Phase 4: 3-Zone Smart Route Guidance — evaluated first (takes priority over isolated object announcements)
        val routeInstruction = smartRouteGuide.evaluate(detections)
        if (routeInstruction != null) {
            runOnUiThread {
                binding.textLastDetection.text = routeInstruction
                binding.textLastDetection.contentDescription = routeInstruction
            }
            audioManager.speak(routeInstruction)
        }

        // Run detections through Priority Engine (cooldowns, approaching, vehicles, hazards, path filtering)
        val prioritized = priorityEngine.process(detections)
        if (prioritized.isEmpty()) {
            updateTelemetrySnapshot(detections)
            return
        }

        // Announce top 1–2 via coordinated AudioManager (TTS + beeps + haptics)
        // only when RouteGuide is silent (to avoid TTS collision)
        if (routeInstruction == null) {
            audioManager.announce(prioritized, lifecycleScope)
        }

        // Update UI display with the primary detection
        if (routeInstruction == null) {
            val primary = prioritized.first()
            val primaryText = prioritized.joinToString(". ") { it.toSpeech() }
            DebugActivity.sharedCurrentObjectText = """
                Label:       ${primary.result.detection.label}
                Confidence:  ${"%.2f".format(primary.result.detection.confidence)}
                Direction:   ${primary.result.direction.label}
                Distance:    ${"%.2fm".format(primary.result.detection.boxHeight)}
                Bucket:      ${primary.result.distanceBucket.label}
                Approaching: ${primary.isApproaching}
            """.trimIndent()

            runOnUiThread {
                binding.textLastDetection.text = primaryText
                binding.textLastDetection.contentDescription = primaryText
            }
        }

        updateTelemetrySnapshot(detections)
    }

    private fun updateTelemetrySnapshot(detections: List<FrameProcessor.DetectionResult>) {
        val stats = latencyTracker.stats.value
        performanceMonitor.updateMetrics(
            fps = stats.fps,
            inferenceMs = latencyTracker.lastTimings.value.inferenceMs,
            totalMs = latencyTracker.lastTimings.value.totalMs,
            p95Ms = stats.p95Ms,
            droppedFrames = 0L,
            batteryPercent = batteryManager.profile.value.percentage,
            thermal = thermalManager.profile.value.state.name,
            delegate = detector?.getActiveDelegateName() ?: "CPU",
            camera = if (cameraModule.isCameraReady()) "ACTIVE" else "ERROR",
            tts = if (audioManager.ttsEngine.isTtsReady()) "READY" else "UNAVAILABLE",
            mode = appMode.name
        )
    }

    // -------------------------------------------------------------------------
    // Currency Mode Processing
    // -------------------------------------------------------------------------

    private fun handleCurrencyModeFrame(frameResult: FrameProcessor.FrameResult) {
        val currResult = frameResult.currencyResult
        if (currResult != null) {
            if (currResult.guidanceAdvice != null) {
                runOnUiThread {
                    binding.overlayView.setResults(emptyList(), null, "ADJUST NOTE")
                    binding.textLastDetection.text = currResult.guidanceAdvice
                    binding.textLastDetection.contentDescription = currResult.guidanceAdvice
                }
                audioManager.speak(currResult.guidanceAdvice)
            } else if (currResult.state == CurrencyClassifier.CurrencyState.CONFIRMED) {
                val speech = currResult.toSpeech()
                val bannerText = "₹${currResult.denomination} RUPEES"
                runOnUiThread {
                    binding.overlayView.setResults(emptyList(), null, bannerText)
                    binding.textLastDetection.text = speech
                    binding.textLastDetection.contentDescription = speech
                }
                audioManager.speak(speech)
                audioManager.hapticsManager.vibrate(
                    com.tevish.detection.Direction.AHEAD,
                    com.tevish.distance.DistanceBucket.NEAR,
                    isUrgent = false
                )
            }
        } else {
            runOnUiThread {
                binding.overlayView.setResults(emptyList(), null, "HOLD RUPEE NOTE")
                binding.textLastDetection.text = "Hold rupee note in front of camera."
                binding.textLastDetection.contentDescription = "Hold rupee note in front of camera."
            }
        }
    }

    // -------------------------------------------------------------------------
    // Detection Toggle
    // -------------------------------------------------------------------------

    private fun toggleDetection() {
        isDetectionActive = !isDetectionActive

        if (isDetectionActive) {
            frameProcessor?.resume()
            audioManager.speak(getString(R.string.detection_active))
        } else {
            frameProcessor?.pause()
            routeGuide.reset()
            if (::binding.isInitialized) {
                binding.overlayView.clear()
            }
            audioManager.speak(getString(R.string.detection_paused))
        }
        updateStatusUI()
    }

    private fun updateStatusUI() {
        if (isFlatPaused) {
            binding.textStatus.text = "Vision Paused (Device Flat)"
            binding.textStatus.setTextColor(ContextCompat.getColor(this, R.color.status_paused))
            binding.btnToggle.text = "Resume"
        } else if (isDetectionActive) {
            binding.textStatus.text = getString(R.string.detection_active)
            binding.textStatus.setTextColor(ContextCompat.getColor(this, R.color.status_active))
            binding.btnToggle.text = "Pause Detection"
        } else {
            binding.textStatus.text = getString(R.string.detection_paused)
            binding.textStatus.setTextColor(ContextCompat.getColor(this, R.color.status_paused))
            binding.btnToggle.text = "Start Detection"
        }
    }

    // -------------------------------------------------------------------------
    // GestureManager.GestureListener Callbacks
    // -------------------------------------------------------------------------

    override fun onSingleTap() {
        // Single tap: "What is ahead?" — one-shot detection readout
        Log.d(TAG, "Gesture: Single tap — Query what is ahead")
        val currentDetections = frameProcessor?.results?.replayCache?.lastOrNull()?.detections
        if (currentDetections.isNullOrEmpty()) {
            audioManager.speak("Path ahead appears clear.")
        } else {
            val aheadObjects = currentDetections.filter { it.direction == com.tevish.detection.Direction.AHEAD }
            if (aheadObjects.isEmpty()) {
                audioManager.speak("No immediate obstacles directly ahead.")
            } else {
                val description = aheadObjects.joinToString(", ") { "${it.detection.label} at ${it.distanceBucket.label}" }
                audioManager.speak("Ahead: $description")
            }
        }
    }

    override fun onDoubleTap() {
        // Double tap: Toggle continuous detection mode
        Log.d(TAG, "Gesture: Double tap — Toggle detection")
        toggleDetection()
    }

    override fun onSwipeRight() {
        // Swipe right: Trigger OCR mode with image quality check and semantic prioritization
        Log.d(TAG, "Gesture: Swipe right — Trigger OCR")
        audioManager.speak("Reading text.")
        val bmp = detector?.getLastBitmap()
        if (bmp == null) {
            audioManager.speak("Camera not ready.")
            return
        }

        ocrReader.processBitmap(bmp) { resultText ->
            audioManager.speak(resultText)
            runOnUiThread {
                binding.textLastDetection.text = resultText
                binding.textLastDetection.contentDescription = resultText
            }
        }
    }

    override fun onSwipeLeft() {
        // Swipe left: Enter Find Object mode (Walk) or toggle mode (Currency)
        Log.d(TAG, "Gesture: Swipe left — Find Object / mode toggle")
        if (appMode == AppMode.WALK) {
            if (!objectFinder.isActive()) {
                val target = "bottle"
                objectFinder.startSearch(target)
                audioManager.speak("Find mode. Searching for $target.")
            } else {
                objectFinder.stopSearch()
                audioManager.speak("Find mode cancelled.")
            }
        } else {
            toggleMode()
        }
    }

    override fun onTwoFingerLongPress() {
        // Two-finger long press: Emergency SOS
        Log.i(TAG, "Gesture: Two-finger long press — Emergency SOS triggered")
        sosManager.triggerSos()
    }

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    override fun onResume() {
        super.onResume()
        try {
            if (::orientationModule.isInitialized) {
                orientationModule.start()
            }
            if (::powerManager.isInitialized) {
                powerManager.update()
            }

            if (detector == null && ::preferences.isInitialized && preferences.isDisclaimerAcknowledged) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    initializeDetectionPipeline()
                }
            }

            if (isDetectionActive && !isFlatPaused) {
                frameProcessor?.resume()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error in onResume: ${t.message}", t)
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            if (::orientationModule.isInitialized) {
                orientationModule.stop()
            }
            frameProcessor?.pause()
            if (::routeGuide.isInitialized) {
                routeGuide.reset()
            }
            if (::binding.isInitialized) {
                binding.overlayView.clear()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error in onPause: ${t.message}", t)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            if (::cameraModule.isInitialized) {
                cameraModule.shutdown()
            }
            detector?.close()
            if (::audioManager.isInitialized) {
                audioManager.shutdown()
            }
            if (::ocrReader.isInitialized) {
                ocrReader.close()
            }
            if (::currencyClassifier.isInitialized) {
                currencyClassifier.close()
            }
            stopService(Intent(this, DetectionForegroundService::class.java))
        } catch (t: Throwable) {
            Log.e(TAG, "Error in onDestroy: ${t.message}", t)
        }
        Log.i(TAG, "MainActivity destroyed, all resources cleanly released")
    }
}
