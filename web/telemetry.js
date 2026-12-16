/**
 * TEVISH — Academic Telemetry & Usability Benchmark Suite
 * Tracks p50, p90, p99 pipeline latencies, FPS stability, memory heap,
 * cognitive suppression ratio, and exports one-click CSV reports for thesis evaluation.
 */

class TelemetryBenchmark {
    constructor() {
        this.latencies = [];
        this.fpsHistory = [];
        this.maxSamples = 120;
        this.lastFrameTime = performance.now();
        this.currentFps = 0;

        this.totalFrames = 0;
        this.totalDetections = 0;
        this.suppressedClutter = 0;
        this.criticalAlerts = 0;

        this.benchmarkData = [];
    }

    recordFrame(inferenceMs, rawCount, prioritizedCount) {
        const now = performance.now();
        const delta = now - this.lastFrameTime;
        this.lastFrameTime = now;

        if (delta > 0) {
            const instantFps = 1000 / delta;
            this.fpsHistory.push(instantFps);
            if (this.fpsHistory.length > 30) this.fpsHistory.shift();
            this.currentFps = Math.round(this.fpsHistory.reduce((a, b) => a + b, 0) / this.fpsHistory.length);
        }

        this.latencies.push(inferenceMs);
        if (this.latencies.length > this.maxSamples) {
            this.latencies.shift();
        }

        this.totalFrames++;
        this.totalDetections += rawCount;
        this.suppressedClutter += Math.max(0, rawCount - prioritizedCount);
        this.criticalAlerts += prioritizedCount;

        // Record snapshot for export
        if (this.totalFrames % 5 === 0) {
            this.benchmarkData.push({
                timestamp: new Date().toISOString(),
                frameIndex: this.totalFrames,
                latencyMs: inferenceMs.toFixed(1),
                fps: this.currentFps,
                rawObjects: rawCount,
                prioritizedAlerts: prioritizedCount,
                suppressedObjects: Math.max(0, rawCount - prioritizedCount)
            });
            // Keep max 500 export records
            if (this.benchmarkData.length > 500) this.benchmarkData.shift();
        }

        this.updateHUD();
    }

    getPercentiles() {
        if (this.latencies.length === 0) return { p50: 0, p90: 0, p99: 0 };
        const sorted = [...this.latencies].sort((a, b) => a - b);
        const p50 = sorted[Math.floor(sorted.length * 0.50)];
        const p90 = sorted[Math.floor(sorted.length * 0.90)];
        const p99 = sorted[Math.floor(sorted.length * 0.99)] || sorted[sorted.length - 1];
        return {
            p50: p50.toFixed(1),
            p90: p90.toFixed(1),
            p99: p99.toFixed(1)
        };
    }

    updateHUD() {
        const fpsEl = document.getElementById('hud-fps');
        const latEl = document.getElementById('hud-latency');
        const p90El = document.getElementById('hud-p90');

        if (fpsEl) fpsEl.textContent = `${this.currentFps} FPS`;
        const { p50, p90 } = this.getPercentiles();
        if (latEl) latEl.textContent = `${p50}ms (p50)`;
        if (p90El) p90El.textContent = `${p90}ms (p90)`;
    }

    openBenchmarkModal() {
        const modal = document.getElementById('benchmark-modal');
        if (!modal) return;
        modal.classList.remove('hidden');

        const { p50, p90, p99 } = this.getPercentiles();
        const elP50 = document.getElementById('bm-p50');
        const elP90 = document.getElementById('bm-p90');
        const elP99 = document.getElementById('bm-p99');
        const elFps = document.getElementById('bm-fps');
        const elTotal = document.getElementById('bm-frames');
        const elSuppressed = document.getElementById('bm-suppressed');

        if (elP50) elP50.textContent = `${p50} ms`;
        if (elP90) elP90.textContent = `${p90} ms`;
        if (elP99) elP99.textContent = `${p99} ms`;
        if (elFps) elFps.textContent = `${this.currentFps} FPS`;
        if (elTotal) elTotal.textContent = this.totalFrames;
        if (elSuppressed) {
            const ratio = this.totalDetections > 0 ? ((this.suppressedClutter / this.totalDetections) * 100).toFixed(1) : 0;
            elSuppressed.textContent = `${this.suppressedClutter} (${ratio}% anti-fatigue reduction)`;
        }
    }

    closeBenchmarkModal() {
        const modal = document.getElementById('benchmark-modal');
        if (modal) modal.classList.add('hidden');
    }

    exportCsv() {
        if (this.benchmarkData.length === 0) {
            alert('No benchmark frames recorded yet. Run vision for a few seconds first.');
            return;
        }

        let csv = 'Timestamp,Frame_Index,Latency_ms,FPS,Raw_Objects_Detected,Prioritized_Path_Alerts,Suppressed_Peripheral_Clutter\n';
        for (const row of this.benchmarkData) {
            csv += `${row.timestamp},${row.frameIndex},${row.latencyMs},${row.fps},${row.rawObjects},${row.prioritizedAlerts},${row.suppressedObjects}\n`;
        }

        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.setAttribute('download', `tevish_benchmark_telemetry_${Date.now()}.csv`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
    }
}

if (typeof window !== 'undefined') {
    window.TelemetryBenchmark = TelemetryBenchmark;
}
