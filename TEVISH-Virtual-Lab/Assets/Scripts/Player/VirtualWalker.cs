using System.Collections.Generic;
using UnityEngine;
using Tevish.VirtualLab.CameraSystem;

namespace Tevish.VirtualLab.Player
{
    /// <summary>
    /// Controls the virtual person's locomotion and navigation in the simulated lab.
    ///
    /// Operating Modes:
    ///   - MANUAL: WASD keyboard locomotion + Mouse camera look.
    ///   - AUTOMATIC: Autonomous waypoint traversal along predefined path (0.5 to 2.0 m/s).
    /// </summary>
    [RequireComponent(typeof(CharacterController))]
    public class VirtualWalker : MonoBehaviour
    {
        public enum WalkerMode
        {
            Manual,
            Automatic
        }

        [Header("Mode & Locomotion")]
        [SerializeField] private WalkerMode currentMode = WalkerMode.Manual;
        [SerializeField] [Range(0.5f, 2.5f)] private float walkingSpeed = 1.2f;
        [SerializeField] private float mouseSensitivity = 2.0f;

        [Header("Waypoints (Automatic Mode)")]
        [SerializeField] private List<Transform> waypoints = new List<Transform>();
        [SerializeField] private float waypointReachThreshold = 0.5f;

        [Header("References")]
        [SerializeField] private VirtualCameraController cameraController;

        private CharacterController characterController;
        private int currentWaypointIndex = 0;
        private float pitch = 0f;
        private bool isWalking = false;

        public WalkerMode Mode => currentMode;
        public float CurrentSpeed => isWalking ? walkingSpeed : 0f;
        public bool IsMoving => isWalking;

        private void Awake()
        {
            characterController = GetComponent<CharacterController>();
            if (cameraController == null)
            {
                cameraController = GetComponentInChildren<VirtualCameraController>();
            }
        }

        private void Update()
        {
            switch (currentMode)
            {
                case WalkerMode.Manual:
                    HandleManualInput();
                    break;
                case WalkerMode.Automatic:
                    HandleAutomaticNavigation();
                    break;
            }

            if (cameraController != null)
            {
                cameraController.ApplyWalkingMotion(isWalking, walkingSpeed);
            }
        }

        private void HandleManualInput()
        {
            // Mouse look
            float mouseX = Input.GetAxis("Mouse X") * mouseSensitivity;
            float mouseY = Input.GetAxis("Mouse Y") * mouseSensitivity;

            transform.Rotate(Vector3.up * mouseX);

            pitch -= mouseY;
            pitch = Mathf.Clamp(pitch, -45f, 45f);
            if (cameraController != null)
            {
                cameraController.transform.localRotation = Quaternion.Euler(pitch + 12f, 0f, 0f);
            }

            // Keyboard movement
            float moveX = Input.GetAxis("Horizontal");
            float moveZ = Input.GetAxis("Vertical");

            Vector3 move = transform.right * moveX + transform.forward * moveZ;
            isWalking = move.sqrMagnitude > 0.01f;

            if (isWalking)
            {
                move.Normalize();
                characterController.Move(move * (walkingSpeed * Time.deltaTime));
            }

            // Apply slight gravity to keep grounded
            characterController.Move(Vector3.down * (9.81f * Time.deltaTime));
        }

        private void HandleAutomaticNavigation()
        {
            if (waypoints == null || waypoints.Count == 0)
            {
                isWalking = false;
                return;
            }

            if (currentWaypointIndex >= waypoints.Count)
            {
                isWalking = false;
                return; // Reached end of path
            }

            Transform targetWaypoint = waypoints[currentWaypointIndex];
            Vector3 targetPos = targetWaypoint.position;
            targetPos.y = transform.position.y; // Level height plane

            Vector3 direction = (targetPos - transform.position);
            float distance = direction.magnitude;

            if (distance < waypointReachThreshold)
            {
                currentWaypointIndex++;
                if (currentWaypointIndex >= waypoints.Count)
                {
                    isWalking = false;
                    return;
                }
                targetWaypoint = waypoints[currentWaypointIndex];
                targetPos = targetWaypoint.position;
                targetPos.y = transform.position.y;
                direction = (targetPos - transform.position);
            }

            if (direction.sqrMagnitude > 0.001f)
            {
                Quaternion targetRot = Quaternion.LookRotation(direction.normalized);
                transform.rotation = Quaternion.Slerp(transform.rotation, targetRot, Time.deltaTime * 4f);

                characterController.Move(transform.forward * (walkingSpeed * Time.deltaTime));
                isWalking = true;
            }

            characterController.Move(Vector3.down * (9.81f * Time.deltaTime));
        }

        public void SetMode(WalkerMode mode)
        {
            currentMode = mode;
            if (mode == WalkerMode.Automatic)
            {
                currentWaypointIndex = 0;
            }
        }

        public void SetSpeed(float speed)
        {
            walkingSpeed = Mathf.Clamp(speed, 0.2f, 3.0f);
        }

        public void SetWaypoints(List<Transform> newWaypoints)
        {
            waypoints = newWaypoints;
            currentWaypointIndex = 0;
        }

        public void ResetPosition(Vector3 position, Quaternion rotation)
        {
            characterController.enabled = false;
            transform.position = position;
            transform.rotation = rotation;
            characterController.enabled = true;
            currentWaypointIndex = 0;
            isWalking = false;
        }
    }
}
