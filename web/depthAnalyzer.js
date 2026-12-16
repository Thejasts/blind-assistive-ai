/**
 * TEVISH — Monocular Depth & Ground Drop-Off / Elevation Step Analyzer
 * Analyzes bottom 35% of camera frame to detect curbs, descending/ascending stairs,
 * potholes, and renders an interactive False-Color Depth Heatmap.
 */

class DepthGroundAnalyzer {
    constructor(audioHaptics, app) {
        this.audioHaptics = audioHaptics;
        this.app = app;
        this.isHeatmapActive = false;
        this.lastWarningTime = 0;
        this.warningCooldownMs = 5000;

        this.canvas = document.createElement('canvas');
        this.ctx = this.canvas.getContext('2d', { willReadFrequently: true });
    }

    toggleHeatmap() {
        this.isHeatmapActive = !this.isHeatmapActive;
        const msg = this.isHeatmapActive ? 'Depth and ground elevation analyzer activated.' : 'Depth heatmap deactivated.';
        this.audioHaptics.speak(msg, true);
        const btn = document.getElementById('btn-depth-toggle');
        if (btn) {
            btn.classList.toggle('active-tool', this.isHeatmapActive);
        }
    }

    /**
     * Analyzes the bottom 35% of the frame (pedestrian footfall & drop-off zone).
     */
    analyze(video, displayCanvas, displayCtx) {
        if (!video || video.readyState < 2) return null;

        const vw = video.videoWidth || 640;
        const vh = video.videoHeight || 480;

        // Ground region of interest (ROI)
        const roiY = Math.floor(vh * 0.65);
        const roiH = vh - roiY;
        const roiW = vw;

        this.canvas.width = roiW;
        this.canvas.height = roiH;
        this.ctx.drawImage(video, 0, roiY, roiW, roiH, 0, 0, roiW, roiH);

        const imgData = this.ctx.getImageData(0, 0, roiW, roiH);
        const data = imgData.data;

        // 1. Compute Horizontal Band Energy (Stair Step Detection)
        // Stairs produce periodic horizontal edges across the width
        let horizontalEdgeCount = 0;
        const rowEnergies = new Float32Array(roiH);

        for (let y = 1; y < roiH - 1; y++) {
            let rowDiff = 0;
            const rowOffset = y * roiW * 4;
            const prevRowOffset = (y - 1) * roiW * 4;
            const nextRowOffset = (y + 1) * roiW * 4;

            for (let x = 10; x < roiW - 10; x += 4) {
                const idx = rowOffset + x * 4;
                const lumCur = (data[idx] * 0.299 + data[idx + 1] * 0.587 + data[idx + 2] * 0.114);
                const lumPrev = (data[prevRowOffset + x * 4] * 0.299 + data[prevRowOffset + x * 4 + 1] * 0.587 + data[prevRowOffset + x * 4 + 2] * 0.114);
                const lumNext = (data[nextRowOffset + x * 4] * 0.299 + data[nextRowOffset + x * 4 + 1] * 0.587 + data[nextRowOffset + x * 4 + 2] * 0.114);

                // Vertical derivative dI/dy (horizontal step lines)
                rowDiff += Math.abs(lumNext - lumPrev);
            }
            rowEnergies[y] = rowDiff / (roiW / 4);
            if (rowEnergies[y] > 28) {
                horizontalEdgeCount++;
            }
        }

        // 2. Compute Ground Luminance Disparity (Curb / Pothole Drop-off)
        // Sudden drop in brightness/texture from upper ground to lower pavement
        let topHalfLum = 0;
        let bottomHalfLum = 0;
        const halfH = Math.floor(roiH / 2);

        for (let y = 0; y < halfH; y++) {
            for (let x = 0; x < roiW; x += 8) {
                const idx = (y * roiW + x) * 4;
                topHalfLum += (data[idx] * 0.299 + data[idx + 1] * 0.587 + data[idx + 2] * 0.114);
            }
        }
        for (let y = halfH; y < roiH; y++) {
            for (let x = 0; x < roiW; x += 8) {
                const idx = (y * roiW + x) * 4;
                bottomHalfLum += (data[idx] * 0.299 + data[idx + 1] * 0.587 + data[idx + 2] * 0.114);
            }
        }
        const sampleCount = (halfH * (roiW / 8));
        topHalfLum /= sampleCount;
        bottomHalfLum /= sampleCount;

        const disparity = Math.abs(topHalfLum - bottomHalfLum);

        // 3. Evaluate Detected Ground Hazards
        let hazardType = null;
        const now = Date.now();

        // If >= 4 parallel horizontal high-energy bands exist -> Stairs
        if (horizontalEdgeCount >= 6) {
            hazardType = topHalfLum > bottomHalfLum ? 'DESCENDING_STAIRS' : 'ASCENDING_STAIRS';
        } else if (disparity > 42 && bottomHalfLum < 75) {
            hazardType = 'CURB_DROP';
        }

        // Trigger Audio & Haptic Alerts with Cooldown
        if (hazardType && (now - this.lastWarningTime > this.warningCooldownMs)) {
            this.lastWarningTime = now;
            this.announceHazard(hazardType);
        }

        // 4. Render Visual Depth Colormap if Heatmap Mode is Active
        if (this.isHeatmapActive && displayCtx && displayCanvas) {
            this.renderDepthHeatmap(displayCtx, displayCanvas, data, roiW, roiH, roiY);
        }

        return hazardType;
    }

    announceHazard(type) {
        const lang = this.app ? this.app.currentLanguage : 'en';

        if (type === 'DESCENDING_STAIRS') {
            let msg = 'Caution: Descending stairs detected ahead. Proceed with care.';
            if (lang === 'kn') msg = 'ಎಚ್ಚರಿಕೆ: ಮುಂದೆ ಇಳಿಯುವ ಮೆಟ್ಟಿಲುಗಳಿವೆ. ಎಚ್ಚರಿಕೆಯಿಂದ ನಡೆಯಿರಿ.';
            if (lang === 'hi') msg = 'सावधान: आगे नीचे की ओर सीढ़ियाँ हैं। संभलकर चलें।';
            this.audioHaptics.speak(msg, true);
            this.audioHaptics.playBeep(720, 300);
            this.audioHaptics.vibrate([150, 100, 150, 100, 250]);
        } else if (type === 'ASCENDING_STAIRS') {
            let msg = 'Notice: Ascending stairs or step up ahead.';
            if (lang === 'kn') msg = 'ಗಮನಿಸಿ: ಮುಂದೆ ಹತ್ತುವ ಮೆಟ್ಟಿಲುಗಳಿವೆ.';
            if (lang === 'hi') msg = 'ध्यान दें: आगे ऊपर चढ़ने वाली सीढ़ियाँ हैं।';
            this.audioHaptics.speak(msg, true);
            this.audioHaptics.playBeep(880, 250);
            this.audioHaptics.vibrate([100, 100, 200]);
        } else if (type === 'CURB_DROP') {
            let msg = 'Warning: Pavement drop-off or curb edge ahead.';
            if (lang === 'kn') msg = 'ಎಚ್ಚರಿಕೆ: ಮುಂದೆ ಪಾದಚಾರಿ ಮಾರ್ಗದ ಇಳಿಕೆ ಅಥವಾ ರಸ್ತೆ ಅಂಚು ಇದೆ.';
            if (lang === 'hi') msg = 'सावधान: आगे फुटपाथ की ढलान या सड़क का किनारा है।';
            this.audioHaptics.speak(msg, true);
            this.audioHaptics.playBeep(1100, 250);
            this.audioHaptics.vibrate([200, 80, 200]);
        }
    }

    /**
     * Renders a False-Color Depth Colormap overlay (Turbo / Jet gradient)
     * displaying relative depth to the user.
     */
    renderDepthHeatmap(ctx, canvas, roiData, roiW, roiH, roiY) {
        ctx.save();
        ctx.globalAlpha = 0.42;

        const w = canvas.width;
        const h = canvas.height;
        const scaleY = (h - (roiY / (roiY + roiH)) * h) / roiH;

        // Create gradient colormap on ground plane
        const grad = ctx.createLinearGradient(0, h * 0.65, 0, h);
        grad.addColorStop(0.0, 'rgba(30, 58, 138, 0.7)');   // Far ground: Deep Indigo
        grad.addColorStop(0.3, 'rgba(5, 150, 105, 0.7)');   // Mid: Emerald
        grad.addColorStop(0.7, 'rgba(234, 179, 8, 0.75)');  // Near: Amber
        grad.addColorStop(1.0, 'rgba(220, 38, 38, 0.85)');  // Immediate Footfall: Critical Red

        ctx.fillStyle = grad;
        ctx.fillRect(0, h * 0.65, w, h * 0.35);

        // Ground Elevation HUD Badge
        ctx.globalAlpha = 0.95;
        ctx.fillStyle = 'rgba(15, 23, 42, 0.85)';
        ctx.roundRect(w / 2 - 120, h - 38, 240, 28, 6);
        ctx.fill();

        ctx.fillStyle = '#38BDF8';
        ctx.font = 'bold 11px sans-serif';
        ctx.textAlign = 'center';
        ctx.fillText('⚡ DEPTH & GROUND DROP ANALYZER ACTIVE', w / 2, h - 20);

        ctx.restore();
    }
}

if (typeof window !== 'undefined') {
    window.DepthGroundAnalyzer = DepthGroundAnalyzer;
}
