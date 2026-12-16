using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum VehicleMovementState
    {
        Parked,
        ApproachingUser,
        CrossingPerpendicular,
        MovingAway,
        Stopping
    }

    /// <summary>
    /// Simulates moving and parked vehicles to test TEVISH's VehiclePriority
    /// urgent emergency warning logic and stopping triggers.
    /// </summary>
    public class VehicleController : ObstacleBase
    {
        [Header("Vehicle Configuration")]
        [SerializeField] private VehicleMovementState state = VehicleMovementState.ApproachingUser;
        [SerializeField] [Range(2f, 15f)] private float speed = 5.0f; // 18 km/h moderate street approach
        [SerializeField] private float stopDistanceThreshold = 1.8f;

        private Transform userTransform;
        private Vector3 moveDirection = Vector3.back;

        private void Start()
        {
            isDynamic = state != VehicleMovementState.Parked;
            Initialize("vehicle_" + GetInstanceID(), LabObstacleType.Vehicle, "car", new Vector3(1.8f, 1.5f, 4.2f));

            var player = GameObject.FindWithTag("Player");
            if (player != null)
            {
                userTransform = player.transform;
            }

            ConfigureDirection();
        }

        public void SetState(VehicleMovementState newState, float newSpeed = 5.0f)
        {
            state = newState;
            speed = newSpeed;
            isDynamic = state != VehicleMovementState.Parked;
            ConfigureDirection();
        }

        private void ConfigureDirection()
        {
            switch (state)
            {
                case VehicleMovementState.ApproachingUser:
                    if (userTransform != null)
                    {
                        moveDirection = (userTransform.position - transform.position).normalized;
                        moveDirection.y = 0f;
                    }
                    else
                    {
                        moveDirection = -transform.forward;
                    }
                    break;
                case VehicleMovementState.CrossingPerpendicular:
                    moveDirection = transform.right;
                    break;
                case VehicleMovementState.MovingAway:
                    moveDirection = transform.forward;
                    break;
                case VehicleMovementState.Parked:
                case VehicleMovementState.Stopping:
                    moveDirection = Vector3.zero;
                    break;
            }

            if (moveDirection.sqrMagnitude > 0.001f)
            {
                transform.rotation = Quaternion.LookRotation(moveDirection);
            }
        }

        private void Update()
        {
            if (state == VehicleMovementState.Parked)
            {
                currentVelocity = Vector3.zero;
                return;
            }

            if (userTransform != null && state == VehicleMovementState.ApproachingUser)
            {
                float dist = Vector3.Distance(transform.position, userTransform.position);
                if (dist <= stopDistanceThreshold)
                {
                    state = VehicleMovementState.Stopping;
                    currentVelocity = Vector3.zero;
                    return;
                }
            }

            Vector3 translation = moveDirection * (speed * Time.deltaTime);
            transform.position += translation;
            currentVelocity = moveDirection * speed;
        }
    }
}
