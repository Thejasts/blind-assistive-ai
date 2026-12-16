/**
 * TEVISH — Hands-Free Voice Command Dialogue Assistant
 * Enables visually impaired users to control every aspect of TEVISH hands-free
 * via speech recognition (English, Kannada, Hindi).
 */

class VoiceAssistant {
    constructor(app, audioHaptics) {
        this.app = app;
        this.audioHaptics = audioHaptics;
        this.recognition = null;
        this.isListening = false;
        this.continuousMode = false;
        this.lastCommandTime = 0;

        this.initRecognition();
    }

    initRecognition() {
        const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
        if (!SpeechRecognition) {
            console.warn('[VoiceAssistant] Web Speech Recognition API not supported in this browser.');
            return;
        }

        try {
            this.recognition = new SpeechRecognition();
            this.recognition.continuous = true;
            this.recognition.interimResults = false;
            this.recognition.maxAlternatives = 3;
            this.updateLanguage();

            this.recognition.onstart = () => {
                this.isListening = true;
                this.updateUI(true);
                console.log('[VoiceAssistant] Voice listening active.');
            };

            this.recognition.onresult = (event) => {
                const last = event.results.length - 1;
                const transcript = event.results[last][0].transcript.trim().toLowerCase();
                const confidence = event.results[last][0].confidence;
                console.log(`[VoiceAssistant] Heard: "${transcript}" (confidence: ${confidence.toFixed(2)})`);
                this.handleCommand(transcript);
            };

            this.recognition.onerror = (err) => {
                console.warn('[VoiceAssistant] Speech error:', err.error);
                if (err.error === 'not-allowed') {
                    this.isListening = false;
                    this.updateUI(false);
                }
            };

            this.recognition.onend = () => {
                // Auto-restart if continuous mode is enabled
                if (this.isListening && this.continuousMode) {
                    try {
                        this.recognition.start();
                    } catch (e) {
                        // ignore restart collision
                    }
                } else {
                    this.isListening = false;
                    this.updateUI(false);
                }
            };
        } catch (e) {
            console.error('[VoiceAssistant] Initialization failed:', e);
        }
    }

    updateLanguage() {
        if (!this.recognition) return;
        const lang = this.app ? this.app.currentLanguage : 'en';
        if (lang === 'kn') {
            this.recognition.lang = 'kn-IN';
        } else if (lang === 'hi') {
            this.recognition.lang = 'hi-IN';
        } else {
            this.recognition.lang = 'en-US';
        }
    }

    toggleListening(enable) {
        if (!this.recognition) {
            this.audioHaptics.speak('Voice commands not supported in this browser. Please use Chrome or Edge.', true);
            return;
        }

        const shouldEnable = enable !== undefined ? enable : !this.isListening;

        if (shouldEnable) {
            try {
                this.continuousMode = true;
                this.updateLanguage();
                this.recognition.start();
                this.audioHaptics.speak('Voice assistant active. Speak your command.', true);
            } catch (e) {
                console.warn('[VoiceAssistant] Start error:', e);
            }
        } else {
            this.continuousMode = false;
            this.isListening = false;
            try {
                this.recognition.stop();
            } catch (e) {}
            this.updateUI(false);
            this.audioHaptics.speak('Voice assistant paused.', true);
        }
    }

    handleCommand(text) {
        const now = Date.now();
        if (now - this.lastCommandTime < 1200) return; // Debounce rapid commands
        this.lastCommandTime = now;

        const cmd = text.toLowerCase();

        // 1. Obstacle / Corridor Query ("What is ahead?")
        if (cmd.includes('ahead') || cmd.includes('what is ahead') || cmd.includes('scan') || cmd.includes('look') ||
            cmd.includes('obstacles') || cmd.includes('front') || cmd.includes('ಮುಂದೆ') || cmd.includes('आगे')) {
            this.audioHaptics.speak('Checking path ahead...', true);
            if (this.app) this.app.queryAhead();
            return;
        }

        // 2. Read Text / OCR Mode
        if (cmd.includes('read text') || cmd.includes('read sign') || cmd.includes('read') || cmd.includes('ocr') ||
            cmd.includes('text') || cmd.includes('board') || cmd.includes('ಓದು') || cmd.includes('पढ़ो')) {
            this.audioHaptics.speak('Scanning text and signboards...', true);
            if (this.app) this.app.triggerOcr();
            return;
        }

        // 3. Currency / Banknote Scanner
        if (cmd.includes('currency') || cmd.includes('note') || cmd.includes('money') || cmd.includes('rupee') ||
            cmd.includes('dollar') || cmd.includes('cash') || cmd.includes('ನೋಟು') || cmd.includes('पैसे') || cmd.includes('रुपये')) {
            this.audioHaptics.speak('Opening banknote currency scanner...', true);
            if (this.app && this.app.currencyClassifier) {
                this.app.currencyClassifier.scanNoteViaText(this.app.video);
            }
            return;
        }

        // 4. Medicine & Barcode Scanner
        if (cmd.includes('medicine') || cmd.includes('barcode') || cmd.includes('tablet') || cmd.includes('pill') ||
            cmd.includes('qr') || cmd.includes('drug') || cmd.includes('ಔಷಧ') || cmd.includes('दवाई')) {
            this.audioHaptics.speak('Opening medicine and barcode scanner...', true);
            if (this.app && this.app.medicineScanner) {
                this.app.medicineScanner.openScanner();
            }
            return;
        }

        // 5. Target Finder ("Find bottle", "Find chair", etc.)
        if (cmd.startsWith('find') || cmd.includes('where is') || cmd.includes('locate') || cmd.includes('search for') ||
            cmd.includes('ಹುಡುಕು') || cmd.includes('ढूंढो')) {
            let target = '';
            const words = ['bottle', 'chair', 'person', 'cup', 'phone', 'laptop', 'cell phone', 'table', 'backpack', 'book', 'bed', 'sofa', 'keys'];
            for (const w of words) {
                if (cmd.includes(w)) {
                    target = w;
                    break;
                }
            }

            if (!target) {
                // Extract whatever follows "find" or "where is"
                const parts = cmd.replace('where is', '').replace('find', '').replace('locate', '').replace('search for', '').trim();
                target = parts.split(' ')[0];
            }

            if (target && this.app) {
                this.audioHaptics.speak(`Searching for ${target}. Haptic beeps will guide you.`, true);
                this.app.setFindTarget(target);
            } else {
                this.audioHaptics.speak('What object would you like me to find? Say find bottle, find chair, or find person.', true);
            }
            return;
        }

        // 6. Color Identifier
        if (cmd.includes('color') || cmd.includes('colour') || cmd.includes('what color') || cmd.includes('ಬಣ್ಣ') || cmd.includes('रंग')) {
            if (this.app) this.app.identifyCenterColor();
            return;
        }

        // 7. Light & Glare Detector
        if (cmd.includes('light') || cmd.includes('glare') || cmd.includes('brightness') || cmd.includes('dark') ||
            cmd.includes('room light') || cmd.includes('ಬೆಳಕು') || cmd.includes('रोशनी')) {
            if (this.app) this.app.checkLightAndGlare();
            return;
        }

        // 8. Ground Drop / Depth / Stairs Analyzer
        if (cmd.includes('depth') || cmd.includes('stairs') || cmd.includes('curb') || cmd.includes('step') ||
            cmd.includes('ground') || cmd.includes('pothole') || cmd.includes('ಮೆಟ್ಟಿಲು') || cmd.includes('सीढ़ी')) {
            this.audioHaptics.speak('Analyzing ground elevation and stairs...', true);
            if (this.app && this.app.depthAnalyzer) {
                this.app.depthAnalyzer.toggleHeatmap();
            }
            return;
        }

        // 9. Pedestrian Route Navigation
        if (cmd.includes('route') || cmd.includes('navigation') || cmd.includes('map') || cmd.includes('directions') ||
            cmd.includes('walk to') || cmd.includes('ದಾರಿ') || cmd.includes('रास्ता')) {
            const navModal = document.getElementById('nav-modal');
            if (navModal && this.app) {
                const isHidden = navModal.classList.contains('hidden');
                if (isHidden) {
                    this.audioHaptics.speak('Opening pedestrian street route map.', true);
                    this.app.openNavigationModal();
                } else {
                    this.audioHaptics.speak('Closing route map.', true);
                    this.app.closeNavigationModal();
                }
            }
            return;
        }

        // 10. Caregiver Remote Mode
        if (cmd.includes('caregiver') || cmd.includes('family') || cmd.includes('remote') || cmd.includes('call volunteer')) {
            this.audioHaptics.speak('Opening caregiver tele-assistance portal.', true);
            if (this.app && this.app.caregiverPortal) {
                this.app.caregiverPortal.toggleModal();
            }
            return;
        }

        // 11. Emergency SOS
        if (cmd.includes('emergency') || cmd.includes('sos') || cmd.includes('help me') || cmd.includes('save me') || cmd.includes('danger')) {
            if (this.app) this.app.initiateSos();
            return;
        }

        // 12. Toggle Vision / Camera
        if (cmd.includes('pause') || cmd.includes('stop vision') || cmd.includes('sleep') || cmd.includes('mute')) {
            if (this.app && this.app.isVisionActive) this.app.toggleVision();
            return;
        }
        if (cmd.includes('resume') || cmd.includes('start vision') || cmd.includes('wake up') || cmd.includes('continue')) {
            if (this.app && !this.app.isVisionActive) this.app.toggleVision();
            return;
        }

        // 13. Switch Spoken Language
        if (cmd.includes('english') || cmd.includes('switch to english')) {
            if (this.app) this.app.setLanguage('en');
            this.audioHaptics.speak('Language set to English.', true);
            this.updateLanguage();
            return;
        }
        if (cmd.includes('kannada') || cmd.includes('ಕನ್ನಡ')) {
            if (this.app) this.app.setLanguage('kn');
            this.audioHaptics.speak('ಭಾಷೆಯನ್ನು ಕನ್ನಡಕ್ಕೆ ಹೊಂದಿಸಲಾಗಿದೆ.', true);
            this.updateLanguage();
            return;
        }
        if (cmd.includes('hindi') || cmd.includes('हिन्दी')) {
            if (this.app) this.app.setLanguage('hi');
            this.audioHaptics.speak('भाषा हिन्दी में बदल दी गई है।', true);
            this.updateLanguage();
            return;
        }

        // Unrecognized command
        this.audioHaptics.speak(`Command heard: ${text}. Say "what is ahead", "read text", "scan note", "medicine", or "find bottle".`, true);
    }

    updateUI(active) {
        const btn = document.getElementById('btn-voice-assistant');
        const badge = document.getElementById('voice-status-badge');
        if (btn) {
            btn.classList.toggle('active-mic', active);
            btn.setAttribute('aria-pressed', active ? 'true' : 'false');
        }
        if (badge) {
            badge.classList.toggle('hidden', !active);
            badge.textContent = active ? '🎤 Voice Listening...' : '';
        }
    }
}

if (typeof window !== 'undefined') {
    window.VoiceAssistant = VoiceAssistant;
}
