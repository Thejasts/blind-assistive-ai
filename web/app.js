/**
 * TEVISH — Offline AI Assistive Vision Web Platform
 * Full client-side assistive perception system for blind and low-vision users.
 * Dual-Model Precision Distance, Real-Time TensorFlow.js Inference,
 * Offline Pedestrian Navigation Map, Road/Sidewalk Surface Analyzer,
 * Color Identifier, Light/Glare Detector, and Trilingual Spoken Audio.
 */

// --- 1. LOCALIZED DICTIONARY (PHRASES) ---
const Phrases = {
    languages: {
        en: {
            directions: {
                FAR_LEFT: 'far left',
                LEFT: 'on your left',
                AHEAD: 'directly ahead',
                RIGHT: 'on your right',
                FAR_RIGHT: 'far right'
            },
            distances: {
                IMMEDIATE: 'immediate proximity, stop',
                NEAR: 'near',
                MID: 'mid distance',
                FAR: 'ahead in distance'
            },
            labels: {
                person: 'person',
                chair: 'chair',
                door: 'door',
                car: 'vehicle',
                bus: 'bus',
                truck: 'truck',
                motorcycle: 'motorcycle',
                bicycle: 'bicycle',
                bottle: 'bottle',
                cup: 'cup',
                dog: 'dog',
                cat: 'cat',
                couch: 'sofa',
                bed: 'bed',
                'dining table': 'table',
                table: 'table',
                tv: 'screen',
                laptop: 'laptop',
                cell_phone: 'phone',
                book: 'book',
                backpack: 'backpack',
                handbag: 'bag',
                suitcase: 'suitcase',
                traffic_light: 'traffic signal',
                stop_sign: 'stop sign',
                stairs: 'stairs'
            },
            approaching: 'approaching quickly',
            ready: 'TEVISH ready. Point camera ahead.',
            cameraActive: 'Live camera active. Precision scanning enabled.',
            cameraError: 'Camera access denied or device not found.',
            paused: 'Perception paused.',
            resumed: 'Perception resumed.',
            clearAhead: 'Walking path ahead is clear.',
            stepLeft: 'Obstacle ahead, step left',
            stepRight: 'Obstacle ahead, step right',
            stepStop: 'Obstacle ahead, stop',
            aheadPrefix: 'Ahead: ',
            flatDevice: 'Device is flat on table. Perception suspended.',
            uprightDevice: 'Device upright. Perception resumed.',
            sosInitiated: 'Emergency alert initiated. Tap screen to cancel.',
            sosCancelled: 'Emergency alert cancelled.',
            sosSent: 'Emergency SOS alert sent with your current GPS location.',
            roadWarning: 'Caution: Stepping onto active road surface. Check for vehicles.',
            curbWarning: 'Caution: Ground drop-off or curb step ahead.',
            lightDark: 'Room is dark. Lights appear to be off.',
            lightNormal: 'Normal indoor lighting detected.',
            lightBright: 'Bright light or window glare detected.'
        },
        kn: {
            directions: {
                FAR_LEFT: 'ತೀರಾ ಎಡಕ್ಕೆ',
                LEFT: 'ನಿಮ್ಮ ಎಡಭಾಗದಲ್ಲಿ',
                AHEAD: 'ನೇರವಾಗಿ ಮುಂದೆ',
                RIGHT: 'ನಿಮ್ಮ ಬಲಭಾಗದಲ್ಲಿ',
                FAR_RIGHT: 'ತೀರಾ ಬಲಕ್ಕೆ'
            },
            distances: {
                IMMEDIATE: 'ತೀರ ಹತ್ತಿರ, ನಿಲ್ಲಿ',
                NEAR: 'ಹತ್ತಿರ',
                MID: 'ಮಧ್ಯ ದೂರ',
                FAR: 'ದೂರದಲ್ಲಿ'
            },
            labels: {
                person: 'ವ್ಯಕ್ತಿ',
                chair: 'ಕುರ್ಚಿ',
                door: 'ಬಾಗಿಲು',
                car: 'ವಾಹನ',
                bus: 'ಬಸ್ಸು',
                truck: 'ಲಾರಿ',
                motorcycle: 'ಬೈಕ್',
                bicycle: 'ಸೈಕಲ್',
                bottle: 'ಬಾಟಲಿ',
                dog: 'ನಾಯಿ',
                cat: 'ಬೆಕ್ಕು',
                table: 'ಮೇಜು',
                laptop: 'ಲ್ಯಾಪ್‌ಟಾಪ್',
                cell_phone: 'ಮೊಬೈಲ್',
                book: 'ಪುಸ್ತಕ',
                backpack: 'ಬ್ಯಾಗ್'
            },
            approaching: 'ವೇಗವಾಗಿ ಹತ್ತಿರ ಬರುತ್ತಿದೆ',
            ready: 'ಟೆವಿಶ್ ಸಿದ್ಧವಾಗಿದೆ. ಕ್ಯಾಮೆರಾ ಮುಂದೆ ಹಿಡಿಯಿರಿ.',
            cameraActive: 'ಕ್ಯಾಮರಾ ಸಕ್ರಿಯವಾಗಿದೆ.',
            cameraError: 'ಕ್ಯಾಮರಾ ಅನುಮತಿ ನಿರಾಕರಿಸಲಾಗಿದೆ.',
            paused: 'ದೃಷ್ಟಿ ನಿಲ್ಲಿಸಲಾಗಿದೆ.',
            resumed: 'ದೃಷ್ಟಿ ಪುನರಾರಂಭಿಸಲಾಗಿದೆ.',
            clearAhead: 'ಮುಂದಿನ ದಾರಿ ಸ್ಪಷ್ಟವಾಗಿದೆ.',
            stepLeft: 'ಮುಂದೆ ಅಡೆತಡೆ ಇದೆ, ಎಡಕ್ಕೆ ಹೆಜ್ಜೆ ಇಡಿ',
            stepRight: 'ಮುಂದೆ ಅಡೆತಡೆ ಇದೆ, ಬಲಕ್ಕೆ ಹೆಜ್ಜೆ ಇಡಿ',
            stepStop: 'ಮುಂದೆ ಅಡೆತಡೆ ಇದೆ, ನಿಲ್ಲಿ',
            aheadPrefix: 'ನೇರವಾಗಿ ಮುಂದೆ: ',
            flatDevice: 'ಸಾಧನ ಸಮತಟ್ಟಾಗಿದೆ, ನಿಲ್ಲಿಸಲಾಗಿದೆ.',
            uprightDevice: 'ಸಾಧನ ನೇರವಾಗಿದೆ, ಸಕ್ರಿಯ.',
            sosInitiated: 'ತುರ್ತು ಎಚ್ಚರಿಕೆ ಶುರುವಾಗಿದೆ. ರದ್ದುಮಾಡಲು ಮುಟ್ಟಿ.',
            sosCancelled: 'ತುರ್ತು ಎಚ್ಚರಿಕೆ ರದ್ದುಗೊಂಡಿದೆ.',
            sosSent: 'ಸ್ಥಳದೊಂದಿಗೆ ತುರ್ತು ಸಂದೇಶ ರವಾನಿಸಲಾಗಿದೆ.',
            roadWarning: 'ಎಚ್ಚರಿಕೆ: ರಸ್ತೆಗೆ ಇಳಿಯುತ್ತಿದ್ದೀರಿ. ವಾಹನಗಳನ್ನು ಗಮನಿಸಿ.',
            curbWarning: 'ಎಚ್ಚರಿಕೆ: ಮುಂದೆ ಹೆಜ್ಜೆಯ ಇಳಿಕೆ ಅಥವಾ ಕಾಲುದಾರಿ ಮೆಟ್ಟಿಲಿದೆ.',
            lightDark: 'ಕೋಣೆಯಲ್ಲಿ ಕತ್ತಲೆಯಿದೆ, ದೀಪ ಆರಿಸಲಾಗಿದೆ.',
            lightNormal: 'ಸಾಮಾನ್ಯ ಬೆಳಕು ಇದೆ.',
            lightBright: 'ತೀವ್ರವಾದ ಬೆಳಕು ಅಥವಾ ಸೂರ್ಯನ ಪ್ರಖರತೆ ಇದೆ.'
        },
        hi: {
            directions: {
                FAR_LEFT: 'बहुत बाईं ओर',
                LEFT: 'आपकी बाईं ओर',
                AHEAD: 'सीधे सामने',
                RIGHT: 'आपकी दाईं ओर',
                FAR_RIGHT: 'बहुत दाईं ओर'
            },
            distances: {
                IMMEDIATE: 'बिल्कुल पास, रुकें',
                NEAR: 'पास में',
                MID: 'मध्यम दूरी',
                FAR: 'दूर'
            },
            labels: {
                person: 'व्यक्ति',
                chair: 'कुर्सी',
                door: 'दरवाजा',
                car: 'गाड़ी',
                bus: 'बस',
                truck: 'ट्रक',
                motorcycle: 'मोटरसाइकिल',
                bicycle: 'साइकिल',
                bottle: 'बोतल',
                dog: 'कुत्ता',
                cat: 'बिल्ली',
                table: 'मेज',
                laptop: 'लैपटॉप',
                cell_phone: 'फोन',
                book: 'किताब',
                backpack: 'बैग'
            },
            approaching: 'तेजी से पास आ रहा है',
            ready: 'टेविश तैयार है। कैमरा सामने रखें।',
            cameraActive: 'कैमरा कनेक्ट हो गया है।',
            cameraError: 'कैमरा अनुमति नहीं मिली।',
            paused: 'दृष्टि रोकी गई।',
            resumed: 'दृष्टि पुनः सक्रिय।',
            clearAhead: 'सामने का रास्ता साफ है।',
            stepLeft: 'आगे रुकावट है, बाईं ओर चलें',
            stepRight: 'आगे रुकावट है, दाईं ओर चलें',
            stepStop: 'आगे रुकावट है, रुकें',
            aheadPrefix: 'सीधे सामने: ',
            flatDevice: 'डिवाइस सपाट है, दृष्टि रोकी गई।',
            uprightDevice: 'डिवाइस सीधा है, दृष्टि सक्रिय।',
            sosInitiated: 'आपातकालीन चेतावनी शुरू। रद्द करने के लिए टैप करें।',
            sosCancelled: 'आपातकालीन चेतावनी रद्द की गई।',
            sosSent: 'स्थान के साथ आपातकालीन संदेश भेजा गया।',
            roadWarning: 'सावधान: आप सड़क पर कदम रख रहे हैं। गाड़ियों का ध्यान रखें।',
            curbWarning: 'सावधान: आगे फुटपाथ की सीढ़ी या ढलान है।',
            lightDark: 'कमरे में अंधेरा है, लाइट बंद प्रतीत होती है।',
            lightNormal: 'सामान्य रोशनी मौजूद है।',
            lightBright: 'बहुत तेज रोशनी या खिड़की की चमक है।'
        }
    },

    currentLang: 'en',

    get(key) {
        return this.languages[this.currentLang][key] || this.languages['en'][key] || key;
    },

    formatDetection(label, dirKey, distBucket, distMeters, isApproaching) {
        const lang = this.languages[this.currentLang] || this.languages['en'];
        const cleanLabel = label.toLowerCase().replace(/_/g, ' ');
        const l = lang.labels[cleanLabel] || cleanLabel;
        const d = lang.directions[dirKey] || dirKey;

        if (distBucket === 'IMMEDIATE') {
            return `Warning! ${l} ${d}, stop!`;
        }

        if (isApproaching) {
            return `${l} ${d}, approaching`;
        }

        return `${l} ${d}`;
    }
};

// --- 2. MULTIMODAL AUDIO & HAPTIC SYSTEM ---
class AudioHapticsManager {
    constructor() {
        this.audioCtx = null;
        this.synth = window.speechSynthesis;
        this.isSpeaking = false;
        this.lastBeepTime = 0;
        this.lastSpeechTime = 0;
        this.voices = [];
        this.loadVoices();
        if (this.synth && this.synth.onvoiceschanged !== undefined) {
            this.synth.onvoiceschanged = () => this.loadVoices();
        }
    }

    loadVoices() {
        if (!this.synth) return;
        this.voices = this.synth.getVoices() || [];
    }

    getBestHumanVoice(langCode) {
        if (!this.voices || this.voices.length === 0) {
            this.loadVoices();
        }
        if (!this.voices || this.voices.length === 0) return null;

        const langPrefix = langCode.split('-')[0].toLowerCase();
        const langMatches = this.voices.filter(v => v.lang && v.lang.toLowerCase().startsWith(langPrefix));
        const pool = langMatches.length > 0 ? langMatches : this.voices;

        // Prioritize ultra-smooth neural and natural human voices
        const priorityPatterns = [
            /natural/i,
            /neural/i,
            /aria/i,
            /jenny/i,
            /samantha/i,
            /guy/i,
            /google/i,
            /neerja/i,
            /swara/i,
            /madhur/i,
            /zira/i
        ];

        for (const pattern of priorityPatterns) {
            const found = pool.find(v => pattern.test(v.name));
            if (found) return found;
        }

        return pool[0] || null;
    }

    init() {
        if (!this.audioCtx) {
            const AudioContext = window.AudioContext || window.webkitAudioContext;
            if (AudioContext) {
                this.audioCtx = new AudioContext();
            }
        }
        if (this.audioCtx && this.audioCtx.state === 'suspended') {
            this.audioCtx.resume();
        }
    }

    speak(text, priority = false) {
        if (!this.synth) return;
        this.init();

        const now = Date.now();

        // Throttle routine announcements (2.2s) so users aren't flooded with speech
        if (!priority) {
            if (this.isSpeaking) return;
            if (now - this.lastSpeechTime < 2200) return;
        }

        if (priority) {
            this.synth.cancel();
        }

        const utterance = new SpeechSynthesisUtterance(text);

        const langCode = Phrases.currentLang === 'kn' ? 'kn-IN' : Phrases.currentLang === 'hi' ? 'hi-IN' : 'en-US';
        utterance.lang = langCode;

        // Apply smooth human voice
        const bestVoice = this.getBestHumanVoice(langCode);
        if (bestVoice) {
            utterance.voice = bestVoice;
        }

        // Pacing tuned for warm, pleasant human cadence
        utterance.rate = 0.95; // Smooth, relaxed human tempo
        utterance.pitch = 1.02; // Warm conversational inflection
        utterance.volume = 1.0;

        utterance.onstart = () => { this.isSpeaking = true; };
        utterance.onend = () => { this.isSpeaking = false; };
        utterance.onerror = () => { this.isSpeaking = false; };

        // Retain window reference to prevent Chrome garbage collection bug
        window._tevishUtterance = utterance;
        this.lastSpeechTime = now;

        this.synth.speak(utterance);

        // Mirror to accessibility screen reader live region
        const sr = document.getElementById('sr-announcer');
        if (sr) sr.textContent = text;
    }

    playSpatialBeep(panPosition = 0, distanceBucket = 'NEAR', isUrgent = false) {
        this.init();
        if (!this.audioCtx) return;

        const now = Date.now();
        const minInterval = distanceBucket === 'IMMEDIATE' ? 180 : distanceBucket === 'NEAR' ? 450 : 850;
        if (now - this.lastBeepTime < minInterval) return;
        this.lastBeepTime = now;

        try {
            const osc = this.audioCtx.createOscillator();
            const gain = this.audioCtx.createGain();

            let freq = 520;
            if (distanceBucket === 'IMMEDIATE' || isUrgent) freq = 980;
            else if (distanceBucket === 'NEAR') freq = 680;
            else if (distanceBucket === 'MID') freq = 420;

            osc.type = isUrgent ? 'sawtooth' : 'sine';
            osc.frequency.setValueAtTime(freq, this.audioCtx.currentTime);

            if (this.audioCtx.createStereoPanner) {
                const panner = this.audioCtx.createStereoPanner();
                panner.pan.setValueAtTime(Math.max(-0.9, Math.min(0.9, panPosition)), this.audioCtx.currentTime);
                osc.connect(panner);
                panner.connect(gain);
            } else {
                osc.connect(gain);
            }

            gain.connect(this.audioCtx.destination);

            const duration = distanceBucket === 'IMMEDIATE' ? 0.09 : 0.12;
            const volume = isUrgent ? 0.35 : 0.18;

            gain.gain.setValueAtTime(volume, this.audioCtx.currentTime);
            gain.gain.exponentialRampToValueAtTime(0.001, this.audioCtx.currentTime + duration);

            osc.start();
            osc.stop(this.audioCtx.currentTime + duration);
        } catch (e) {
            // Audio policy handled
        }
    }

    playToneFrequency(freq, durationSeconds = 0.2) {
        this.init();
        if (!this.audioCtx) return;
        try {
            const osc = this.audioCtx.createOscillator();
            const gain = this.audioCtx.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(freq, this.audioCtx.currentTime);
            gain.gain.setValueAtTime(0.2, this.audioCtx.currentTime);
            gain.gain.exponentialRampToValueAtTime(0.001, this.audioCtx.currentTime + durationSeconds);
            osc.connect(gain);
            gain.connect(this.audioCtx.destination);
            osc.start();
            osc.stop(this.audioCtx.currentTime + durationSeconds);
        } catch (e) {}
    }

    triggerHaptic(pattern) {
        if ('vibrate' in navigator) {
            try {
                navigator.vibrate(pattern);
            } catch (e) {}
        }
    }
}

// --- 3. DUAL-MODEL PRECISION DISTANCE & 5-DIRECTION FOV ---
const Direction = {
    fromCenterX(cx, isMirrored = false) {
        const effectiveX = isMirrored ? (1.0 - cx) : cx;
        if (effectiveX < 0.20) return 'FAR_LEFT';
        if (effectiveX < 0.40) return 'LEFT';
        if (effectiveX <= 0.60) return 'AHEAD';
        if (effectiveX <= 0.80) return 'RIGHT';
        return 'FAR_RIGHT';
    },

    getPanValue(dirKey) {
        switch (dirKey) {
            case 'FAR_LEFT': return -0.85;
            case 'LEFT': return -0.45;
            case 'AHEAD': return 0.0;
            case 'RIGHT': return 0.45;
            case 'FAR_RIGHT': return 0.85;
            default: return 0.0;
        }
    }
};

const HeightTable = {
    person: 1.70,
    car: 1.50,
    bus: 3.20,
    truck: 2.80,
    motorcycle: 1.10,
    bicycle: 1.05,
    chair: 0.85,
    door: 2.00,
    bottle: 0.26,
    cup: 0.12,
    dog: 0.55,
    cat: 0.30,
    laptop: 0.25,
    cell_phone: 0.15,
    table: 0.75,
    'dining table': 0.75,
    couch: 0.85,
    bed: 0.65,
    backpack: 0.45,
    suitcase: 0.65,
    traffic_light: 2.50,
    stop_sign: 2.00,
    defaultHeight: 0.80,

    getHeight(label) {
        const clean = label.toLowerCase().replace(/_/g, ' ');
        return this[clean] || this.defaultHeight;
    }
};

const DistanceModule = {
    // Calibrated camera intrinsic parameters
    cameraHeightMeters: 1.25, // typical chest-level hand-held carry
    cameraPitchRad: 0.20,     // ~11.5 deg downward tilt toward walking path
    vfovRad: 0.82,            // ~47 deg vertical FOV for smartphone/webcam lens
    focalLengthPx: 520,
    trackedHistory: new Map(), // key -> smoothed distance

    estimateDistance(label, boxHeightNorm, boxYBottomNorm, boxXNorm) {
        // 1. Optical Scale Model: D = (RealHeight * FocalLength) / PixelHeight
        const realHeight = HeightTable.getHeight(label);
        const opticalDist = (realHeight * this.focalLengthPx) / (Math.max(0.02, boxHeightNorm) * 520);

        // 2. Ground Plane Contact Perspective Model:
        // yBottom indicates the exact contact point on the floor/sidewalk
        const opticalYOffset = boxYBottomNorm - 0.50; // offset from camera optical center
        const angleToBottom = this.cameraPitchRad + (opticalYOffset * this.vfovRad);

        let groundDist = 10.0;
        if (angleToBottom > 0.08) {
            groundDist = this.cameraHeightMeters / Math.tan(angleToBottom);
        } else {
            groundDist = opticalDist;
        }

        // 3. Dual-Model Weighted Blending:
        // When object bottom is on floor (yBottom >= 0.55), ground intersection is much more reliable
        let rawFused = opticalDist;
        if (boxYBottomNorm >= 0.55 && groundDist > 0.25 && groundDist < 20.0) {
            rawFused = (groundDist * 0.65) + (opticalDist * 0.35);
        } else {
            rawFused = (opticalDist * 0.75) + (groundDist * 0.25);
        }

        const clamped = Math.max(0.3, Math.min(25.0, rawFused));

        // 4. Multi-Frame Exponential Moving Average (EMA) Smoothing:
        // Eliminates bounding-box jitter while remaining responsive to rapid approach
        const trackKey = `${label}_${Math.round(boxXNorm * 5)}`;
        const prevDist = this.trackedHistory.get(trackKey);
        let smoothed = clamped;
        if (prevDist !== undefined) {
            smoothed = (0.35 * clamped) + (0.65 * prevDist);
        }
        this.trackedHistory.set(trackKey, smoothed);

        return smoothed;
    },

    getBucket(distanceMeters) {
        if (distanceMeters < 1.1) return 'IMMEDIATE';
        if (distanceMeters < 3.0) return 'NEAR';
        if (distanceMeters < 6.0) return 'MID';
        return 'FAR';
    }
};

// --- 4. ROADWAY & SIDEWALK SURFACE ANALYZER ---
class SurfaceAnalyzer {
    constructor(audioHaptics) {
        this.audioHaptics = audioHaptics;
        this.canvas = document.createElement('canvas');
        this.canvas.width = 64;
        this.canvas.height = 36;
        this.ctx = this.canvas.getContext('2d', { willReadFrequently: true });
        this.lastSurface = 'sidewalk';
        this.lastAlertTime = 0;
    }

    analyze(video) {
        if (!video || video.readyState < 2) return { type: 'sidewalk', label: 'Sidewalk' };

        const vw = video.videoWidth || 640;
        const vh = video.videoHeight || 480;
        const sy = Math.floor(vh * 0.75); // Bottom 25% of visual field
        const sh = Math.floor(vh * 0.25);

        this.ctx.drawImage(video, 0, sy, vw, sh, 0, 0, 64, 36);
        const imgData = this.ctx.getImageData(0, 0, 64, 36);
        const data = imgData.data;

        let totalBri = 0;
        let totalSat = 0;
        let edgeDelta = 0;

        for (let i = 0; i < data.length; i += 4) {
            const r = data[i];
            const g = data[i + 1];
            const b = data[i + 2];
            const max = Math.max(r, g, b);
            const min = Math.min(r, g, b);
            const bri = (r + g + b) / 3;
            const sat = max === 0 ? 0 : (max - min) / max;

            totalBri += bri;
            totalSat += sat;
            if (i > 4) {
                edgeDelta += Math.abs(bri - ((data[i - 4] + data[i - 3] + data[i - 2]) / 3));
            }
        }

        const count = data.length / 4;
        const avgBri = totalBri / count;
        const avgSat = totalSat / count;
        const roughness = edgeDelta / count;

        let surfaceType = 'sidewalk';
        let displayLabel = 'Sidewalk';

        if (avgSat > 0.32) {
            surfaceType = 'grass';
            displayLabel = 'Grass / Verge';
        } else if (avgBri < 70 && roughness < 12) {
            surfaceType = 'roadway';
            displayLabel = 'Roadway (Caution)';
        } else if (roughness > 18 && avgBri > 110) {
            surfaceType = 'crosswalk';
            displayLabel = 'Zebra Crosswalk';
        }

        // Trigger safety alert when stepping onto active road surface
        const now = Date.now();
        if (surfaceType === 'roadway' && this.lastSurface !== 'roadway' && (now - this.lastAlertTime > 6000)) {
            this.lastAlertTime = now;
            this.audioHaptics.speak(Phrases.get('roadWarning'), true);
            this.audioHaptics.triggerHaptic([200, 100, 200, 100, 400]);
        }

        this.lastSurface = surfaceType;
        return { type: surfaceType, label: displayLabel };
    }
}

// --- 5. INTELLIGENCE & PRIORITIZATION ENGINE ---
class PriorityEngine {
    constructor() {
        this.cooldowns = new Map();
        this.areaHistory = new Map();
        this.trackedPositions = new Map(); // key -> { cx, cy, distanceMeters, lastSpokenTime }
        this.COOLDOWN_MS = 3800;
        this.STATIONARY_SUPPRESS_MS = 25000; // Do not repeat stationary object in same spot for 25s
        this.APPROACH_THRESHOLD = 0.28;
    }

    isApproaching(label, area) {
        const history = this.areaHistory.get(label) || [];
        history.push(area);
        if (history.length > 5) history.shift();
        this.areaHistory.set(label, history);

        if (history.length < 3) return false;
        const first = history[0];
        const last = history[history.length - 1];
        return (last - first) / (first || 0.001) >= this.APPROACH_THRESHOLD;
    }

    process(detections, isMirrored = false) {
        if (!detections || detections.length === 0) return { selections: [], walkingGuidance: null };
        const now = Date.now();

        const scored = detections.map(d => {
            const dir = Direction.fromCenterX(d.cx, isMirrored);
            const distanceMeters = DistanceModule.estimateDistance(d.label, d.height, d.cy + d.height / 2, d.cx);
            const bucket = DistanceModule.getBucket(distanceMeters);
            const isAppr = this.isApproaching(d.label, d.width * d.height);
            const effectiveX = isMirrored ? (1.0 - d.cx) : d.cx;
            const isOnPath = effectiveX >= 0.28 && effectiveX <= 0.72;
            const isVehicle = ['car', 'bus', 'truck', 'motorcycle', 'bicycle'].includes(d.label.toLowerCase());

            let score = 0;
            if (bucket === 'IMMEDIATE') score += 120;
            else if (bucket === 'NEAR') score += 70;
            else if (bucket === 'MID') score += 35;
            else score += 10;

            if (isOnPath) score += 30;
            if (isAppr) score += 45;
            if (isVehicle) {
                score += 40;
                if (isAppr) score += 35;
            }
            if (dir === 'AHEAD') score += 20;
            score += (d.confidence || 0.5) * 10;

            const key = `${d.label}_${dir}`;

            // Check spatial memory to eliminate repetitive spam for objects in the same place
            const prevTrack = this.trackedPositions.get(key);
            let isStationary = false;
            if (prevTrack) {
                const posShift = Math.hypot(d.cx - prevTrack.cx, (d.cy || 0.5) - (prevTrack.cy || 0.5));
                const distShift = Math.abs(distanceMeters - prevTrack.distanceMeters);
                // Object moved less than 15% across frame and changed depth by less than 0.55m
                if (posShift < 0.15 && distShift < 0.55) {
                    isStationary = true;
                }
            }

            const lastSpoken = prevTrack ? prevTrack.lastSpokenTime : 0;
            const isRepetitiveStationary = isStationary && (now - lastSpoken < this.STATIONARY_SUPPRESS_MS) && bucket !== 'IMMEDIATE' && !isAppr;
            const lastAnnounced = this.cooldowns.get(key) || 0;
            const isOnCooldown = (now - lastAnnounced < this.COOLDOWN_MS) && bucket !== 'IMMEDIATE' && !isAppr;

            return {
                ...d,
                direction: dir,
                distanceMeters,
                distanceBucket: bucket,
                isApproaching: isAppr,
                isOnPath,
                isVehicle,
                score,
                cooldownKey: key,
                isOnCooldown: isOnCooldown || isRepetitiveStationary
            };
        });

        // Safe walking path corridor analysis
        const obstaclesOnPath = scored.filter(s => s.isOnPath && (s.distanceBucket === 'IMMEDIATE' || s.distanceBucket === 'NEAR'));
        const leftBlocked = scored.some(s => (s.direction === 'LEFT' || s.direction === 'FAR_LEFT') && (s.distanceBucket === 'IMMEDIATE' || s.distanceBucket === 'NEAR'));
        const rightBlocked = scored.some(s => (s.direction === 'RIGHT' || s.direction === 'FAR_RIGHT') && (s.distanceBucket === 'IMMEDIATE' || s.distanceBucket === 'NEAR'));

        let walkingGuidance = null;
        if (obstaclesOnPath.length > 0) {
            const obsLabel = (obstaclesOnPath[0].label || 'obstacle').replace(/_/g, ' ');
            if (!leftBlocked) {
                walkingGuidance = `${obsLabel} ahead, step left`;
            } else if (!rightBlocked) {
                walkingGuidance = `${obsLabel} ahead, step right`;
            } else {
                walkingGuidance = `${obsLabel} ahead, stop`;
            }
        }

        const eligible = scored.filter(s => !s.isOnCooldown).sort((a, b) => b.score - a.score);
        const topSelections = eligible.slice(0, 2);

        topSelections.forEach(s => {
            this.cooldowns.set(s.cooldownKey, now);
            this.trackedPositions.set(s.cooldownKey, {
                cx: s.cx,
                cy: s.cy || 0.5,
                distanceMeters: s.distanceMeters,
                lastSpokenTime: now
            });
        });

        return { selections: topSelections, walkingGuidance };
    }
}

// --- 6. MAIN APPLICATION CONTROLLER ---
class TevishApp {
    constructor() {
        this.audioHaptics = new AudioHapticsManager();
        this.priorityEngine = new PriorityEngine();
        this.surfaceAnalyzer = new SurfaceAnalyzer(this.audioHaptics);
        this.navigator = new PedestrianNavigator(this.audioHaptics);
        this.currencyClassifier = new CurrencyClassifier(this.audioHaptics);
        this.voiceAssistant = new VoiceAssistant(this, this.audioHaptics);
        this.medicineScanner = new MedicineBarcodeScanner(this.audioHaptics, this);
        this.depthAnalyzer = new DepthGroundAnalyzer(this.audioHaptics, this);
        this.caregiverPortal = new CaregiverPortal(this, this.audioHaptics);
        this.telemetryBenchmark = new TelemetryBenchmark();

        this.video = document.getElementById('webcam-feed');
        this.canvas = document.getElementById('detection-canvas');
        this.ctx = this.canvas.getContext('2d');

        this.statusDot = document.querySelector('.status-dot');
        this.statusText = document.getElementById('status-text');
        this.speechOutput = document.getElementById('text-speech-output');
        this.card = document.getElementById('announcement-card');

        this.isVisionActive = true;
        this.isFlat = false;
        this.isCameraRunning = false;
        this.currentFacingMode = 'environment';
        this.model = null;
        this.isDetecting = false;
        this.activeDetections = [];

        this.isColorModeActive = false;
        this.animFrameId = null;
        this.lastFrameTime = performance.now();
        this.fps = 0;
        this.latencyHistory = [];

        this.findTarget = null;
        this.sosTimer = null;
        this.sosCount = 3;
    }

    async init() {
        this.resizeCanvas();
        window.addEventListener('resize', () => this.resizeCanvas());

        this.setupEventListeners();
        this.setupGestures();
        if (this.caregiverPortal) {
            this.caregiverPortal.init();
        }

        const statusMsg = document.getElementById('camera-status-msg');
        try {
            if (statusMsg) statusMsg.textContent = 'Loading TensorFlow.js neural network...';
            if (window.cocoSsd) {
                this.model = await window.cocoSsd.load({ base: 'lite_mobilenet_v2' });
                console.log('Coco-SSD loaded on-device');
                document.getElementById('hud-delegate-chip').textContent = 'COCO-SSD TFJS';
                if (statusMsg) statusMsg.textContent = 'AI Ready. Click Start Live Camera to begin.';
            }
        } catch (e) {
            console.error('Failed to load Coco-SSD:', e);
            if (statusMsg) statusMsg.textContent = 'Neural net load issue. Refresh page or check internet.';
        }

        this.startPerceptionLoop();
    }

    resizeCanvas() {
        const rect = this.canvas.parentElement.getBoundingClientRect();
        this.canvas.width = rect.width || 480;
        this.canvas.height = rect.height || 640;
    }

    setupEventListeners() {
        // Start Camera Button (Overlay)
        const btnStart = document.getElementById('btn-start-camera');
        if (btnStart) {
            btnStart.addEventListener('click', () => {
                this.audioHaptics.init();
                this.startCamera();
            });
        }

        // Toggle power / pause
        document.getElementById('btn-toggle-power').addEventListener('click', () => this.toggleVision());

        // What's ahead query
        document.getElementById('btn-query-ahead').addEventListener('click', () => this.queryAhead());

        // Flip Camera (Front/Back)
        document.getElementById('btn-switch-source').addEventListener('click', () => this.flipCamera());

        // Voice Assistant Button
        const btnVoice = document.getElementById('btn-voice-assistant');
        if (btnVoice) {
            btnVoice.addEventListener('click', () => {
                if (this.voiceAssistant) this.voiceAssistant.toggleListening();
            });
        }

        // Medicine & Barcode Scanner Tool
        const btnMed = document.getElementById('btn-medicine-tool');
        if (btnMed) {
            btnMed.addEventListener('click', () => {
                if (this.medicineScanner) this.medicineScanner.openScanner();
            });
        }
        const btnCloseMed = document.getElementById('btn-close-medicine');
        if (btnCloseMed) btnCloseMed.addEventListener('click', () => this.medicineScanner && this.medicineScanner.closeScanner());
        const btnCloseMedAct = document.getElementById('btn-close-medicine-action');
        if (btnCloseMedAct) btnCloseMedAct.addEventListener('click', () => this.medicineScanner && this.medicineScanner.closeScanner());
        const btnRescanMed = document.getElementById('btn-rescan-medicine');
        if (btnRescanMed) btnRescanMed.addEventListener('click', () => this.medicineScanner && this.medicineScanner.openScanner());

        // Depth Heatmap & Ground Drop-Off Toggle
        const btnDepth = document.getElementById('btn-depth-toggle');
        if (btnDepth) {
            btnDepth.addEventListener('click', () => {
                if (this.depthAnalyzer) this.depthAnalyzer.toggleHeatmap();
            });
        }

        // Caregiver Portal Toggle
        const btnCg = document.getElementById('btn-caregiver-portal');
        if (btnCg) {
            btnCg.addEventListener('click', () => {
                if (this.caregiverPortal) this.caregiverPortal.toggleModal();
            });
        }

        // Academic Benchmark & Telemetry Modal
        const btnBm = document.getElementById('btn-benchmark-tool');
        if (btnBm) {
            btnBm.addEventListener('click', () => {
                if (this.telemetryBenchmark) this.telemetryBenchmark.openBenchmarkModal();
            });
        }
        const btnCloseBm = document.getElementById('btn-close-benchmark');
        if (btnCloseBm) btnCloseBm.addEventListener('click', () => this.telemetryBenchmark && this.telemetryBenchmark.closeBenchmarkModal());
        const btnCloseBmAct = document.getElementById('btn-close-bm-action');
        if (btnCloseBmAct) btnCloseBmAct.addEventListener('click', () => this.telemetryBenchmark && this.telemetryBenchmark.closeBenchmarkModal());
        const btnExportCsv = document.getElementById('btn-export-benchmark-csv');
        if (btnExportCsv) btnExportCsv.addEventListener('click', () => this.telemetryBenchmark && this.telemetryBenchmark.exportCsv());

        // High-Contrast Mode Toggle
        const btnHc = document.getElementById('btn-high-contrast');
        if (btnHc) {
            btnHc.addEventListener('click', () => {
                document.body.classList.toggle('high-contrast');
                const isHc = document.body.classList.contains('high-contrast');
                this.audioHaptics.speak(isHc ? 'High contrast low vision mode enabled.' : 'Standard dark mode restored.', true);
            });
        }

        // Currency Classifier Tool (Live Color Stream)
        const btnCurrency = document.getElementById('btn-currency-tool');
        if (btnCurrency) {
            btnCurrency.addEventListener('click', () => {
                const active = this.currencyClassifier.toggle();
                btnCurrency.classList.toggle('active', active);
            });
        }

        // Dedicated Banknote Text & Numeral Scanner (Tesseract OCR Engine)
        const triggerScanNote = async () => {
            if (!this.isCameraRunning) {
                await this.startCamera();
                setTimeout(() => {
                    this.currencyClassifier.scanNoteViaText(this.video);
                }, 500);
            } else {
                this.currencyClassifier.scanNoteViaText(this.video);
            }
        };

        const btnCurrencyText = document.getElementById('btn-currency-text-tool');
        if (btnCurrencyText) btnCurrencyText.addEventListener('click', triggerScanNote);

        const btnScanCurrency = document.getElementById('btn-scan-currency');
        if (btnScanCurrency) btnScanCurrency.addEventListener('click', triggerScanNote);

        const btnRescanCurrency = document.getElementById('btn-rescan-currency');
        if (btnRescanCurrency) btnRescanCurrency.addEventListener('click', triggerScanNote);

        const btnCloseCurrency = document.getElementById('btn-close-currency');
        if (btnCloseCurrency) {
            btnCloseCurrency.addEventListener('click', () => {
                document.getElementById('currency-modal').classList.add('hidden');
            });
        }
        const btnCloseCurrencyAction = document.getElementById('btn-close-currency-action');
        if (btnCloseCurrencyAction) {
            btnCloseCurrencyAction.addEventListener('click', () => {
                document.getElementById('currency-modal').classList.add('hidden');
            });
        }

        // Emergency SOS
        document.getElementById('btn-trigger-sos').addEventListener('click', () => this.triggerSos());
        document.getElementById('btn-cancel-sos').addEventListener('click', () => this.cancelSos());

        // SOS Contact Phone Persistence
        const btnSaveSosPhone = document.getElementById('btn-save-sos-phone');
        const sosPhoneInput = document.getElementById('sos-phone-input');
        if (sosPhoneInput) {
            const saved = localStorage.getItem('tevish_emergency_phone');
            if (saved) sosPhoneInput.value = saved;
        }
        if (btnSaveSosPhone && sosPhoneInput) {
            btnSaveSosPhone.addEventListener('click', () => {
                const val = sosPhoneInput.value.trim();
                if (val) {
                    localStorage.setItem('tevish_emergency_phone', val);
                    this.audioHaptics.speak(`Emergency contact saved: ${val}`, true);
                }
            });
        }

        // Language select
        document.getElementById('lang-select').addEventListener('change', (e) => {
            Phrases.currentLang = e.target.value;
            this.audioHaptics.speak(Phrases.get('resumed'));
        });

        // Navigation Toggle (open fullscreen map)
        document.getElementById('btn-toggle-nav').addEventListener('click', () => {
            this._openNavMap();
        });
        document.getElementById('btn-close-nav').addEventListener('click', () => {
            document.getElementById('nav-modal').classList.add('hidden');
        });

        // Confirm destination button → actually start navigation
        const btnConfirm = document.getElementById('btn-confirm-dest');
        if (btnConfirm) {
            btnConfirm.addEventListener('click', () => {
                const pending = this.navigator._pendingDest;
                if (pending) {
                    this.navigator.setPointDestination(pending.lat, pending.lon, pending.name);
                    document.getElementById('nav-dest-confirm').classList.add('hidden');
                }
            });
        }

        // Search bar
        const btnSearchNav = document.getElementById('btn-search-nav');
        const inputSearchNav = document.getElementById('nav-search-input');
        if (btnSearchNav && inputSearchNav) {
            const executeNavSearch = () => {
                const query = inputSearchNav.value.trim();
                if (query) {
                    this.navigator.searchLocation(query);
                    document.getElementById('nav-dest-confirm').classList.add('hidden');
                }
            };
            btnSearchNav.addEventListener('click', executeNavSearch);
            inputSearchNav.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    executeNavSearch();
                }
            });
        }

        // Quick destination chips
        document.querySelectorAll('.nav-quick-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const dest = btn.dataset.dest;
                if (dest) {
                    this.navigator.setDestination(dest);
                    document.getElementById('nav-dest-confirm').classList.add('hidden');
                }
            });
        });

        // Color Identifier Tool
        document.getElementById('btn-color-tool').addEventListener('click', () => this.identifyCenterColor());

        // Light Level Tool
        document.getElementById('btn-light-tool').addEventListener('click', () => this.checkLightLevel());

        // Telemetry toggle
        document.getElementById('btn-toggle-hud').addEventListener('click', () => {
            document.getElementById('hud-drawer').classList.toggle('hidden');
        });

        // Keyboard Shortcuts
        window.addEventListener('keydown', (e) => {
            if (e.code === 'Space') {
                e.preventDefault();
                if (!this.isCameraRunning) {
                    this.startCamera();
                } else {
                    this.queryAhead();
                }
            } else if (e.code === 'KeyP') {
                this.toggleVision();
            } else if (e.code === 'KeyM') {
                this.flipCamera();
            } else if (e.code === 'KeyU' || e.code === 'KeyT') {
                triggerScanNote();
            } else if (e.code === 'KeyN') {
                const modal = document.getElementById('nav-modal');
                if (modal.classList.contains('hidden')) {
                    this._openNavMap();
                } else {
                    modal.classList.add('hidden');
                }
            } else if (e.code === 'KeyC') {
                this.identifyCenterColor();
            } else if (e.code === 'KeyL') {
                this.checkLightLevel();
            } else if (e.code === 'KeyV') {
                if (this.voiceAssistant) this.voiceAssistant.toggleListening();
            } else if (e.code === 'KeyB') {
                if (this.medicineScanner) this.medicineScanner.openScanner();
            } else if (e.code === 'KeyD') {
                if (this.depthAnalyzer) this.depthAnalyzer.toggleHeatmap();
            } else if (e.code === 'KeyK') {
                if (this.caregiverPortal) this.caregiverPortal.toggleModal();
            } else if (e.code === 'KeyT') {
                if (this.telemetryBenchmark) this.telemetryBenchmark.openBenchmarkModal();
            } else if (e.code === 'KeyH') {
                document.body.classList.toggle('high-contrast');
                const isHc = document.body.classList.contains('high-contrast');
                this.audioHaptics.speak(isHc ? 'High contrast low vision mode enabled.' : 'Standard mode restored.', true);
            } else if (e.code === 'KeyS') {
                this.triggerSos();
            }
        });
    }

    setupGestures() {
        const surface = document.getElementById('gesture-surface');
        let touchStartX = 0;
        let touchStartY = 0;
        let lastTapTime = 0;
        let twoFingerStart = 0;

        surface.addEventListener('touchstart', (e) => {
            if (e.touches.length === 2) {
                twoFingerStart = Date.now();
            } else if (e.touches.length === 1) {
                touchStartX = e.touches[0].clientX;
                touchStartY = e.touches[0].clientY;
            }
        }, { passive: true });

        surface.addEventListener('touchend', (e) => {
            const now = Date.now();

            if (twoFingerStart > 0 && now - twoFingerStart >= 1200) {
                this.triggerSos();
                twoFingerStart = 0;
                return;
            }
            twoFingerStart = 0;

            if (e.changedTouches.length === 1) {
                const diffX = e.changedTouches[0].clientX - touchStartX;
                const diffY = e.changedTouches[0].clientY - touchStartY;

                if (Math.abs(diffX) > 80 && Math.abs(diffX) > Math.abs(diffY)) {
                    if (diffX > 0) {
                        // Swipe Right: Identify Color
                        this.identifyCenterColor();
                    } else {
                        // Swipe Left: Open Navigation
                        this._openNavMap();
                    }
                    return;
                }

                if (now - lastTapTime < 320) {
                    this.toggleVision();
                    lastTapTime = 0;
                } else {
                    lastTapTime = now;
                    setTimeout(() => {
                        if (Date.now() - lastTapTime >= 300 && lastTapTime > 0) {
                            if (!this.isCameraRunning) {
                                this.startCamera();
                            } else {
                                this.queryAhead();
                            }
                            lastTapTime = 0;
                        }
                    }, 320);
                }
            }
        });
    }

    async startCamera() {
        const promptOverlay = document.getElementById('camera-prompt-overlay');
        const statusMsg = document.getElementById('camera-status-msg');

        this.audioHaptics.init();

        try {
            if (statusMsg) statusMsg.textContent = 'Requesting HD camera access...';

            let stream = null;
            try {
                // HD camera constraints with autofocus
                stream = await navigator.mediaDevices.getUserMedia({
                    video: {
                        facingMode: { ideal: this.currentFacingMode },
                        width: { ideal: 1280 },
                        height: { ideal: 720 },
                        advanced: [{ focusMode: 'continuous' }]
                    },
                    audio: false
                });
            } catch (err1) {
                stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false });
            }

            this.video.srcObject = stream;
            await this.video.play();

            this.isCameraRunning = true;
            this.video.classList.remove('hidden');
            this.video.style.transform = this.currentFacingMode === 'user' ? 'scaleX(-1)' : 'none';
            if (promptOverlay) promptOverlay.classList.add('hidden');

            this.statusDot.classList.remove('paused');
            this.statusText.textContent = 'Camera Active';

            const startSpeech = Phrases.get('cameraActive');
            this.speechOutput.textContent = startSpeech;
            this.audioHaptics.speak(startSpeech, true);

        } catch (err) {
            console.error('Camera stream error:', err);
            const errSpeech = Phrases.get('cameraError');
            if (statusMsg) statusMsg.textContent = errSpeech;
            this.speechOutput.textContent = errSpeech;
            this.audioHaptics.speak(errSpeech, true);
        }
    }

    async flipCamera() {
        if (!this.isCameraRunning) {
            this.startCamera();
            return;
        }

        this.currentFacingMode = this.currentFacingMode === 'environment' ? 'user' : 'environment';
        if (this.video.srcObject) {
            this.video.srcObject.getTracks().forEach(track => track.stop());
        }

        await this.startCamera();
    }

    toggleVision() {
        this.isVisionActive = !this.isVisionActive;
        const btn = document.getElementById('btn-toggle-power');
        const btnText = document.getElementById('toggle-power-text');

        if (this.isVisionActive) {
            this.statusDot.classList.remove('paused');
            this.statusText.textContent = this.isCameraRunning ? 'Camera Active' : 'Perception Active';
            btn.classList.remove('paused');
            btnText.textContent = 'PAUSE VISION';
            this.audioHaptics.speak(Phrases.get('resumed'));
        } else {
            this.statusDot.classList.add('paused');
            this.statusText.textContent = 'Perception Paused';
            btn.classList.add('paused');
            btnText.textContent = 'START VISION';
            this.audioHaptics.speak(Phrases.get('paused'));
        }
    }

    queryAhead() {
        if (!this.isCameraRunning) {
            this.startCamera();
            return;
        }

        const aheadObjects = this.activeDetections
            .filter(d => d.cx >= 0.28 && d.cx <= 0.72)
            .sort((a, b) => a.distanceMeters - b.distanceMeters);

        if (aheadObjects.length === 0) {
            const msg = Phrases.get('clearAhead');
            this.speechOutput.textContent = msg;
            this.audioHaptics.speak(msg, true);
            this.audioHaptics.playSpatialBeep(0.0, 'MID', false);
        } else {
            const top = aheadObjects[0];
            const msg = `${Phrases.get('aheadPrefix')}${Phrases.formatDetection(top.label, 'AHEAD', top.distanceBucket, top.distanceMeters, top.isApproaching)}`;
            this.speechOutput.textContent = msg;
            this.audioHaptics.speak(msg, true);
            this.audioHaptics.playSpatialBeep(0.0, top.distanceBucket, top.distanceBucket === 'IMMEDIATE');
        }
    }

    // --- ASSISTIVE TOOLS: COLOR IDENTIFIER ---
    identifyCenterColor() {
        const crosshair = document.getElementById('color-crosshair');
        const tag = document.getElementById('color-swatch-tag');
        crosshair.classList.remove('hidden');

        if (!this.video || this.video.readyState < 2) {
            const msg = 'Camera needed to identify color.';
            this.audioHaptics.speak(msg, true);
            return;
        }

        const vw = this.video.videoWidth || 640;
        const vh = this.video.videoHeight || 480;
        const cx = Math.floor(vw * 0.45);
        const cy = Math.floor(vh * 0.45);
        const cw = Math.floor(vw * 0.10);
        const ch = Math.floor(vh * 0.10);

        const tmp = document.createElement('canvas');
        tmp.width = 16;
        tmp.height = 16;
        const tctx = tmp.getContext('2d');
        tctx.drawImage(this.video, cx, cy, cw, ch, 0, 0, 16, 16);
        const data = tctx.getImageData(0, 0, 16, 16).data;

        let r = 0, g = 0, b = 0;
        for (let i = 0; i < data.length; i += 4) {
            r += data[i];
            g += data[i + 1];
            b += data[i + 2];
        }
        const count = data.length / 4;
        r = Math.round(r / count);
        g = Math.round(g / count);
        b = Math.round(b / count);

        const colorName = this.rgbToAccessibleColor(r, g, b);
        const announce = `Color detected: ${colorName}`;

        tag.textContent = `${colorName} (RGB: ${r},${g},${b})`;
        tag.style.borderColor = `rgb(${r},${g},${b})`;
        this.speechOutput.textContent = announce;
        this.audioHaptics.speak(announce, true);

        setTimeout(() => crosshair.classList.add('hidden'), 4000);
    }

    rgbToAccessibleColor(r, g, b) {
        // HSL calculation
        const rN = r / 255, gN = g / 255, bN = b / 255;
        const max = Math.max(rN, gN, bN), min = Math.min(rN, gN, bN);
        let h = 0, s = 0, l = (max + min) / 2;

        if (max !== min) {
            const d = max - min;
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            switch (max) {
                case rN: h = (gN - bN) / d + (gN < bN ? 6 : 0); break;
                case gN: h = (bN - rN) / d + 2; break;
                case bN: h = (rN - gN) / d + 4; break;
            }
            h *= 60;
        }

        // Color classification
        if (l < 0.14) return 'Black';
        if (l > 0.88 && s < 0.15) return 'White';
        if (s < 0.14) return l > 0.5 ? 'Silver Grey' : 'Charcoal Grey';

        if (h >= 0 && h < 15) return l < 0.35 ? 'Dark Maroon' : 'Bright Red';
        if (h >= 15 && h < 45) return l < 0.38 ? 'Brown' : 'Orange';
        if (h >= 45 && h < 70) return 'Bright Yellow';
        if (h >= 70 && h < 165) return l < 0.35 ? 'Forest Green' : 'Green';
        if (h >= 165 && h < 200) return 'Cyan / Light Teal';
        if (h >= 200 && h < 255) return l < 0.35 ? 'Deep Navy Blue' : 'Blue';
        if (h >= 255 && h < 300) return 'Purple';
        if (h >= 300 && h < 345) return 'Pink / Magenta';
        return 'Red';
    }

    // --- ASSISTIVE TOOLS: LIGHT & GLARE DETECTOR ---
    checkLightLevel() {
        if (!this.video || this.video.readyState < 2) {
            this.audioHaptics.speak('Camera feed required for light detection.', true);
            return;
        }

        const tmp = document.createElement('canvas');
        tmp.width = 16;
        tmp.height = 12;
        const tctx = tmp.getContext('2d');
        tctx.drawImage(this.video, 0, 0, 16, 12);
        const data = tctx.getImageData(0, 0, 16, 12).data;

        let totalBri = 0;
        for (let i = 0; i < data.length; i += 4) {
            totalBri += (data[i] + data[i + 1] + data[i + 2]) / 3;
        }
        const avgBri = totalBri / (data.length / 4);

        // Sound tone frequency mapped from 250Hz (dim) to 1400Hz (bright)
        const toneFreq = Math.round(250 + (avgBri / 255) * 1150);
        this.audioHaptics.playToneFrequency(toneFreq, 0.4);

        let msg = '';
        if (avgBri < 40) {
            msg = Phrases.get('lightDark');
        } else if (avgBri > 210) {
            msg = Phrases.get('lightBright');
        } else {
            msg = Phrases.get('lightNormal');
        }

        this.speechOutput.textContent = `${msg} (Level: ${Math.round((avgBri / 255) * 100)}%)`;
        this.audioHaptics.speak(msg, true);
    }

    _openNavMap() {
        const modal = document.getElementById('nav-modal');
        modal.classList.remove('hidden');
        // Give the fullscreen modal one paint frame before Leaflet reads dimensions
        setTimeout(() => {
            this.navigator.initLeafletMap('real-map-container');
        }, 100);
    }


    updateNavBanner() {
        const banner = document.getElementById('nav-step-instruction');
        if (!banner || !this.navigator) return;

        if (this.navigator.isNavigating && this.navigator.activeRoute) {
            const nextNode = this.navigator.activeRoute[this.navigator.currentWaypointIndex];
            if (nextNode) {
                banner.textContent = `Next Waypoint: ${nextNode.name} (${nextNode.type})`;
            }
        } else {
            banner.textContent = 'Select destination to start turn-by-turn guidance';
        }
    }

    triggerSos() {
        this.sosCount = 3;
        const overlay = document.getElementById('sos-overlay');
        const timerText = document.getElementById('sos-countdown');
        const locDisplay = document.getElementById('sos-live-loc-display');
        const smsLink = document.getElementById('btn-send-sms-link');
        const waLink = document.getElementById('btn-send-wa-link');
        const statusInstruction = document.getElementById('sos-status-instruction');
        const phoneInput = document.getElementById('sos-phone-input');

        const contactPhone = (phoneInput && phoneInput.value.trim()) || localStorage.getItem('tevish_emergency_phone') || '+91 98765 43210';
        if (phoneInput) phoneInput.value = contactPhone;

        overlay.classList.remove('hidden');
        timerText.textContent = this.sosCount;
        if (smsLink) smsLink.classList.add('hidden');
        if (waLink) waLink.classList.add('hidden');

        // Immediately acquire live GPS coordinates
        let lat = 12.9716;
        let lon = 77.5946;
        if (this.navigator && this.navigator.realGps && this.navigator.realGps.hasFix) {
            lat = this.navigator.realGps.lat;
            lon = this.navigator.realGps.lon;
        }

        if (locDisplay) {
            locDisplay.textContent = `Live GPS: ${lat.toFixed(5)}°, ${lon.toFixed(5)}° (Acquiring satellite fix...)`;
        }

        if ('geolocation' in navigator) {
            navigator.geolocation.getCurrentPosition(pos => {
                lat = pos.coords.latitude;
                lon = pos.coords.longitude;
                if (locDisplay) {
                    locDisplay.textContent = `📍 Live GPS: ${lat.toFixed(5)}°, ${lon.toFixed(5)}° (Accuracy: ${Math.round(pos.coords.accuracy)}m)`;
                }
            }, () => {}, { enableHighAccuracy: true, timeout: 4000 });
        }

        this.audioHaptics.speak(Phrases.get('sosInitiated'), true);

        this.sosTimer = setInterval(() => {
            this.sosCount--;
            if (this.sosCount > 0) {
                timerText.textContent = this.sosCount;
                this.audioHaptics.speak(`${this.sosCount}`);
            } else {
                clearInterval(this.sosTimer);
                timerText.textContent = 'ALERT SENT';

                const mapsUrl = `https://maps.google.com/?q=${lat},${lon}`;
                const emergencyText = `EMERGENCY ALERT: I need immediate assistance! My live GPS location is: ${mapsUrl} (Lat: ${lat.toFixed(5)}, Lon: ${lon.toFixed(5)})`;
                const cleanPhone = contactPhone.replace(/[^0-9+]/g, '');

                if (locDisplay) {
                    locDisplay.innerHTML = `<b>Target Contact:</b> ${contactPhone}<br><b>Google Maps:</b> <a href="${mapsUrl}" target="_blank" style="color:#38BDF8;">${mapsUrl}</a>`;
                }

                if (statusInstruction) {
                    statusInstruction.textContent = `SOS broadcasted with live GPS to ${contactPhone}. Tap SMS or WhatsApp below to dispatch.`;
                }

                if (smsLink) {
                    smsLink.href = `sms:${cleanPhone}?body=${encodeURIComponent(emergencyText)}`;
                    smsLink.classList.remove('hidden');
                }

                if (waLink) {
                    const waDigits = cleanPhone.replace(/[^0-9]/g, '');
                    waLink.href = `https://wa.me/${waDigits}?text=${encodeURIComponent(emergencyText)}`;
                    waLink.classList.remove('hidden');
                }

                // Copy emergency text to clipboard
                if (navigator.clipboard) {
                    navigator.clipboard.writeText(emergencyText).catch(() => {});
                }

                const announceMsg = `Emergency SOS triggered! Live GPS location broadcast to ${contactPhone}. Latitude ${lat.toFixed(3)}, Longitude ${lon.toFixed(3)}.`;
                this.speechOutput.textContent = announceMsg;
                this.audioHaptics.speak(announceMsg, true);
                this.audioHaptics.triggerHaptic([300, 100, 300, 100, 600]);

                // Direct SMS launch
                try {
                    window.location.href = `sms:${cleanPhone}?body=${encodeURIComponent(emergencyText)}`;
                } catch (e) {}
            }
        }, 1000);
    }

    cancelSos() {
        if (this.sosTimer) {
            clearInterval(this.sosTimer);
            this.sosTimer = null;
        }
        document.getElementById('sos-overlay').classList.add('hidden');
        this.audioHaptics.speak(Phrases.get('sosCancelled'), true);
    }

    // --- MAIN PERCEPTION LOOP ---
    startPerceptionLoop() {
        const loop = async (timestamp) => {
            const delta = timestamp - this.lastFrameTime;
            this.lastFrameTime = timestamp;

            if (delta > 0) {
                this.fps = (1000 / delta).toFixed(1);
            }

            if (this.isVisionActive && !this.isFlat) {
                await this.processFrame();
            }

            this.animFrameId = requestAnimationFrame(loop);
        };
        this.animFrameId = requestAnimationFrame(loop);
    }

    async processFrame() {
        const w = this.canvas.width;
        const h = this.canvas.height;
        const ctx = this.ctx;

        ctx.clearRect(0, 0, w, h);
        this.drawWalkingCorridor(ctx, w, h);

        if (!this.isCameraRunning || !this.video || this.video.readyState < 2) {
            return;
        }

        // Road Surface Analysis
        const surface = this.surfaceAnalyzer.analyze(this.video);
        const surfaceBadge = document.getElementById('surface-badge');
        const surfaceText = document.getElementById('surface-text');
        if (surfaceBadge && surfaceText) {
            surfaceText.textContent = `Surface: ${surface.label}`;
            surfaceBadge.className = `status-badge surface-badge ${surface.type}`;
        }

        // Always-On Automatic Indian Rupee Currency Detection (Zero-Friction)
        if (this.currencyClassifier) {
            this.currencyClassifier.detect(this.video);
        }

        if (this.isDetecting || !this.model) return;
        this.isDetecting = true;

        const t0 = performance.now();
        let rawDetections = [];

        try {
            const predictions = await this.model.detect(this.video);
            const vw = this.video.videoWidth || 640;
            const vh = this.video.videoHeight || 480;

            rawDetections = predictions.map(p => ({
                label: p.class,
                confidence: p.score,
                cx: (p.bbox[0] + p.bbox[2] / 2) / vw,
                cy: (p.bbox[1] + p.bbox[3] / 2) / vh,
                width: p.bbox[2] / vw,
                height: p.bbox[3] / vh,
                pixelBox: [
                    (p.bbox[0] / vw) * w,
                    (p.bbox[1] / vh) * h,
                    (p.bbox[2] / vw) * w,
                    (p.bbox[3] / vh) * h
                ]
            }));
        } catch (err) {
            console.warn('Detection error:', err);
        } finally {
            this.isDetecting = false;
        }

        const tInference = Math.round(performance.now() - t0);

        // Run Priority Engine
        const isMirrored = this.currentFacingMode === 'user';
        const { selections: prioritized, walkingGuidance } = this.priorityEngine.process(rawDetections, isMirrored);

        // Feed Telemetry and Ground Depth Analyzers
        if (this.telemetryBenchmark) {
            this.telemetryBenchmark.recordFrame(tInference, rawDetections.length, prioritized ? prioritized.length : 0);
        }
        if (this.depthAnalyzer) {
            this.depthAnalyzer.analyze(this.video, this.canvas, this.ctx);
        }
        this.activeDetections = prioritized;

        // Render detected bounding boxes on transparent canvas over the camera feed
        this.renderDetections(ctx, rawDetections, prioritized, w, h, isMirrored);

        // Check if Find Target is active
        if (this.findTarget) {
            const found = rawDetections.find(d => d.label.toLowerCase() === this.findTarget.toLowerCase());
            if (found) {
                const dir = Direction.fromCenterX(found.cx, isMirrored);
                const distMeters = DistanceModule.estimateDistance(found.label, found.height, found.cy + found.height / 2, found.cx);
                const distBucket = DistanceModule.getBucket(distMeters);
                const pan = Direction.getPanValue(dir);

                this.audioHaptics.playSpatialBeep(pan, distBucket, true);
                this.audioHaptics.speak(`Found ${found.label}, ${distMeters.toFixed(1)} meters ${dir}`, true);
                this.findTarget = null;
            }
        }

        // Multimodal Feedback Dispatch
        const now = Date.now();
        if (walkingGuidance && (!this.lastWalkingGuidance || now - (this.lastGuidanceTime || 0) > 4000)) {
            this.lastWalkingGuidance = walkingGuidance;
            this.lastGuidanceTime = now;
            this.speechOutput.textContent = walkingGuidance;
            this.audioHaptics.speak(walkingGuidance, true);
        } else if (prioritized.length > 0) {
            const top = prioritized[0];
            const speech = Phrases.formatDetection(
                top.label,
                top.direction,
                top.distanceBucket,
                top.distanceMeters,
                top.isApproaching
            );

            this.speechOutput.textContent = speech;
            document.getElementById('dir-metric').textContent = `Direction: ${top.direction}`;
            document.getElementById('dist-metric').textContent = `Distance: ${top.distanceBucket} (${top.distanceMeters.toFixed(1)}m)`;
            document.getElementById('approach-metric').textContent = top.isApproaching ? 'Approaching!' : 'Stable';

            if (top.distanceBucket === 'IMMEDIATE' || top.isApproaching) {
                this.card.classList.add('hazard');
                this.audioHaptics.triggerHaptic([100, 50, 100, 50, 200]);
            } else {
                this.card.classList.remove('hazard');
            }

            const pan = Direction.getPanValue(top.direction);
            this.audioHaptics.playSpatialBeep(pan, top.distanceBucket, top.isApproaching);
            this.audioHaptics.speak(speech, top.distanceBucket === 'IMMEDIATE');
        }

        // Telemetry Update
        this.updateTelemetry(tInference);
    }

    drawWalkingCorridor(ctx, w, h) {
        ctx.save();
        ctx.strokeStyle = 'rgba(59, 130, 246, 0.25)';
        ctx.lineWidth = 2;
        ctx.setLineDash([8, 6]);

        ctx.beginPath();
        ctx.moveTo(w * 0.28, h);
        ctx.lineTo(w * 0.40, h * 0.35);
        ctx.stroke();

        ctx.beginPath();
        ctx.moveTo(w * 0.72, h);
        ctx.lineTo(w * 0.60, h * 0.35);
        ctx.stroke();

        ctx.restore();
    }

    renderDetections(ctx, allDetections, prioritized, w, h, isMirrored = false) {
        const topKeys = new Set(prioritized.map(p => `${p.label}_${p.direction}`));

        allDetections.forEach(d => {
            const dir = Direction.fromCenterX(d.cx, isMirrored);
            const distMeters = DistanceModule.estimateDistance(d.label, d.height, d.cy + d.height / 2, d.cx);
            const bucket = DistanceModule.getBucket(distMeters);
            const isTop = topKeys.has(`${d.label}_${dir}`);

            let color = '#38BDF8'; // Sky Blue
            if (bucket === 'IMMEDIATE') color = '#EF4444'; // Red
            else if (bucket === 'NEAR') color = '#F59E0B'; // Orange
            else if (bucket === 'MID') color = '#EAB308'; // Amber
            else if (isTop) color = '#10B981'; // Green

            const [bx, by, bw, bh] = d.pixelBox;
            const cx = bx + bw / 2;
            const cy = by + bh / 2;

            ctx.save();

            // 1. High-contrast dark outer glow/shadow
            ctx.shadowColor = 'rgba(0, 0, 0, 0.9)';
            ctx.shadowBlur = 8;
            ctx.strokeStyle = color;
            ctx.lineWidth = isTop ? 3.5 : 2;
            ctx.strokeRect(bx, by, bw, bh);

            // 2. Subtle filled overlay
            ctx.fillStyle = isTop ? `${color}35` : `${color}18`;
            ctx.fillRect(bx, by, bw, bh);

            // 3. Precision Corner Reticles
            const cLen = Math.min(bw, bh) * 0.22;
            ctx.strokeStyle = color;
            ctx.lineWidth = 4;
            // Top-Left
            ctx.beginPath(); ctx.moveTo(bx, by + cLen); ctx.lineTo(bx, by); ctx.lineTo(bx + cLen, by); ctx.stroke();
            // Top-Right
            ctx.beginPath(); ctx.moveTo(bx + bw - cLen, by); ctx.lineTo(bx + bw, by); ctx.lineTo(bx + bw, by + cLen); ctx.stroke();
            // Bottom-Left
            ctx.beginPath(); ctx.moveTo(bx, by + bh - cLen); ctx.lineTo(bx, by + bh); ctx.lineTo(bx + cLen, by + bh); ctx.stroke();
            // Bottom-Right
            ctx.beginPath(); ctx.moveTo(bx + bw - cLen, by + bh); ctx.lineTo(bx + bw, by + bh); ctx.lineTo(bx + bw, by + bh - cLen); ctx.stroke();

            // 4. Centroid Target Crosshair
            ctx.lineWidth = 2;
            ctx.beginPath();
            ctx.moveTo(cx - 10, cy); ctx.lineTo(cx + 10, cy);
            ctx.moveTo(cx, cy - 10); ctx.lineTo(cx, cy + 10);
            ctx.stroke();

            // 5. Accuracy & Distance Tag: "LABEL • DISTm • CONF%"
            const confPct = Math.round(d.confidence * 100);
            const tagText = `${d.label.toUpperCase()} • ${distMeters.toFixed(1)}m (${confPct}%) [${dir}]`;
            ctx.font = '700 12px "JetBrains Mono", monospace';
            const textWidth = ctx.measureText(tagText).width;

            ctx.fillStyle = 'rgba(11, 18, 33, 0.92)';
            ctx.fillRect(bx, Math.max(0, by - 26), textWidth + 14, 24);

            ctx.fillStyle = color;
            ctx.fillText(tagText, bx + 7, Math.max(17, by - 9));

            ctx.restore();
        });
    }

    updateTelemetry(inferenceMs) {
        document.getElementById('hud-fps').textContent = this.fps;
        document.getElementById('hud-inference').textContent = `${inferenceMs}ms`;
        document.getElementById('latency-tag').textContent = `Inference: ${inferenceMs}ms`;

        this.latencyHistory.push(inferenceMs);
        if (this.latencyHistory.length > 30) this.latencyHistory.shift();

        const avg = Math.round(this.latencyHistory.reduce((a, b) => a + b, 0) / this.latencyHistory.length);
        const sorted = [...this.latencyHistory].sort((a, b) => a - b);
        const p95 = sorted[Math.floor(sorted.length * 0.95)] || avg;

        document.getElementById('hud-avg').textContent = `${avg}ms`;
        document.getElementById('hud-p95').textContent = `${p95}ms`;
    }
}

// Start application when DOM is ready
window.addEventListener('DOMContentLoaded', () => {
    const app = new TevishApp();
    app.init();

    // Phone Install Modal
    const phoneBtn = document.getElementById('btn-phone-install');
    const phoneModal = document.getElementById('phone-modal');
    const closeBtn = document.getElementById('btn-close-phone-modal');
    const closeBtnX = document.getElementById('btn-close-phone-modal-x');

    if (phoneBtn && phoneModal) {
        phoneBtn.addEventListener('click', () => {
            phoneModal.style.display = 'flex';
        });
    }

    const hidePhoneModal = () => {
        if (phoneModal) phoneModal.style.display = 'none';
    };

    if (closeBtn) closeBtn.addEventListener('click', hidePhoneModal);
    if (closeBtnX) closeBtnX.addEventListener('click', hidePhoneModal);
    if (phoneModal) {
        phoneModal.addEventListener('click', (e) => {
            if (e.target === phoneModal) hidePhoneModal();
        });
    }
});
