/**
 * TEVISH — Smart Medicine & Barcode / QR Code Identifier
 * Recognizes pharmaceutical packaging, prescription labels, and groceries
 * using BarcodeDetector API / pattern analysis with offline medical dictionary.
 */

class MedicineBarcodeScanner {
    constructor(audioHaptics, app) {
        this.audioHaptics = audioHaptics;
        this.app = app;
        this.isScanning = false;
        this.canvas = document.createElement('canvas');
        this.ctx = this.canvas.getContext('2d', { willReadFrequently: true });
        this.detector = null;

        this.initDetector();
        this.initKnowledgebase();
    }

    async initDetector() {
        if ('BarcodeDetector' in window) {
            try {
                const formats = await BarcodeDetector.getSupportedFormats();
                this.detector = new BarcodeDetector({
                    formats: formats.filter(f => ['qr_code', 'ean_13', 'ean_8', 'upc_a', 'upc_e', 'code_128', 'code_39', 'data_matrix'].includes(f))
                });
                console.log('[MedicineScanner] BarcodeDetector initialized with formats:', formats);
            } catch (e) {
                console.warn('[MedicineScanner] BarcodeDetector init error:', e);
            }
        } else {
            console.warn('[MedicineScanner] BarcodeDetector API not natively available in browser.');
        }
    }

    initKnowledgebase() {
        // High-precision offline medicine & consumer product registry
        this.db = [
            {
                codes: ['8901030', '8901086', 'CRO001', 'PARA500'],
                keywords: ['paracetamol', 'crocin', 'calpol', 'panadol', '500mg'],
                name: 'Paracetamol 500mg (Crocin / Calpol)',
                type: 'Analgesic & Antipyretic',
                indication: 'Relief of mild to moderate pain, headache, and fever.',
                dosage: 'Adults: 1 tablet every 4 to 6 hours as needed. Do not exceed 4000mg (8 tablets) in 24 hours.',
                warning: 'Caution: Overdose can cause severe liver damage. Avoid alcohol.',
                knSpeech: 'ಪ್ಯಾರಸಿಟಮಾಲ್ 500 ಮಿಲಿಗ್ರಾಂ ಮಾತ್ರೆ. ಜ್ವರ ಮತ್ತು ನೋವು ನಿವಾರಕ.',
                hiSpeech: 'पैरासिटामोल 500 मिलीग्राम। बुखार और बदन दर्द के लिए।'
            },
            {
                codes: ['8901420', 'DOLO650', '8901117'],
                keywords: ['dolo', 'dolo 650', 'dolo-650', '650mg'],
                name: 'Dolo 650 (Paracetamol 650mg)',
                type: 'Fever & Acute Pain Reliever',
                indication: 'High fever, viral fever, severe headache, and body aches.',
                dosage: '1 tablet 3 times daily after food or as prescribed by physician.',
                warning: 'Do not combine with other paracetamol products.',
                knSpeech: 'ಡೋಲೋ 650 ಮಾತ್ರೆ. ತೀವ್ರ ಜ್ವರ ಮತ್ತು ಮೈಕೈ ನೋವಿಗೆ.',
                hiSpeech: 'डोलो 650 टैबलेट। तेज बुखार और दर्द से राहत के लिए।'
            },
            {
                codes: ['AMOX500', '8901148'],
                keywords: ['amoxicillin', 'amox', 'augmentin', 'mox'],
                name: 'Amoxicillin 500mg Capsules',
                type: 'Broad-Spectrum Antibiotic',
                indication: 'Bacterial throat, ear, dental, and chest infections.',
                dosage: 'Take 1 capsule 3 times daily for complete prescribed duration (5-7 days).',
                warning: 'Complete full course even if feeling better. Do not use for viral colds.',
                knSpeech: 'ಅಮಾಕ್ಸಿಸಿಲಿನ್ 500 ಆಂಟಿಬಯೋಟಿಕ್. ವೈದ್ಯರ ಸಲಹೆಯಂತೆ ಸಂಪೂರ್ಣ ಕೋರ್ಸ್ ತೆಗೆದುಕೊಳ್ಳಿ.',
                hiSpeech: 'एमोक्सिसिलिन 500 एंटीबायोटिक। डॉक्टर के निर्देशानुसार पूरा कोर्स लें।'
            },
            {
                codes: ['AZITH500', '8901234'],
                keywords: ['azithromycin', 'azithral', 'azee'],
                name: 'Azithromycin 500mg (Azithral)',
                type: 'Macrolide Antibiotic',
                indication: 'Respiratory tract infections, bronchitis, sinusitis.',
                dosage: 'Usually 1 tablet once daily for 3 to 5 days, 1 hour before or 2 hours after meals.',
                warning: 'May cause stomach upset. Take with plenty of water.',
                knSpeech: 'ಅಜಿತ್ರೊಮೈಸಿನ್ 500 ಆಂಟಿಬಯೋಟಿಕ್ ಮಾತ್ರೆ.',
                hiSpeech: 'एजिथ्रोमाइसिन 500 एंटीबायोटिक। भोजन से पहले या बाद में लें।'
            },
            {
                codes: ['MET500', 'GLYC500'],
                keywords: ['metformin', 'glycomet', 'glucophage', '500'],
                name: 'Metformin Hydrochloride 500mg',
                type: 'Oral Anti-Diabetic Agent',
                indication: 'Management of Type 2 Diabetes to control blood glucose.',
                dosage: '1 tablet with or after meals twice daily as advised by your endocrinologist.',
                warning: 'Take with meals to avoid digestive upset.',
                knSpeech: 'ಮೆಟ್ಫಾರ್ಮಿನ್ 500 ಡಯಾಬಿಟಿಸ್ ಮಾತ್ರೆ. ಊಟದ ಜೊತೆಗೆ ತೆಗೆದುಕೊಳ್ಳಿ.',
                hiSpeech: 'मेटफॉर्मिन 500 शुगर/डायबिटीज की दवा। भोजन के साथ लें।'
            },
            {
                codes: ['PAN40', '8901058'],
                keywords: ['pantoprazole', 'pan-40', 'pan 40', 'pantocid'],
                name: 'Pantoprazole 40mg (Pan 40)',
                type: 'Proton Pump Inhibitor (Antacid)',
                indication: 'Heartburn, acid reflux, stomach acidity, and gastric ulcers.',
                dosage: 'Take 1 tablet in the morning 30 minutes before breakfast.',
                warning: 'Swallow whole with water; do not crush or chew.',
                knSpeech: 'ಪ್ಯಾಂಟೊಪ್ರಜೋಲ್ 40 ಗ್ಯಾಸ್ಟ್ರಿಕ್ ಮಾತ್ರೆ. ಬೆಳಗಿನ ಉಪಾಹಾರಕ್ಕೆ ಅರ್ಧ ಗಂಟೆ ಮುಂಚೆ ತೆಗೆದುಕೊಳ್ಳಿ.',
                hiSpeech: 'पैंटोप्रैजोल 40 एसिडिटी और गैस की दवा। सुबह खाली पेट लें।'
            },
            {
                codes: ['CET10', 'CIT10', '8901789'],
                keywords: ['cetirizine', 'cetzine', 'okacet', 'zyrtec'],
                name: 'Cetirizine 10mg (Okacet / Cetzine)',
                type: 'Antihistamine (Anti-Allergy)',
                indication: 'Allergic rhinitis, sneezing, runny nose, watery eyes, and skin itching.',
                dosage: '1 tablet once daily at bedtime.',
                warning: 'May cause mild drowsiness. Avoid driving or operating machinery.',
                knSpeech: 'ಸೆಟಿರಿಜಿನ್ ಅಲರ್ಜಿ ನಿವಾರಕ ಮಾತ್ರೆ. ರಾತ್ರಿ ಮಲಗುವಾಗ ತೆಗೆದುಕೊಳ್ಳಿ.',
                hiSpeech: 'सिटिरिजिन 10 मिलीग्राम एलर्जी और सर्दी-जुकाम की दवा।'
            },
            {
                codes: ['IBU400', 'BRU400'],
                keywords: ['ibuprofen', 'brufen', 'combiflam'],
                name: 'Ibuprofen 400mg (Brufen / Combiflam)',
                type: 'Non-Steroidal Anti-Inflammatory (NSAID)',
                indication: 'Dental pain, joint inflammation, muscular aches, and sprains.',
                dosage: '1 tablet with food or milk every 8 hours. Never take on empty stomach.',
                warning: 'Avoid in gastric ulcers or severe kidney conditions.',
                knSpeech: 'ಐಬುಪ್ರೊಫೇನ್ ನೋವು ನಿವಾರಕ ಮಾತ್ರೆ. ಆಹಾರ ಸೇವಿಸಿದ ನಂತರವೇ ತೆಗೆದುಕೊಳ್ಳಿ.',
                hiSpeech: 'इबुप्रोफेन 400 मिलीग्राम दर्द निवारक। हमेशा भोजन के बाद लें।'
            },
            {
                codes: ['ORS001', 'ELECT01'],
                keywords: ['ors', 'electral', 'rehydration', 'oral rehydration'],
                name: 'WHO-Formulation Oral Rehydration Salts (ORS / Electral)',
                type: 'Electrolyte Replenisher',
                indication: 'Dehydration caused by heat, diarrhea, vomiting, or heavy sweating.',
                dosage: 'Dissolve entire packet in exactly 1 liter of clean drinking water. Sip regularly.',
                warning: 'Use reconstituted solution within 24 hours. Do not add sugar.',
                knSpeech: 'ಒಆರ್‌ಎಸ್ ವಿದ್ಯುದ್ವಿಚ್ಛೇದ್ಯ ಪುಡಿ. ಒಂದು ಲೀಟರ್ ಕುಡಿಯುವ ನೀರಿನಲ್ಲಿ ಕರಗಿಸಿ ಸೇವಿಸಿ.',
                hiSpeech: 'ओआरएस इलेक्ट्रॉल पाउडर। एक लीटर साफ पानी में घोलकर पिएं।'
            },
            {
                codes: ['EYEDROP1', 'REFRESH1'],
                keywords: ['eye drops', 'refresh tears', 'carboxymethylcellulose', 'lubricant'],
                name: 'Lubricating Eye Drops (Refresh Tears / CMC 0.5%)',
                type: 'Ophthalmic Lubricant',
                indication: 'Dry eyes, burning sensation, irritation from dust or screen use.',
                dosage: 'Instill 1 to 2 drops in the affected eye(s) 3-4 times daily.',
                warning: 'Do not touch the dropper tip to any surface to prevent contamination.',
                knSpeech: 'ಕಣ್ಣಿನ ಲೂಬ್ರಿಕೆಂಟ್ ಹನಿಗಳು. ಕಣ್ಣಿನ ಶುಷ್ಕತೆ ಮತ್ತು ಉರಿಗೆ 1-2 ಹನಿಗಳನ್ನು ಹಾಕಿ.',
                hiSpeech: 'आई ड्रॉप्स (आंखों की दवा)। आंखों में जलन और सूखेपन से राहत के लिए।'
            },
            {
                codes: ['DETTOL01', '8901396'],
                keywords: ['dettol', 'savlon', 'antiseptic', 'chloroxylenol'],
                name: 'Dettol Antiseptic Liquid',
                type: 'Topical Antiseptic & Disinfectant',
                indication: 'First-aid cleansing of cuts, abrasions, bites, and minor wounds.',
                dosage: 'Dilute 1 capful in a glass of clean water for skin application.',
                warning: 'FOR EXTERNAL USE ONLY. Never swallow or apply to open deep puncture wounds.',
                knSpeech: 'ಡೆಟ್ಟಾಲ್ ನಂಜುನಿರೋಧಕ ದ್ರವ. ಕೇವಲ ಬಾಹ್ಯ ಗಾಯಗಳ ಸ್ವಚ್ಛತೆಗೆ ಮಾತ್ರ.',
                hiSpeech: 'डेटॉल एंटीसेप्टिक लिक्विड। केवल बाहरी घावों की सफाई के लिए।'
            },
            {
                codes: ['SAN70', '8901235'],
                keywords: ['sanitizer', 'hand rub', 'isopropyl alcohol'],
                name: '70% Isopropyl Alcohol Hand Sanitizer',
                type: 'Hand Disinfectant',
                indication: 'Rapid germ protection without soap and water.',
                dosage: 'Apply coin-sized amount and rub hands thoroughly until dry.',
                warning: 'Flammable. Keep away from fire, sparks, and eyes.',
                knSpeech: 'ಹ್ಯಾಂಡ್ ಸ್ಯಾನಿಟೈಜರ್. ಕೈಗಳನ್ನು ಸ್ವಚ್ಛಗೊಳಿಸಲು ಬಳಸಿ.',
                hiSpeech: 'हैंड सैनिटाइज़र। कीटाणुओं से सुरक्षा के लिए।'
            },
            {
                codes: ['890103001', 'MILK01'],
                keywords: ['milk', 'nandini', 'amul', 'toned milk', 'curd'],
                name: 'Pasteurized Toned Milk (Amul / Nandini)',
                type: 'Dairy / Essential Food',
                indication: 'Daily dairy beverage containing calcium and proteins.',
                dosage: 'Store in refrigerator at 4°C or boil before drinking.',
                warning: 'Check expiry date printed on packet seam.',
                knSpeech: 'ಪಾಶ್ಚರೀಕರಿಸಿದ ಹಾಲು. ತಂಪಾದ ಜಾಗದಲ್ಲಿ ಇರಿಸಿ.',
                hiSpeech: 'ताजा पाश्चुरीकृत दूध। फ्रिज में रखें और उपयोग करें।'
            },
            {
                codes: ['WATER01', '8901764'],
                keywords: ['bisleri', 'kinley', 'aquafina', 'packaged drinking water', 'mineral water'],
                name: 'Packaged Drinking Water (Bisleri / Kinley)',
                type: 'Packaged Beverage',
                indication: 'Purified mineral-fortified drinking water.',
                dosage: 'Ensure cap seal is intact before consuming.',
                warning: 'Crush the bottle after use.',
                knSpeech: 'ಶುದ್ಧೀಕರಿಸಿದ ಕುಡಿಯುವ ನೀರಿನ ಬಾಟಲಿ.',
                hiSpeech: 'पैकेज्ड मिनरल वाटर (पीने का पानी)।'
            }
        ];
    }

    openScanner() {
        if (!this.app || !this.app.video || this.app.video.readyState < 2) {
            this.audioHaptics.speak('Please start the camera first to scan medicine packaging.', true);
            return;
        }

        const modal = document.getElementById('medicine-modal');
        if (modal) {
            modal.classList.remove('hidden');
            this.isScanning = true;
            this.audioHaptics.speak('Medicine scanner active. Hold strip, bottle, or barcode in front of camera.', true);
            this.scanLoop();
        }
    }

    closeScanner() {
        const modal = document.getElementById('medicine-modal');
        if (modal) {
            modal.classList.add('hidden');
            this.isScanning = false;
        }
    }

    async scanLoop() {
        if (!this.isScanning) return;

        const video = this.app.video;
        if (video && video.readyState >= 2) {
            const vw = video.videoWidth || 640;
            const vh = video.videoHeight || 480;

            // Crop center 70%
            const cropW = Math.floor(vw * 0.7);
            const cropH = Math.floor(vh * 0.7);
            const cropX = Math.floor((vw - cropW) / 2);
            const cropY = Math.floor((vh - cropH) / 2);

            this.canvas.width = cropW;
            this.canvas.height = cropH;
            this.ctx.drawImage(video, cropX, cropY, cropW, cropH, 0, 0, cropW, cropH);

            // Update preview
            const preview = document.getElementById('medicine-scan-preview');
            if (preview) {
                preview.src = this.canvas.toDataURL('image/jpeg', 0.8);
            }

            // 1. Try Native BarcodeDetector
            if (this.detector) {
                try {
                    const barcodes = await this.detector.detect(this.canvas);
                    if (barcodes && barcodes.length > 0) {
                        const code = barcodes[0].rawValue;
                        console.log('[MedicineScanner] Barcode detected:', code);
                        this.handleDetectedCode(code);
                        return;
                    }
                } catch (e) {
                    // Ignore per-frame detector frame error
                }
            }

            // 2. High-speed OCR Text Fallback on Strip/Bottle
            if (window.Tesseract && typeof window.Tesseract.recognize === 'function') {
                try {
                    const result = await Promise.race([
                        window.Tesseract.recognize(this.canvas, 'eng'),
                        new Promise((_, reject) => setTimeout(() => reject('timeout'), 1800))
                    ]);
                    if (result && result.data && result.data.text) {
                        const matched = this.matchProductByText(result.data.text);
                        if (matched) {
                            this.displayResult(matched);
                            return;
                        }
                    }
                } catch (e) {}
            }
        }

        // Loop next frame
        if (this.isScanning) {
            setTimeout(() => this.scanLoop(), 600);
        }
    }

    handleDetectedCode(code) {
        const cleanCode = code.replace(/[^0-9a-zA-Z]/g, '');
        // Search in registry
        let match = this.db.find(item => item.codes.some(c => cleanCode.includes(c)));

        if (!match) {
            // Generic barcode detected
            match = {
                name: `Product Barcode (${cleanCode})`,
                type: 'Packaged Goods',
                indication: 'Commercial product barcode identified.',
                dosage: 'Barcode Value: ' + cleanCode,
                warning: 'Specific medical monograph not in local offline registry.',
                knSpeech: `ಬಾರ್‌ಕೋಡ್ ಸಂಖ್ಯೆ ${cleanCode} ಪತ್ತೆಯಾಗಿದೆ.`,
                hiSpeech: `बारकोड संख्या ${cleanCode} मिला है।`
            };
        }

        this.displayResult(match);
    }

    matchProductByText(rawText) {
        const text = rawText.toLowerCase();
        for (const item of this.db) {
            for (const kw of item.keywords) {
                if (text.includes(kw)) {
                    return item;
                }
            }
        }
        return null;
    }

    displayResult(product) {
        this.isScanning = false;

        const resCard = document.getElementById('medicine-result-card');
        const nameEl = document.getElementById('med-name');
        const typeEl = document.getElementById('med-type');
        const indEl = document.getElementById('med-indication');
        const doseEl = document.getElementById('med-dosage');
        const warnEl = document.getElementById('med-warning');

        if (resCard && nameEl) {
            resCard.classList.remove('hidden');
            nameEl.textContent = product.name;
            if (typeEl) typeEl.textContent = product.type;
            if (indEl) indEl.textContent = product.indication;
            if (doseEl) doseEl.textContent = product.dosage;
            if (warnEl) warnEl.textContent = product.warning;
        }

        // Multilingual speech announcement
        const lang = this.app ? this.app.currentLanguage : 'en';
        let speech = `${product.name}. ${product.type}. ${product.indication} Dosage: ${product.dosage}`;
        if (lang === 'kn' && product.knSpeech) {
            speech = `${product.knSpeech} ${product.dosage}`;
        } else if (lang === 'hi' && product.hiSpeech) {
            speech = `${product.hiSpeech} ${product.dosage}`;
        }

        this.audioHaptics.speak(speech, true);
        this.audioHaptics.playBeep(980, 250);
        this.audioHaptics.vibrate([200, 100, 200]);
    }
}

if (typeof window !== 'undefined') {
    window.MedicineBarcodeScanner = MedicineBarcodeScanner;
}
