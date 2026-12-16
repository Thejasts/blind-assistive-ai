using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum PotholeSeverity
    {
        SmallShallow,
        MediumStandard,
        LargeDeep
    }

    /// <summary>
    /// Generates physical ground-plane road surface depressions to test TEVISH's
    /// PotholeDetector rim contrast and dark patch heuristics.
    /// </summary>
    public class PotholePrefab : ObstacleBase
    {
        [Header("Pothole Geometry")]
        [SerializeField] private PotholeSeverity severity = PotholeSeverity.MediumStandard;
        [SerializeField] [Range(0.2f, 1.5f)] private float diameter = 0.65f;
        [SerializeField] [Range(0.02f, 0.25f)] private float depth = 0.08f;

        private void Start()
        {
            isDynamic = false;
            Initialize("pothole_" + GetInstanceID(), LabObstacleType.Pothole, "pothole", new Vector3(diameter, depth, diameter));
            GenerateDepressionVisual();
        }

        public void Configure(PotholeSeverity newSeverity, float newDiameter, float newDepth)
        {
            severity = newSeverity;
            diameter = newDiameter;
            depth = newDepth;
            Initialize("pothole_" + GetInstanceID(), LabObstacleType.Pothole, "pothole", new Vector3(diameter, depth, diameter));
            GenerateDepressionVisual();
        }

        private void GenerateDepressionVisual()
        {
            // Position depression slightly flush with road surface
            transform.localScale = new Vector3(diameter, depth, diameter);

            // Dark cavity material styling
            var renderer = GetComponentInChildren<Renderer>();
            if (renderer != null)
            {
                renderer.material.color = new Color(0.08f, 0.08f, 0.09f, 1.0f); // High contrast dark cavity
            }
        }
    }
}
