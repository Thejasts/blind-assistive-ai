package com.tevish.navigation

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Offline Indoor Navigation Foundation for TEVISH (Phase 4).
 *
 * Implements a lightweight topological landmark-and-waypoint navigation system.
 * Designed strictly offline without GPS, cloud services, or external mapping APIs.
 *
 * Localization Mechanism:
 *   Tracks user progress through a defined topological graph of indoor waypoints.
 *   Progress can be confirmed through:
 *     1. TEVISH on-device visual landmark matches (OCR room signs, DoorDetector, StepDetector)
 *     2. BLE beacon signals or QR/ArUco tag triggers (when hardware beacons are deployed)
 *     3. Step counting / pedometer integration
 *
 * IMPORTANT HARDWARE / REALITY NOTICE:
 *   Camera-based object detection alone cannot provide millimeter-precision 3D indoor positioning.
 *   This module provides topological corridor-and-room routing. For commercial deployment,
 *   supplementing with offline Bluetooth Low Energy (BLE) proximity beacons is recommended.
 */
class IndoorNavigationManager {

    companion object {
        private const val TAG = "IndoorNavigationManager"

        // Default predefined indoor building destinations
        val DEFAULT_DESTINATIONS = listOf(
            "Room 101",
            "Room 204",
            "Central Stairs",
            "Restroom",
            "Cafeteria",
            "Entrance"
        )
    }

    enum class NodeType {
        ENTRANCE,
        CORRIDOR,
        ROOM,
        STAIRS,
        RESTROOM,
        CAFETERIA
    }

    data class Waypoint(
        val id: String,
        val name: String,
        val type: NodeType,
        val expectedLandmarks: List<String> = emptyList()
    )

    data class NavStep(
        val fromWaypointId: String,
        val toWaypointId: String,
        val instruction: String,
        val distanceMeters: Float
    )

    enum class NavigationStatus {
        IDLE,
        NAVIGATING,
        ARRIVED,
        LOST
    }

    data class NavigationState(
        val status: NavigationStatus,
        val destination: String,
        val currentWaypoint: Waypoint?,
        val nextInstruction: String?,
        val progressPercent: Int
    )

    // Predefined indoor topological layout
    private val waypoints = mapOf(
        "entrance" to Waypoint("entrance", "Entrance", NodeType.ENTRANCE, listOf("door", "entrance")),
        "corridor_1" to Waypoint("corridor_1", "Main Corridor", NodeType.CORRIDOR, listOf("corridor")),
        "room_101" to Waypoint("room_101", "Room 101", NodeType.ROOM, listOf("101", "room 101")),
        "stairs" to Waypoint("stairs", "Central Stairs", NodeType.STAIRS, listOf("stairs", "stairs up")),
        "corridor_2" to Waypoint("corridor_2", "Second Floor Corridor", NodeType.CORRIDOR, listOf("corridor")),
        "room_204" to Waypoint("room_204", "Room 204", NodeType.ROOM, listOf("204", "room 204")),
        "restroom" to Waypoint("restroom", "Restroom", NodeType.RESTROOM, listOf("restroom", "washroom", "toilet")),
        "cafeteria" to Waypoint("cafeteria", "Cafeteria", NodeType.CAFETERIA, listOf("cafeteria", "cafe"))
    )

    // Directed navigation steps connecting waypoints
    private val pathSteps = listOf(
        NavStep("entrance", "corridor_1", "Continue forward.", 8.0f),
        NavStep("corridor_1", "room_101", "Turn right for Room 101.", 3.0f),
        NavStep("corridor_1", "restroom", "Turn left for Restroom.", 4.0f),
        NavStep("corridor_1", "stairs", "Continue forward to Central Stairs.", 12.0f),
        NavStep("stairs", "corridor_2", "Take stairs up to second floor.", 6.0f),
        NavStep("corridor_2", "room_204", "Turn left. Destination ahead.", 5.0f),
        NavStep("corridor_1", "cafeteria", "Continue forward past stairs to Cafeteria.", 15.0f)
    )

    private val _state = MutableStateFlow(
        NavigationState(
            status = NavigationStatus.IDLE,
            destination = "",
            currentWaypoint = null,
            nextInstruction = null,
            progressPercent = 0
        )
    )
    val state: StateFlow<NavigationState> = _state.asStateFlow()

    private var activePath: MutableList<NavStep> = mutableListOf()
    private var currentStepIndex = 0

    /**
     * Start navigation toward an indoor destination.
     */
    fun startNavigation(destinationName: String, startNodeId: String = "entrance"): String {
        val destNode = waypoints.values.find {
            it.name.equals(destinationName, ignoreCase = true) ||
            it.id.equals(destinationName, ignoreCase = true) ||
            it.expectedLandmarks.any { lm -> lm.equals(destinationName, ignoreCase = true) }
        }

        if (destNode == null) {
            val err = "Destination '$destinationName' not found in building map."
            Log.w(TAG, err)
            return err
        }

        val path = planRoute(startNodeId, destNode.id)
        if (path.isEmpty()) {
            val err = "No route found to ${destNode.name}."
            Log.w(TAG, err)
            return err
        }

        activePath = path.toMutableList()
        currentStepIndex = 0

        val firstStep = activePath.first()
        val startWp = waypoints[startNodeId]

        _state.value = NavigationState(
            status = NavigationStatus.NAVIGATING,
            destination = destNode.name,
            currentWaypoint = startWp,
            nextInstruction = firstStep.instruction,
            progressPercent = 0
        )

        Log.i(TAG, "Navigation started to ${destNode.name}, steps: ${path.size}")
        return "Navigation started to ${destNode.name}. ${firstStep.instruction}"
    }

    /**
     * Process landmark observations from OCR or perception modules to verify waypoint advancement.
     */
    fun onLandmarkObserved(landmarkText: String): String? {
        if (_state.value.status != NavigationStatus.NAVIGATING || activePath.isEmpty()) {
            return null
        }

        val targetStep = activePath.getOrNull(currentStepIndex) ?: return null
        val targetWaypoint = waypoints[targetStep.toWaypointId] ?: return null

        val matches = targetWaypoint.expectedLandmarks.any {
            landmarkText.contains(it, ignoreCase = true)
        } || targetWaypoint.name.contains(landmarkText, ignoreCase = true)

        return if (matches) {
            advanceToNextWaypoint()
        } else {
            null
        }
    }

    /**
     * Manually or sensor-triggered advance along the planned route.
     */
    fun advanceToNextWaypoint(): String {
        if (_state.value.status != NavigationStatus.NAVIGATING || activePath.isEmpty()) {
            return ""
        }

        currentStepIndex++
        if (currentStepIndex >= activePath.size) {
            val dest = _state.value.destination
            val lastWpId = activePath.last().toWaypointId
            val finalWp = waypoints[lastWpId]

            _state.value = NavigationState(
                status = NavigationStatus.ARRIVED,
                destination = dest,
                currentWaypoint = finalWp,
                nextInstruction = "You have reached $dest.",
                progressPercent = 100
            )

            Log.i(TAG, "User reached destination: $dest")
            return "You have reached $dest."
        }

        val nextStep = activePath[currentStepIndex]
        val currWp = waypoints[nextStep.fromWaypointId]
        val progress = ((currentStepIndex.toFloat() / activePath.size) * 100).toInt()

        _state.value = NavigationState(
            status = NavigationStatus.NAVIGATING,
            destination = _state.value.destination,
            currentWaypoint = currWp,
            nextInstruction = nextStep.instruction,
            progressPercent = progress
        )

        Log.d(TAG, "Advanced to step $currentStepIndex: ${nextStep.instruction}")
        return nextStep.instruction
    }

    /**
     * Stop active navigation.
     */
    fun stopNavigation() {
        _state.value = NavigationState(
            status = NavigationStatus.IDLE,
            destination = "",
            currentWaypoint = null,
            nextInstruction = null,
            progressPercent = 0
        )
        activePath.clear()
        currentStepIndex = 0
        Log.i(TAG, "Indoor navigation cancelled")
    }

    fun isNavigating(): Boolean = _state.value.status == NavigationStatus.NAVIGATING

    /**
     * Breadth-first search for shortest path along directed navigation graph.
     */
    private fun planRoute(startId: String, endId: String): List<NavStep> {
        if (startId == endId) return emptyList()

        val queue = ArrayDeque<Pair<String, List<NavStep>>>()
        val visited = mutableSetOf<String>()

        queue.add(Pair(startId, emptyList()))
        visited.add(startId)

        while (queue.isNotEmpty()) {
            val (currentId, pathSoFar) = queue.removeFirst()
            if (currentId == endId) {
                return pathSoFar
            }

            val outgoing = pathSteps.filter { it.fromWaypointId == currentId }
            for (step in outgoing) {
                if (!visited.contains(step.toWaypointId)) {
                    visited.add(step.toWaypointId)
                    queue.add(Pair(step.toWaypointId, pathSoFar + step))
                }
            }
        }

        return emptyList()
    }
}
