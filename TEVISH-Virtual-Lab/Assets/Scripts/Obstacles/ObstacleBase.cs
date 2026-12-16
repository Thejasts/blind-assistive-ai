using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum LabObstacleType
    {
        Person,
        Vehicle,
        Bicycle,
        Chair,
        Table,
        Door,
        Stairs,
        Step,
        Pothole,
        Curb,
        Pole,
        TrashBin,
        Wall,
        Other
    }

    public enum GroundTruthDirection
    {
        Left,
        Center,
        Right
    }

    /// <summary>
    /// Base class for all ground-truth obstacle objects in the TEVISH Virtual Lab.
    ///
    /// Computes physical ground truth for benchmark verification without leaking
    /// information into the AI perception pipeline.
    /// </summary>
    public class ObstacleBase : MonoBehaviour
    {
        [Header("Obstacle Identity")]
        [SerializeField] private string obstacleId = "obs_001";
        [SerializeField] private LabObstacleType obstacleType = LabObstacleType.Person;
        [SerializeField] private string expectedLabel = "person";
        [SerializeField] private Vector3 physicalSize = new Vector3(0.5f, 1.75f, 0.5f);

        [Header("Movement State")]
        [SerializeField] protected bool isDynamic = false;
        [SerializeField] protected Vector3 currentVelocity = Vector3.zero;

        public string ObstacleId => obstacleId;
        public LabObstacleType ObstacleType => obstacleType;
        public string ExpectedLabel => expectedLabel;
        public Vector3 PhysicalSize => physicalSize;
        public bool IsDynamic => isDynamic;
        public Vector3 Velocity => currentVelocity;

        public virtual void Initialize(string id, LabObstacleType type, string label, Vector3 size)
        {
            obstacleId = id;
            obstacleType = type;
            expectedLabel = label;
            physicalSize = size;
        }

        /// <summary>
        /// Computes Euclidean 3D distance between camera and obstacle center.
        /// </summary>
        public float GetGroundTruthDistance(Vector3 cameraPosition)
        {
            return Vector3.Distance(cameraPosition, transform.position);
        }

        /// <summary>
        /// Computes horizontal bearing direction relative to camera heading:
        ///   - LEFT: angle < -12°
        ///   - CENTER: angle in [-12°, +12°]
        ///   - RIGHT: angle > +12°
        /// </summary>
        public GroundTruthDirection GetGroundTruthDirection(Vector3 cameraPosition, Vector3 cameraForward)
        {
            Vector3 toObstacle = (transform.position - cameraPosition);
            toObstacle.y = 0f;
            Vector3 forward = cameraForward;
            forward.y = 0f;

            float angle = Vector3.SignedAngle(forward, toObstacle, Vector3.up);

            if (angle < -12f) return GroundTruthDirection.Left;
            if (angle > 12f) return GroundTruthDirection.Right;
            return GroundTruthDirection.Center;
        }

        /// <summary>
        /// Projects obstacle 3D bounds onto normalized 2D camera viewport coordinates [0, 1].
        /// </summary>
        public Rect GetNormalizedBoundingBox(Camera camera)
        {
            if (camera == null) return Rect.zero;

            Vector3 center = transform.position;
            Vector3 ext = physicalSize * 0.5f;

            Vector3[] corners = new Vector3[8]
            {
                center + new Vector3(-ext.x, -ext.y, -ext.z),
                center + new Vector3(-ext.x, -ext.y,  ext.z),
                center + new Vector3(-ext.x,  ext.y, -ext.z),
                center + new Vector3(-ext.x,  ext.y,  ext.z),
                center + new Vector3( ext.x, -ext.y, -ext.z),
                center + new Vector3( ext.x, -ext.y,  ext.z),
                center + new Vector3( ext.x,  ext.y, -ext.z),
                center + new Vector3( ext.x,  ext.y,  ext.z)
            };

            float minX = float.MaxValue, minY = float.MaxValue;
            float maxX = float.MinValue, maxY = float.MinValue;
            bool anyInFront = false;

            foreach (var corner in corners)
            {
                Vector3 vp = camera.WorldToViewportPoint(corner);
                if (vp.z > 0.1f)
                {
                    anyInFront = true;
                    minX = Mathf.Min(minX, vp.x);
                    minY = Mathf.Min(minY, vp.y);
                    maxX = Mathf.Max(maxX, vp.x);
                    maxY = Mathf.Max(maxY, vp.y);
                }
            }

            if (!anyInFront) return Rect.zero;

            minX = Mathf.Clamp01(minX);
            minY = Mathf.Clamp01(minY);
            maxX = Mathf.Clamp01(maxX);
            maxY = Mathf.Clamp01(maxY);

            return new Rect(minX, minY, Mathf.Max(0.01f, maxX - minX), Mathf.Max(0.01f, maxY - minY));
        }

        protected virtual void OnDrawGizmosSelected()
        {
            Gizmos.color = Color.cyan;
            Gizmos.DrawWireCube(transform.position, physicalSize);
        }
    }
}
