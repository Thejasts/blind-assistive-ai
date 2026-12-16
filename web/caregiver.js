/**
 * TEVISH — Caregiver Tele-Assistance & Remote Monitor Portal
 * Enables a remote family member, caregiver, or volunteer to monitor
 * real-time camera feed, GPS location, and dispatch direct haptic & audio guidance.
 */

class CaregiverPortal {
    constructor(app, audioHaptics) {
        this.app = app;
        this.audioHaptics = audioHaptics;
        this.isOpen = false;
        this.canvas = null;
        this.ctx = null;
    }

    init() {
        this.canvas = document.getElementById('caregiver-mirror-canvas');
        if (this.canvas) {
            this.ctx = this.canvas.getContext('2d');
        }
        this.wireEvents();
    }

    wireEvents() {
        const btnToggle = document.getElementById('btn-caregiver-portal');
        if (btnToggle) {
            btnToggle.addEventListener('click', () => this.toggleModal());
        }

        const btnClose = document.getElementById('btn-close-caregiver');
        if (btnClose) {
            btnClose.addEventListener('click', () => this.toggleModal(false));
        }

        // Caregiver Action Buttons
        const btnStop = document.getElementById('btn-caregiver-stop');
        if (btnStop) {
            btnStop.addEventListener('click', () => {
                this.audioHaptics.speak('Caregiver warning: Stop immediately!', true);
                this.audioHaptics.playBeep(1760, 400);
                this.audioHaptics.vibrate([400, 100, 400]);
            });
        }

        const btnLeft = document.getElementById('btn-caregiver-left');
        if (btnLeft) {
            btnLeft.addEventListener('click', () => {
                this.audioHaptics.speak('Caregiver guidance: Step to your left.', true);
                this.audioHaptics.vibrate([150]);
            });
        }

        const btnRight = document.getElementById('btn-caregiver-right');
        if (btnRight) {
            btnRight.addEventListener('click', () => {
                this.audioHaptics.speak('Caregiver guidance: Step to your right.', true);
                this.audioHaptics.vibrate([100, 50, 100]);
            });
        }

        const btnClear = document.getElementById('btn-caregiver-clear');
        if (btnClear) {
            btnClear.addEventListener('click', () => {
                this.audioHaptics.speak('Caregiver confirms: Path ahead is completely clear.', true);
                this.audioHaptics.playBeep(640, 180);
            });
        }

        const btnSendMsg = document.getElementById('btn-caregiver-send-msg');
        const inputMsg = document.getElementById('caregiver-custom-msg');
        if (btnSendMsg && inputMsg) {
            btnSendMsg.addEventListener('click', () => {
                const text = inputMsg.value.trim();
                if (text) {
                    this.audioHaptics.speak(`Caregiver message: ${text}`, true);
                    inputMsg.value = '';
                }
            });
        }
    }

    toggleModal(force) {
        const modal = document.getElementById('caregiver-modal');
        if (!modal) return;

        this.isOpen = force !== undefined ? force : !this.isOpen;
        modal.classList.toggle('hidden', !this.isOpen);

        if (this.isOpen) {
            this.audioHaptics.speak('Caregiver tele-assistance monitor opened.', true);
            this.updateGpsInfo();
            this.renderMirrorFeed();
        }
    }

    updateGpsInfo() {
        const locEl = document.getElementById('caregiver-gps-coords');
        if (locEl && navigator.geolocation) {
            navigator.geolocation.getCurrentPosition(
                pos => {
                    const lat = pos.coords.latitude.toFixed(5);
                    const lon = pos.coords.longitude.toFixed(5);
                    const acc = Math.round(pos.coords.accuracy);
                    locEl.textContent = `Lat: ${lat}° N, Lon: ${lon}° E (Accuracy: ±${acc}m)`;
                },
                err => {
                    locEl.textContent = 'GPS location fix pending...';
                },
                { enableHighAccuracy: true, timeout: 6000 }
            );
        }
    }

    renderMirrorFeed() {
        if (!this.isOpen) return;

        if (this.canvas && this.ctx && this.app && this.app.video && this.app.video.readyState >= 2) {
            const vw = this.app.video.videoWidth || 640;
            const vh = this.app.video.videoHeight || 480;

            this.canvas.width = vw;
            this.canvas.height = vh;
            this.ctx.drawImage(this.app.video, 0, 0, vw, vh);

            // Overlay active detections
            if (this.app.activeDetections && this.app.activeDetections.length > 0) {
                this.ctx.lineWidth = 3;
                this.ctx.font = 'bold 14px monospace';

                for (const d of this.app.activeDetections) {
                    const [px, py, pw, ph] = d.pixelBox || [d.cx * vw, d.cy * vh, d.width * vw, d.height * vh];
                    this.ctx.strokeStyle = '#10B981';
                    this.ctx.strokeRect(px, py, pw, ph);

                    this.ctx.fillStyle = 'rgba(16, 185, 129, 0.85)';
                    this.ctx.fillRect(px, Math.max(0, py - 24), pw, 24);
                    this.ctx.fillStyle = '#FFFFFF';
                    this.ctx.fillText(`${d.label} | ${d.distanceMeters || '2.0'}m`, px + 6, Math.max(16, py - 6));
                }
            }
        }

        if (this.isOpen) {
            requestAnimationFrame(() => this.renderMirrorFeed());
        }
    }
}

if (typeof window !== 'undefined') {
    window.CaregiverPortal = CaregiverPortal;
}
