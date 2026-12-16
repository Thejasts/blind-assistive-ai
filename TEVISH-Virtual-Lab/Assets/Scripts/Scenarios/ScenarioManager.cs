using System.Collections;
using System.Collections.Generic;
using UnityEngine;
using Tevish.VirtualLab.Environment;
using Tevish.VirtualLab.Obstacles;
using Tevish.VirtualLab.Player;

namespace Tevish.VirtualLab.Scenarios
{
    public class ScenarioManager : MonoBehaviour
    {
        public static ScenarioManager Instance { get; private set; }

        [Header("Scenario Control")]
        [SerializeField] private int activeScenarioIndex = 0;
        [SerializeField] private int randomSeed = 42;
        [SerializeField] private bool autoAdvance = false;
        [SerializeField] private float scenarioDurationSeconds = 5.0f;

        [Header("References")]
        [SerializeField] private EnvironmentBuilder environmentBuilder;
        [SerializeField] private LightingManager lightingManager;
        [SerializeField] private VirtualWalker virtualWalker;
        [SerializeField] private Transform obstacleSpawnRoot;

        private List<ScenarioDefinition> scenarioLibrary = new List<ScenarioDefinition>();
        private GameObject currentSpawnedObstacle;
        private GameObject secondarySpawnedObstacle;
        private Coroutine autoAdvanceCoroutine;

        public ScenarioDefinition CurrentScenario =>
            (activeScenarioIndex >= 0 && activeScenarioIndex < scenarioLibrary.Count) 
                ? scenarioLibrary[activeScenarioIndex] 
                : null;

        public int TotalScenarios => scenarioLibrary.Count;
        public int CurrentIndex => activeScenarioIndex;

        private void Awake()
        {
            if (Instance == null)
            {
                Instance = this;
            }
            else
            {
                Destroy(gameObject);
                return;
            }

            if (obstacleSpawnRoot == null)
            {
                obstacleSpawnRoot = new GameObject("Scenario_Obstacles").transform;
            }

            BuildScenarioLibrary();
        }

        private void Start()
        {
            if (scenarioLibrary.Count > 0)
            {
                LoadScenario(activeScenarioIndex);
            }
        }

        private void BuildScenarioLibrary()
        {
            scenarioLibrary.Clear();

            // Scenario A — Clear Path
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_A", "Clear Path", EnvironmentType.Outdoor, LightingPreset.Daylight,
                ObstacleType.None, ObstacleDirection.Center, 0f, 1.2f, MovementState.Stationary,
                false, "Clear sidewalk ahead. Expect no obstacle warnings."
            ));

            // Scenario B — Center Obstacle
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_B", "Center Obstacle", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Box, ObstacleDirection.Center, 3.5f, 1.0f, MovementState.Stationary,
                true, "Box placed in center walking path. Expect obstacle warning ahead."
            ));

            // Scenario C — Left Obstacle
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_C", "Left Obstacle", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Chair, ObstacleDirection.Left, 2.5f, 1.0f, MovementState.Stationary,
                true, "Chair placed on left. Expect directional guidance: move right or avoid left."
            ));

            // Scenario D — Right Obstacle
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_D", "Right Obstacle", EnvironmentType.Outdoor, LightingPreset.Daylight,
                ObstacleType.TrashBin, ObstacleDirection.Right, 3.0f, 1.0f, MovementState.Stationary,
                true, "Trash bin on right path edge. Expect directional guidance."
            ));

            // Scenario E — Approaching Person
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_E", "Approaching Person", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Person, ObstacleDirection.Center, 6.0f, 1.0f, MovementState.Approaching,
                true, "Pedestrian walking toward user. Tests temporal tracking and approaching logic."
            ));

            // Scenario F — Approaching Vehicle
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_F", "Approaching Vehicle", EnvironmentType.Outdoor, LightingPreset.Daylight,
                ObstacleType.Vehicle, ObstacleDirection.Center, 12.0f, 1.0f, MovementState.Approaching,
                true, "Vehicle moving forward at 5 m/s. Tests priority vehicle override."
            ));

            // Scenario G — Pothole
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_G", "Pothole Detection", EnvironmentType.Outdoor, LightingPreset.Daylight,
                ObstacleType.Pothole, ObstacleDirection.Center, 3.2f, 0.8f, MovementState.Stationary,
                true, "Cavity / pothole in road surface ahead. Tests pothole detection."
            ));

            // Scenario H — Stairs
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_H", "Stairs Ahead", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Stairs, ObstacleDirection.Center, 4.0f, 0.8f, MovementState.Stationary,
                true, "Ascending staircase directly ahead. Tests stair perception."
            ));

            // Scenario I — Door
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_I", "Closed Door", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Door, ObstacleDirection.Center, 3.0f, 0.8f, MovementState.Stationary,
                true, "Closed corridor door ahead with handle. Tests door perception."
            ));

            // Scenario J — OCR Sign
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_J", "OCR Text Sign", EnvironmentType.Indoor, LightingPreset.Indoor,
                ObstacleType.Wall, ObstacleDirection.Center, 2.0f, 0.5f, MovementState.Stationary,
                false, "Readable sign 'EXIT' at 2.0m. Benchmarks OCR extraction."
            ));

            // Scenario K — Multiple Obstacles
            var scenK = new ScenarioDefinition(
                "SCENARIO_K", "Multiple Obstacles", EnvironmentType.Outdoor, LightingPreset.Daylight,
                ObstacleType.Person, ObstacleDirection.Left, 3.0f, 1.0f, MovementState.Stationary,
                true, "Person on left + vehicle on right. Tests PriorityEngine arbitration."
            );
            scenK.hasSecondaryObstacle = true;
            scenK.secondaryObstacle = ObstacleType.Vehicle;
            scenK.secondaryDirection = ObstacleDirection.Right;
            scenK.secondaryDistance = 5.0f;
            scenarioLibrary.Add(scenK);

            // Scenario L — Low Light Performance
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_L", "Low Light Degradation", EnvironmentType.Outdoor, LightingPreset.LowLight,
                ObstacleType.Person, ObstacleDirection.Center, 3.5f, 0.8f, MovementState.Stationary,
                true, "Night/dim lighting condition. Tests perception robustness in poor illumination."
            ));

            // Scenario M — False Positive Test
            scenarioLibrary.Add(new ScenarioDefinition(
                "SCENARIO_M", "False Positive Test", EnvironmentType.Outdoor, LightingPreset.Glare,
                ObstacleType.None, ObstacleDirection.Center, 0f, 1.0f, MovementState.Stationary,
                false, "Harsh sun glare on empty path. Tests suppression of false positive alarms."
            ));
        }

        public void LoadScenario(int index)
        {
            if (index < 0 || index >= scenarioLibrary.Count) return;

            activeScenarioIndex = index;
            ScenarioDefinition scenario = scenarioLibrary[index];

            // 1. Configure Environment
            if (environmentBuilder != null)
            {
                environmentBuilder.BuildEnvironment(scenario.environmentType);
            }

            // 2. Configure Lighting
            if (lightingManager != null)
            {
                lightingManager.ApplyLightingPreset(scenario.lightingPreset);
                lightingManager.ApplyWeatherPreset(scenario.weatherPreset);
            }

            // 3. Reset Player Position
            if (virtualWalker != null)
            {
                virtualWalker.transform.position = Vector3.zero;
                virtualWalker.transform.rotation = Quaternion.identity;
                virtualWalker.SetWalkingSpeed(scenario.walkingSpeed);
            }

            // 4. Spawn Obstacles
            SpawnScenarioObstacles(scenario);

            Debug.Log($"[ScenarioManager] Loaded {scenario.scenarioId}: {scenario.scenarioName}");
        }

        public void NextScenario()
        {
            int next = (activeScenarioIndex + 1) % scenarioLibrary.Count;
            LoadScenario(next);
        }

        public void PreviousScenario()
        {
            int prev = (activeScenarioIndex - 1 + scenarioLibrary.Count) % scenarioLibrary.Count;
            LoadScenario(prev);
        }

        public void RestartCurrentScenario()
        {
            LoadScenario(activeScenarioIndex);
        }

        public void SetAutoAdvance(bool enabled, float duration = 5.0f)
        {
            autoAdvance = enabled;
            scenarioDurationSeconds = duration;
            if (autoAdvanceCoroutine != null)
            {
                StopCoroutine(autoAdvanceCoroutine);
                autoAdvanceCoroutine = null;
            }

            if (autoAdvance)
            {
                autoAdvanceCoroutine = StartCoroutine(AutoAdvanceLoop());
            }
        }

        private IEnumerator AutoAdvanceLoop()
        {
            while (autoAdvance)
            {
                yield return new WaitForSeconds(scenarioDurationSeconds);
                NextScenario();
            }
        }

        private void SpawnScenarioObstacles(ScenarioDefinition scenario)
        {
            // Clear existing spawned obstacles
            if (currentSpawnedObstacle != null) Destroy(currentSpawnedObstacle);
            if (secondarySpawnedObstacle != null) Destroy(secondarySpawnedObstacle);

            if (scenario.primaryObstacle != ObstacleType.None)
            {
                Vector3 spawnPos = CalculateSpawnPosition(scenario.expectedDirection, scenario.spawnDistance);
                currentSpawnedObstacle = InstantiateObstacle(scenario.primaryObstacle, spawnPos, scenario.obstacleMovement);
            }

            if (scenario.hasSecondaryObstacle && scenario.secondaryObstacle != ObstacleType.None)
            {
                Vector3 secPos = CalculateSpawnPosition(scenario.secondaryDirection, scenario.secondaryDistance);
                secondarySpawnedObstacle = InstantiateObstacle(scenario.secondaryObstacle, secPos, MovementState.Stationary);
            }
        }

        private Vector3 CalculateSpawnPosition(ObstacleDirection dir, float distance)
        {
            float xOffset = 0f;
            switch (dir)
            {
                case ObstacleDirection.Left:
                    xOffset = -1.2f;
                    break;
                case ObstacleDirection.Right:
                    xOffset = 1.2f;
                    break;
                case ObstacleDirection.Center:
                default:
                    xOffset = 0f;
                    break;
            }
            return new Vector3(xOffset, 0, distance);
        }

        private GameObject InstantiateObstacle(ObstacleType type, Vector3 position, MovementState moveState)
        {
            GameObject obj = null;

            switch (type)
            {
                case ObstacleType.Person:
                    obj = GameObject.CreatePrimitive(PrimitiveType.Capsule);
                    obj.name = "Simulated_Person";
                    obj.transform.position = position + new Vector3(0, 0.9f, 0);
                    obj.transform.localScale = new Vector3(0.5f, 0.9f, 0.5f);
                    obj.GetComponent<Renderer>().material.color = new Color(0.18f, 0.35f, 0.72f);
                    var ped = obj.AddComponent<PedestrianController>();
                    ped.SetBehavior(moveState == MovementState.Approaching ? PedestrianBehavior.WalkingTowardUser : PedestrianBehavior.Stationary);
                    break;

                case ObstacleType.Vehicle:
                    obj = GameObject.CreatePrimitive(PrimitiveType.Cube);
                    obj.name = "Simulated_Vehicle";
                    obj.transform.position = position + new Vector3(0, 0.75f, 0);
                    obj.transform.localScale = new Vector3(1.8f, 1.5f, 4.2f);
                    obj.GetComponent<Renderer>().material.color = new Color(0.85f, 0.15f, 0.15f); // Red car
                    var veh = obj.AddComponent<VehicleController>();
                    veh.SetBehavior(moveState == MovementState.Approaching ? VehicleBehavior.ApproachHeadOn : VehicleBehavior.Stationary);
                    break;

                case ObstacleType.Pothole:
                    obj = new GameObject("Simulated_Pothole");
                    obj.transform.position = position;
                    var pothole = obj.AddComponent<PotholePrefab>();
                    pothole.SetDimensions(0.6f, 0.12f);
                    break;

                case ObstacleType.Stairs:
                    obj = new GameObject("Simulated_Stairs");
                    obj.transform.position = position;
                    var stairs = obj.AddComponent<StaircasePrefab>();
                    stairs.SetStairType(StairType.UpStairs, 6, 1.4f, 0.28f, 0.16f);
                    break;

                case ObstacleType.Door:
                    obj = new GameObject("Simulated_Door");
                    obj.transform.position = position;
                    var door = obj.AddComponent<DoorPrefab>();
                    door.SetDoorState(DoorState.Closed);
                    break;

                case ObstacleType.Chair:
                case ObstacleType.Table:
                case ObstacleType.Box:
                case ObstacleType.TrashBin:
                default:
                    obj = GameObject.CreatePrimitive(PrimitiveType.Cube);
                    obj.name = $"Simulated_{type}";
                    obj.transform.position = position + new Vector3(0, 0.4f, 0);
                    obj.transform.localScale = new Vector3(0.8f, 0.8f, 0.8f);
                    obj.GetComponent<Renderer>().material.color = new Color(0.7f, 0.45f, 0.2f);
                    var obs = obj.AddComponent<ObstacleBase>();
                    obs.ObstacleType = type;
                    break;
            }

            if (obj != null && obstacleSpawnRoot != null)
            {
                obj.transform.SetParent(obstacleSpawnRoot, true);
            }

            return obj;
        }
    }
}
