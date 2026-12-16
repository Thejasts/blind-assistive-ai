using System;
using UnityEngine;
using Tevish.VirtualLab.Environment;
using Tevish.VirtualLab.Obstacles;

namespace Tevish.VirtualLab.Scenarios
{
    [Serializable]
    public class ScenarioDefinition
    {
        public string scenarioId;
        public string scenarioName;
        public EnvironmentType environmentType;
        public LightingPreset lightingPreset;
        public WeatherPreset weatherPreset = WeatherPreset.Clear;
        
        [Header("Primary Target")]
        public ObstacleType primaryObstacle;
        public ObstacleDirection expectedDirection;
        public float spawnDistance = 4.0f; // meters from player
        public float walkingSpeed = 1.0f;  // player walking speed m/s
        public MovementState obstacleMovement = MovementState.Stationary;
        public float obstacleSpeed = 0f;

        [Header("Secondary Obstacles")]
        public bool hasSecondaryObstacle = false;
        public ObstacleType secondaryObstacle = ObstacleType.None;
        public ObstacleDirection secondaryDirection = ObstacleDirection.Right;
        public float secondaryDistance = 6.0f;

        [Header("Evaluation Criteria")]
        public string expectedDetectionName;
        public float distanceTolerance = 1.0f; // acceptable distance delta (+-1m)
        public float maxAcceptableLatencyMs = 250f;
        public bool expectWarning = true;
        public string description;

        public ScenarioDefinition(
            string id,
            string name,
            EnvironmentType env,
            LightingPreset light,
            ObstacleType obstacle,
            ObstacleDirection direction,
            float dist,
            float speed = 1.0f,
            MovementState move = MovementState.Stationary,
            bool warning = true,
            string desc = "")
        {
            scenarioId = id;
            scenarioName = name;
            environmentType = env;
            lightingPreset = light;
            primaryObstacle = obstacle;
            expectedDirection = direction;
            spawnDistance = dist;
            walkingSpeed = speed;
            obstacleMovement = move;
            expectWarning = warning;
            description = desc;
            expectedDetectionName = obstacle.ToString();
        }
    }
}
