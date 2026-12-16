/**
 * TEVISH — Real Interactive Pedestrian Navigation & Google Maps Integration
 * Tap-to-set destination on real map, Address Search, Live GPS Tracking,
 * Turn-by-Turn Spoken Street Guidance, and 1-Click Google Maps Launch.
 */

class PedestrianNavigator {
    constructor(audioHaptics) {
        this.audioHaptics = audioHaptics;
        this.currentDestination = null;
        this.activeRoute = null; // Coordinates of active route polyline
        this.routeSteps = [];    // Turn-by-turn instruction steps

        // Real GPS coordinates (Default to Bengaluru city center: 12.9716° N, 77.5946° E)
        this.realGps = {
            lat: 12.9716,
            lon: 77.5946,
            accuracy: 10,
            hasFix: false
        };

        this.mapInstance = null;
        this.userMarker = null;
        this.routePolyline = null;
        this.destMarker = null;

        this.isNavigating = false;
        this.currentWaypointIndex = 0;
        this.lastGuidanceTime = 0;
        this.guidanceIntervalMs = 4500;

        this.initGps();
    }

    initGps() {
        if ('geolocation' in navigator) {
            navigator.geolocation.getCurrentPosition(
                pos => {
                    this.realGps.lat = pos.coords.latitude;
                    this.realGps.lon = pos.coords.longitude;
                    this.realGps.accuracy = pos.coords.accuracy;
                    this.realGps.hasFix = true;
                    this.updateUserMarker();
                },
                err => {
                    console.warn('GPS location request:', err.message);
                },
                { enableHighAccuracy: true, timeout: 8000 }
            );

            navigator.geolocation.watchPosition(
                pos => {
                    this.realGps.lat = pos.coords.latitude;
                    this.realGps.lon = pos.coords.longitude;
                    this.realGps.accuracy = pos.coords.accuracy;
                    this.realGps.hasFix = true;
                    this.updateUserMarker();

                    if (this.isNavigating && this.currentDestination) {
                        this.evaluateWalkingProgress();
                    }
                },
                err => {},
                { enableHighAccuracy: true, maximumAge: 3000 }
            );
        }
    }

    initLeafletMap(containerId = 'real-map-container') {
        const container = document.getElementById(containerId);
        if (!container || !window.L) {
            console.warn('Leaflet not ready or container missing:', containerId);
            return;
        }

        if (!this.mapInstance) {
            this.mapInstance = L.map(containerId, {
                center: [this.realGps.lat, this.realGps.lon],
                zoom: 16,
                zoomControl: true,
                attributionControl: false
            });

            // High-contrast OpenStreetMap tiles
            L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                maxZoom: 19
            }).addTo(this.mapInstance);

            // User GPS Location Marker (pulsing blue dot)
            const userIcon = L.divIcon({
                className: 'user-gps-marker',
                html: '<div class="user-pulse"></div><div class="user-core"></div>',
                iconSize: [24, 24],
                iconAnchor: [12, 12]
            });

            this.userMarker = L.marker([this.realGps.lat, this.realGps.lon], { icon: userIcon })
                .addTo(this.mapInstance)
                .bindPopup('<b>Your Current Position</b>');

            // TAP TO PREVIEW DESTINATION — show confirm banner, don't start routing yet
            this.mapInstance.on('click', (e) => {
                const lat = e.latlng.lat;
                const lon = e.latlng.lng;
                this._previewDestination(lat, lon, 'Tapped Location');
            });

        } else {
            // Already initialized — just resize so tiles fill the container
            setTimeout(() => {
                this.mapInstance.invalidateSize(true);
                this.mapInstance.setView([this.realGps.lat, this.realGps.lon], 16);
            }, 80);
        }

        // Force Leaflet to recalculate after any CSS layout change
        setTimeout(() => {
            if (this.mapInstance) this.mapInstance.invalidateSize(true);
        }, 200);
    }

    /**
     * Show a preview pin + confirm banner — does NOT start navigation yet.
     */
    _previewDestination(lat, lon, name = 'Tapped Location') {
        this._pendingDest = { lat, lon, name };

        // Drop a temporary preview marker
        if (this._previewMarker) {
            this.mapInstance.removeLayer(this._previewMarker);
        }
        this._previewMarker = L.marker([lat, lon], {
            icon: L.divIcon({
                className: '',
                html: '<div style="width:22px;height:22px;background:#10B981;border:3px solid #fff;border-radius:50%;box-shadow:0 0 12px rgba(16,185,129,0.7);"></div>',
                iconSize: [22, 22],
                iconAnchor: [11, 11]
            })
        }).addTo(this.mapInstance);

        // Compute distance
        const dist = Math.round(this.calculateHaversine(
            this.realGps.lat, this.realGps.lon, lat, lon
        ));
        const distText = dist >= 1000 ? `${(dist / 1000).toFixed(1)} km` : `${dist} m`;

        // Update confirm banner
        const confirm = document.getElementById('nav-dest-confirm');
        const label = document.getElementById('nav-dest-label');
        const distEl = document.getElementById('nav-dest-dist');
        if (confirm && label && distEl) {
            label.textContent = name;
            distEl.textContent = distText + ' away';
            confirm.classList.remove('hidden');
        }

        // Update status bar
        this.updateNavBanner(`📍 ${name} — ${distText} away. Tap ▶ START ROUTE to navigate.`);
    }

    updateUserMarker() {
        if (this.userMarker) {
            this.userMarker.setLatLng([this.realGps.lat, this.realGps.lon]);
        }
        if (this.mapInstance && !this.isNavigating) {
            this.mapInstance.setView([this.realGps.lat, this.realGps.lon]);
        }
    }

    /**
     * Preset quick destinations or direct key routing
     */
    async setDestination(destKey) {
        if (!destKey) return;
        const presets = {
            metro: { name: 'Central Metro Station', dLat: 0.0032, dLon: 0.0028 },
            pharmacy: { name: 'Apollo Pharmacy', dLat: 0.0016, dLon: -0.0014 },
            clinic: { name: 'Community Health Clinic', dLat: -0.0022, dLon: 0.0018 },
            bus_stop: { name: 'Main City Bus Terminal', dLat: -0.0030, dLon: -0.0022 },
            grocery: { name: 'Supermarket Groceries', dLat: 0.0012, dLon: 0.0025 },
            park: { name: 'Public Botanical Garden', dLat: 0.0042, dLon: -0.0020 }
        };

        const target = presets[destKey] || { name: destKey, dLat: 0.002, dLon: 0.002 };
        const destLat = this.realGps.lat + target.dLat;
        const destLon = this.realGps.lon + target.dLon;
        await this.setPointDestination(destLat, destLon, target.name);
    }

    /**
     * Sets destination by tapping on map or selecting a place.
     * Calculates walking route and starts spoken turn-by-turn guidance.
     */
    async setPointDestination(destLat, destLon, destName = 'Selected Destination') {
        this.currentDestination = {
            lat: destLat,
            lon: destLon,
            name: destName
        };
        this.isNavigating = true;

        // Place Destination Pin on Map
        if (this.mapInstance && window.L) {
            if (this.destMarker) {
                this.mapInstance.removeLayer(this.destMarker);
            }
            this.destMarker = L.marker([destLat, destLon])
                .addTo(this.mapInstance)
                .bindPopup(`<b>${destName}</b><br>Destination Set`)
                .openPopup();
        }

        // Fetch Street-Level Walking Route (OSRM with offline fallback)
        await this.calculateWalkingRoute(this.realGps.lat, this.realGps.lon, destLat, destLon);

        // Update Google Maps direct link button
        this.updateGoogleMapsButton(destLat, destLon);

        // Initial announcement
        const distMeters = Math.round(this.calculateHaversine(this.realGps.lat, this.realGps.lon, destLat, destLon));
        const bearingName = this.getBearingCompass(this.calculateBearing(this.realGps.lat, this.realGps.lon, destLat, destLon));
        const startSpeech = `Destination set: ${destName}. Distance: ${distMeters} meters. Head ${bearingName}. Follow spoken turn prompts.`;

        this.audioHaptics.speak(startSpeech, true);
        this.audioHaptics.triggerHaptic([200, 100, 200]);

        this.updateNavBanner(`${distMeters}m to ${destName} • Head ${bearingName}`);
    }

    async calculateWalkingRoute(lat1, lon1, lat2, lon2) {
        let routeCoords = [
            [lat1, lon1],
            [lat1 + (lat2 - lat1) * 0.4, lon1], // intermediate street grid
            [lat2, lon2]
        ];

        // Try online street-level pedestrian routing API (OSRM Foot)
        try {
            const url = `https://router.project-osrm.org/route/v1/foot/${lon1},${lat1};${lon2},${lat2}?overview=full&geometries=geojson&steps=true`;
            const res = await fetch(url, { signal: AbortSignal.timeout(3000) });
            if (res.ok) {
                const data = await res.json();
                if (data.routes && data.routes[0]) {
                    const osrmRoute = data.routes[0];
                    routeCoords = osrmRoute.geometry.coordinates.map(c => [c[1], c[0]]);
                    this.extractStepsFromOsrm(osrmRoute.legs[0]);
                }
            }
        } catch (err) {
            // Offline fallback: use straight street-grid geometry
            console.log('Using offline street grid routing');
        }

        this.activeRoute = routeCoords;

        // Render Green Walking Route Line on Leaflet Map
        if (this.mapInstance && window.L) {
            if (this.routePolyline) {
                this.mapInstance.removeLayer(this.routePolyline);
            }
            this.routePolyline = L.polyline(routeCoords, {
                color: '#10B981',
                weight: 6,
                opacity: 0.9,
                dashArray: '8, 8'
            }).addTo(this.mapInstance);

            this.mapInstance.fitBounds(this.routePolyline.getBounds(), { padding: [40, 40] });
        }
    }

    extractStepsFromOsrm(leg) {
        if (!leg || !leg.steps) return;
        this.routeSteps = leg.steps.map(s => ({
            instruction: s.maneuver.instruction || (s.maneuver.type + ' ' + (s.maneuver.modifier || '')),
            distance: Math.round(s.distance),
            name: s.name || 'Street'
        }));
    }

    /**
     * Search destination by text using Nominatim Geocoding
     */
    async searchLocation(query) {
        if (!query || query.trim().length === 0) return;
        this.audioHaptics.speak(`Searching map for ${query}...`, true);

        try {
            const url = `https://nominatim.openstreetmap.org/search?format=json&q=${encodeURIComponent(query)}&limit=1`;
            const res = await fetch(url, { signal: AbortSignal.timeout(5000) });
            if (res.ok) {
                const results = await res.json();
                if (results && results.length > 0) {
                    const place = results[0];
                    const lat = parseFloat(place.lat);
                    const lon = parseFloat(place.lon);
                    const name = place.display_name.split(',')[0];
                    await this.setPointDestination(lat, lon, name);
                    return;
                }
            }
        } catch (e) {}

        this.audioHaptics.speak(`Location '${query}' not found. Please tap directly on the map.`, true);
    }

    updateGoogleMapsButton(destLat, destLon) {
        const btn = document.getElementById('btn-open-google-maps');
        if (btn) {
            const gmapsUrl = `https://www.google.com/maps/dir/?api=1&origin=${this.realGps.lat},${this.realGps.lon}&destination=${destLat},${destLon}&travelmode=walking`;
            btn.href = gmapsUrl;
            btn.classList.remove('hidden');
        }
    }

    evaluateWalkingProgress() {
        if (!this.currentDestination) return;

        const distMeters = Math.round(this.calculateHaversine(
            this.realGps.lat, this.realGps.lon,
            this.currentDestination.lat, this.currentDestination.lon
        ));

        if (distMeters < 15) {
            this.audioHaptics.speak(`You have arrived at your destination: ${this.currentDestination.name}. Navigation complete.`, true);
            this.audioHaptics.triggerHaptic([300, 100, 300, 100, 500]);
            this.isNavigating = false;
            this.updateNavBanner('Arrived at Destination!');
            return;
        }

        const now = Date.now();
        if (now - this.lastGuidanceTime > this.guidanceIntervalMs) {
            this.lastGuidanceTime = now;
            const bearing = this.getBearingCompass(this.calculateBearing(
                this.realGps.lat, this.realGps.lon,
                this.currentDestination.lat, this.currentDestination.lon
            ));

            let stepText = `Walk ${distMeters} meters ${bearing} toward ${this.currentDestination.name}.`;
            if (this.routeSteps.length > 0 && this.routeSteps[0]) {
                stepText = `${this.routeSteps[0].instruction}. ${distMeters} meters to destination.`;
            }

            this.audioHaptics.speak(stepText, false);
            this.audioHaptics.playSpatialBeep(0.0, 'NEAR', false);
            this.updateNavBanner(`${distMeters}m to ${this.currentDestination.name} (${bearing})`);
        }
    }

    advanceStep(meters = 15) {
        if (!this.currentDestination) return;

        const bearing = this.calculateBearing(
            this.realGps.lat, this.realGps.lon,
            this.currentDestination.lat, this.currentDestination.lon
        );

        const R = 6371000;
        const d = meters;
        const brng = bearing * Math.PI / 180;
        const lat1 = this.realGps.lat * Math.PI / 180;
        const lon1 = this.realGps.lon * Math.PI / 180;

        const lat2 = Math.asin(Math.sin(lat1) * Math.cos(d / R) + Math.cos(lat1) * Math.sin(d / R) * Math.cos(brng));
        const lon2 = lon1 + Math.atan2(Math.sin(brng) * Math.sin(d / R) * Math.cos(lat1), Math.cos(d / R) - Math.sin(lat1) * Math.sin(lat2));

        this.realGps.lat = lat2 * 180 / Math.PI;
        this.realGps.lon = lon2 * 180 / Math.PI;

        this.updateUserMarker();

        const remaining = Math.round(this.calculateHaversine(
            this.realGps.lat, this.realGps.lon,
            this.currentDestination.lat, this.currentDestination.lon
        ));

        if (remaining < 15) {
            this.audioHaptics.speak(`Arrived at destination: ${this.currentDestination.name}!`, true);
            this.audioHaptics.triggerHaptic([300, 100, 300, 100, 500]);
            this.isNavigating = false;
            this.updateNavBanner('Arrived at Destination!');
        } else {
            const compass = this.getBearingCompass(bearing);
            const prompt = `Walking forward. ${remaining} meters remaining ${compass} to ${this.currentDestination.name}.`;
            this.audioHaptics.speak(prompt, true);
            this.audioHaptics.triggerHaptic([150, 100, 150]);
            this.updateNavBanner(`${remaining}m remaining to ${this.currentDestination.name}`);
        }
    }

    updateNavBanner(text) {
        const banner = document.getElementById('nav-step-instruction');
        if (banner) banner.textContent = text;
    }

    calculateHaversine(lat1, lon1, lat2, lon2) {
        const R = 6371000;
        const dLat = (lat2 - lat1) * Math.PI / 180;
        const dLon = (lon2 - lon1) * Math.PI / 180;
        const a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                  Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) *
                  Math.sin(dLon / 2) * Math.sin(dLon / 2);
        const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    calculateBearing(lat1, lon1, lat2, lon2) {
        const y = Math.sin((lon2 - lon1) * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180);
        const x = Math.cos(lat1 * Math.PI / 180) * Math.sin(lat2 * Math.PI / 180) -
                  Math.sin(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) * Math.cos((lon2 - lon1) * Math.PI / 180);
        const brng = Math.atan2(y, x) * 180 / Math.PI;
        return (brng + 360) % 360;
    }

    getBearingCompass(bearing) {
        const directions = ['North', 'North-East', 'East', 'South-East', 'South', 'South-West', 'West', 'North-West'];
        const index = Math.round(bearing / 45) % 8;
        return directions[index];
    }

    renderMap(canvas) {
        // Fallback or mini-radar canvas rendering if needed
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
    }
}

window.PedestrianNavigator = PedestrianNavigator;
