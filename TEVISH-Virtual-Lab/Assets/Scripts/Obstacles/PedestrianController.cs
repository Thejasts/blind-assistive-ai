using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum PedestrianMovementPattern
    {
        Stationary,
        WalkingForward,
        ApproachingUser,
        MovingAwayFromUser,
        CrossingLeftToRight,
        CrossingRightToLeft,
        PacingLoop
    }

    /// <summary>
    /// Simulates natural pedestrian behaviors to test TEVISH approach tracking
    /// and obstacle avoidance logic.
    /// </summary>
    public class PedestrianController : ObstacleBase
    {
        [Header("Locomotion Pattern")]
        [SerializeField] private PedestrianMovementPattern pattern = PedestrianMovementPattern.ApproachingUser;
        [SerializeField] [Range(0.4f, 2.5f)] private float walkSpeed = 1.1f;
        [SerializeField] private float travelDistance = 15f;

        private Vector3 startPosition;
        private Vector3 movementDirection = Vector3.forward;
        private Transform userTransform;
        private bool movingForward = true;

        private void Start()
        {
            startPosition = transform.position;
            isDynamic = pattern != PedestrianMovementPattern.Stationary;
            Initialize("pedestrian_" + GetInstanceID(), LabObstacleType.Person, "person", new Vector3(0.5f, 1.75f, 0.5f));

            var playerObj = GameObject.FindWithTag("Player");
            if (playerObj != null)
            {
                userTransform = playerObj.transform;
            }

            ConfigureDirection();
        }

        public void SetPattern(PedestrianMovementPattern newPattern, float speed = 1.1f)
        {
            pattern = newPattern;
            walkSpeed = speed;
            startPosition = transform.position;
            isDynamic = pattern != PedestrianMovementPattern.Stationary;
            ConfigureDirection();
        }

        private void ConfigureDirection()
        {
            switch (pattern)
            {
                case PedestrianMovementPattern.ApproachingUser:
                    if (userTransform != null)
                    {
                        movementDirection = (userTransform.position - transform.position).normalized;
                        movementDirection.y = 0f;
                    }
                    else
                    {
                        movementDirection = -transform.forward;
                    }
                    break;
                case PedestrianMovementPattern.MovingAwayFromUser:
                    movementDirection = transform.forward;
                    break;
                case PedestrianMovementPattern.CrossingLeftToRight:
                    movementDirection = Vector3.right;
                    break;
                case PedestrianMovementPattern.CrossingRightToLeft:
                    movementDirection = Vector3.left;
                    break;
                case PedestrianMovementPattern.WalkingForward:
                case PedestrianMovementPattern.PacingLoop:
                    movementDirection = transform.forward;
                    break;
                case PedestrianMovementPattern.Stationary:
                    movementDirection = Vector3.zero;
                    break;
            }

            if (movementDirection.sqrMagnitude > 0.001f)
            {
                transform.rotation = Quaternion.LookRotation(movementDirection);
            }
        }

        private void Update()
        {
            if (pattern == PedestrianMovementPattern.Stationary)
            {
                currentVelocity = Vector3.zero;
                return;
            }

            if (pattern == PedestrianMovementPattern.ApproachingUser && userTransform != null)
            {
                movementDirection = (userTransform.position - transform.position).normalized;
                movementDirection.y = 0f;
                transform.rotation = Quaternion.Slerp(transform.rotation, Quaternion.LookRotation(movementDirection), Time.deltaTime * 3f);
            }

            Vector3 step = movementDirection * (walkSpeed * Time.deltaTime);
            transform.position += step;
            currentVelocity = movementDirection * walkSpeed;

            // Check pacing loop limits
            if (pattern == PedestrianMovementPattern.PacingLoop)
            {
                float distTraveled = Vector3.Distance(startPosition, transform.position);
                if (distTraveled >= travelDistance)
                {
                    movingForward = !movingForward;
                    movementDirection = movingForward ? transform.forward : -transform.forward;
                    transform.rotation = Quaternion.LookRotation(movementDirection);
                    startPosition = transform.position;
                }
            }
        }
    }
}
