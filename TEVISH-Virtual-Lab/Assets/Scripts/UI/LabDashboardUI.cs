using UnityEngine;
using UnityEngine.UI;
using Tevish.VirtualLab.Benchmark;
using Tevish.VirtualLab.Camera;
using Tevish.VirtualLab.Networking;
using Tevish.VirtualLab.Obstacles;
using Tevish.VirtualLab.Scenarios;

namespace Tevish.VirtualLab.UI
{
    public class LabDashboardUI : MonoBehaviour
    {
        [Header("UI Text Displays")]
        [SerializeField] private Text titleText;
        [SerializeField] private Text environmentText;
        [SerializeField] private Text scenarioText;
        [SerializeField] private Text telemetryText;
        [SerializeField] private Text groundTruthText;
        [SerializeField] private Text tevishResultText;
        [SerializeField] private Text outcomeText;

        [Header("Buttons")]
        [SerializeField] private Button pauseButton;
        [SerializeField] private Button restartButton;
        [SerializeField] private Button nextButton;
        [SerializeField] private Button prevButton;
        [SerializeField] private Button exportReportButton;

        [Header("Debug Settings")]
        [SerializeField] private bool showDebugOverlay = true;

        private bool isPaused = false;
        private float scenarioTimer = 0f;

        private void Start()
        {
            if (pauseButton != null) pauseButton.onClick.AddListener(TogglePause);
            if (restartButton != null) restartButton.onClick.AddListener(RestartScenario);
            if (nextButton != null) nextButton.onClick.AddListener(NextScenario);
            if (prevButton != null) prevButton.onClick.AddListener(PreviousScenario);
            if (exportReportButton != null) exportReportButton.onClick.AddListener(ExportReport);
        }

        private void Update()
        {
            if (!isPaused)
            {
                scenarioTimer += Time.deltaTime;
            }

            UpdateDisplay();
        }

        private void UpdateDisplay()
        {
            var sm = ScenarioManager.Instance;
            if (sm == null) return;

            var curr = sm.CurrentScenario;
            if (curr != null)
            {
                if (environmentText != null)
                    environmentText.text = $"Environment: {curr.environmentType} ({curr.lightingPreset})";

                if (scenarioText != null)
                    scenarioText.text = $"Scenario: [{curr.scenarioId}] {curr.scenarioName}";

                int mins = Mathf.FloorToInt(scenarioTimer / 60f);
                int secs = Mathf.FloorToInt(scenarioTimer % 60f);
                float fps = 1.0f / Mathf.Max(0.001f, Time.smoothDeltaTime);

                long streamed = FrameStreamer.Instance != null ? FrameStreamer.Instance.TotalFramesStreamed : 0;

                if (telemetryText != null)
                    telemetryText.text = $"FPS: {fps:F0} | Time: {mins:D2}:{secs:D2} | Frames: {streamed}";

                // Ground Truth
                ObstacleBase primaryObs = FindObjectOfType<ObstacleBase>();
                if (primaryObs != null && primaryObs.ObstacleType != ObstacleType.None)
                {
                    if (groundTruthText != null)
                        groundTruthText.text = $"Ground Truth: {primaryObs.ObstacleType} | {primaryObs.DistanceMeters:F1}m | {primaryObs.Direction}";
                }
                else
                {
                    if (groundTruthText != null)
                        groundTruthText.text = "Ground Truth: None | 0.0m | Clear Path";
                }
            }
        }

        public void DisplayTevishResult(string detection, float distance, string direction, bool pass)
        {
            if (tevishResultText != null)
            {
                tevishResultText.text = $"TEVISH: {detection} | {distance:F1}m | {direction}";
            }
            if (outcomeText != null)
            {
                outcomeText.text = pass ? "Result: PASS" : "Result: FAIL";
                outcomeText.color = pass ? Color.green : Color.red;
            }
        }

        private void TogglePause()
        {
            isPaused = !isPaused;
            Time.timeScale = isPaused ? 0f : 1f;
            if (pauseButton != null)
            {
                Text btnText = pauseButton.GetComponentInChildren<Text>();
                if (btnText != null)
                {
                    btnText.text = isPaused ? "Resume" : "Pause";
                }
            }
        }

        private void RestartScenario()
        {
            scenarioTimer = 0f;
            ScenarioManager.Instance?.RestartCurrentScenario();
        }

        private void NextScenario()
        {
            scenarioTimer = 0f;
            ScenarioManager.Instance?.NextScenario();
        }

        private void PreviousScenario()
        {
            scenarioTimer = 0f;
            ScenarioManager.Instance?.PreviousScenario();
        }

        private void ExportReport()
        {
            SimulationBenchmarkManager.Instance?.ExportReportToFile();
        }
    }
}
