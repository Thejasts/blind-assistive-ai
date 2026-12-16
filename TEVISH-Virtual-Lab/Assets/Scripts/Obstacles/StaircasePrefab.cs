using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum StairStructureType
    {
        UpStairs,
        DownStairs,
        SingleStep,
        Curb
    }

    /// <summary>
    /// Generates physical stepped structures (ascending flights, descending drops,
    /// curbs, and single steps) for TEVISH StepDetector validation.
    /// </summary>
    public class StaircasePrefab : ObstacleBase
    {
        [Header("Stair Structure")]
        [SerializeField] private StairStructureType structureType = StairStructureType.UpStairs;
        [SerializeField] [Range(1, 12)] private int stepCount = 5;
        [SerializeField] private float stepHeight = 0.16f;
        [SerializeField] private float stepDepth = 0.30f;
        [SerializeField] private float stepWidth = 1.60f;

        private void Start()
        {
            BuildStairStructure();
        }

        public void Configure(StairStructureType type, int count = 5)
        {
            structureType = type;
            stepCount = count;
            BuildStairStructure();
        }

        private void BuildStairStructure()
        {
            // Clear existing step children
            for (int i = transform.childCount - 1; i >= 0; i--)
            {
                DestroyImmediate(transform.GetChild(i).gameObject);
            }

            int count = (structureType == StairStructureType.SingleStep || structureType == StairStructureType.Curb) ? 1 : stepCount;
            string label = structureType switch
            {
                StairStructureType.UpStairs => "stairs up",
                StairStructureType.DownStairs => "stairs down",
                StairStructureType.SingleStep => "step",
                StairStructureType.Curb => "curb",
                _ => "stairs"
            };

            float totalLength = count * stepDepth;
            float totalHeight = count * stepHeight;
            Initialize("stairs_" + GetInstanceID(), LabObstacleType.Stairs, label, new Vector3(stepWidth, totalHeight, totalLength));

            // Generate individual treads
            for (int i = 0; i < count; i++)
            {
                GameObject step = GameObject.CreatePrimitive(PrimitiveType.Cube);
                step.name = $"Step_{i + 1}";
                step.transform.SetParent(transform);

                float yOffset = (structureType == StairStructureType.DownStairs)
                    ? -((i + 1) * stepHeight - (stepHeight * 0.5f))
                    : (i * stepHeight + (stepHeight * 0.5f));

                float zOffset = i * stepDepth + (stepDepth * 0.5f);

                step.transform.localPosition = new Vector3(0f, yOffset, zOffset);
                step.transform.localScale = new Vector3(stepWidth, stepHeight, stepDepth);

                // Alternating shade to test edge contrast
                var renderer = step.GetComponent<Renderer>();
                if (renderer != null)
                {
                    float shade = (i % 2 == 0) ? 0.75f : 0.65f;
                    renderer.material.color = new Color(shade, shade, shade);
                }
            }
        }
    }
}
