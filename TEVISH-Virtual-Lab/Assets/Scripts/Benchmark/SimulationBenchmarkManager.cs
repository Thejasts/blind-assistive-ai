using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using UnityEngine;
using Tevish.VirtualLab.Obstacles;
using Tevish.VirtualLab.Scenarios;

namespace Tevish.VirtualLab.Benchmark
{
    [Serializable]
    public class BenchmarkRecord
    {
        public string scenarioId;
        public long timestampMs;
        public string groundTruthObject;
        public float groundTruthDistance;
        public string groundTruthDirection;
        public string tevishDetection;
        public float tevishDistance;
        public string tevishDirection;
        public float latencyMs;
        public bool isDetectionCorrect;
        public bool isDirectionCorrect;
        public float distanceErrorMeters;
        public bool isFalsePositive;
        public bool isFalseNegative;
    }

    public class SimulationBenchmarkManager : MonoBehaviour
    {
        public static SimulationBenchmarkManager Instance { get; private set; }

        [Header("State")]
        [SerializeField] private List<BenchmarkRecord> benchmarkRecords = new List<BenchmarkRecord>();

        public IReadOnlyList<BenchmarkRecord> Records => benchmarkRecords;

        public event Action<BenchmarkRecord> OnRecordAdded;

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
        }

        public void RecordEvaluation(
            string scenarioId,
            string gtObject,
            float gtDistance,
            string gtDirection,
            string detectedObject,
            float detectedDistance,
            string detectedDirection,
            float latencyMs)
        {
            var record = new BenchmarkRecord
            {
                scenarioId = scenarioId,
                timestampMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
                groundTruthObject = gtObject,
                groundTruthDistance = gtDistance,
                groundTruthDirection = gtDirection,
                tevishDetection = detectedObject,
                tevishDistance = detectedDistance,
                tevishDirection = detectedDirection,
                latencyMs = latencyMs
            };

            bool gtHasObject = !string.IsNullOrEmpty(gtObject) && gtObject.ToLowerInvariant() != "none";
            bool detHasObject = !string.IsNullOrEmpty(detectedObject) && detectedObject.ToLowerInvariant() != "none";

            if (gtHasObject && detHasObject)
            {
                record.isDetectionCorrect = string.Equals(gtObject, detectedObject, StringComparison.OrdinalIgnoreCase);
                record.isDirectionCorrect = string.Equals(gtDirection, detectedDirection, StringComparison.OrdinalIgnoreCase);
                record.distanceErrorMeters = Mathf.Abs(gtDistance - detectedDistance);
                record.isFalsePositive = false;
                record.isFalseNegative = false;
            }
            else if (!gtHasObject && detHasObject)
            {
                // Hallucinated obstacle
                record.isDetectionCorrect = false;
                record.isDirectionCorrect = false;
                record.distanceErrorMeters = 0f;
                record.isFalsePositive = true;
                record.isFalseNegative = false;
            }
            else if (gtHasObject && !detHasObject)
            {
                // Missed obstacle
                record.isDetectionCorrect = false;
                record.isDirectionCorrect = false;
                record.distanceErrorMeters = gtDistance;
                record.isFalsePositive = false;
                record.isFalseNegative = true;
            }
            else
            {
                // Neither had an object (True negative)
                record.isDetectionCorrect = true;
                record.isDirectionCorrect = true;
                record.distanceErrorMeters = 0f;
                record.isFalsePositive = false;
                record.isFalseNegative = false;
            }

            benchmarkRecords.Add(record);
            OnRecordAdded?.Invoke(record);
        }

        public string GenerateMarkdownReport()
        {
            if (benchmarkRecords.Count == 0)
            {
                return "# TEVISH BENCHMARK REPORT\n\nNo records recorded yet.\n";
            }

            int total = benchmarkRecords.Count;
            int correctDetections = 0;
            int correctDirections = 0;
            int falsePositives = 0;
            int falseNegatives = 0;
            float totalDistError = 0f;
            int evaluatedDistancesCount = 0;
            float totalLatency = 0f;
            float worstLatency = 0f;

            foreach (var r in benchmarkRecords)
            {
                if (r.isDetectionCorrect) correctDetections++;
                if (r.isDirectionCorrect) correctDirections++;
                if (r.isFalsePositive) falsePositives++;
                if (r.isFalseNegative) falseNegatives++;
                if (!r.isFalsePositive && !r.isFalseNegative)
                {
                    totalDistError += r.distanceErrorMeters;
                    evaluatedDistancesCount++;
                }
                totalLatency += r.latencyMs;
                if (r.latencyMs > worstLatency) worstLatency = r.latencyMs;
            }

            float detAccuracy = (float)correctDetections / total * 100f;
            float dirAccuracy = (float)correctDirections / total * 100f;
            float meanDistError = evaluatedDistancesCount > 0 ? (totalDistError / evaluatedDistancesCount) : 0f;
            float avgLatency = totalLatency / total;
            float fpRate = (float)falsePositives / total * 100f;
            float fnRate = (float)falseNegatives / total * 100f;

            var sb = new StringBuilder();
            sb.AppendLine("# TEVISH VIRTUAL LAB BENCHMARK REPORT");
            sb.AppendLine();
            sb.AppendLine($"- **Total Scenarios Evaluated**: {total}");
            sb.AppendLine($"- **Object Detection Accuracy**: {detAccuracy:F1}% ({correctDetections}/{total})");
            sb.AppendLine($"- **Direction Accuracy**: {dirAccuracy:F1}% ({correctDirections}/{total})");
            sb.AppendLine($"- **Distance Mean Absolute Error**: {meanDistError:F2} m");
            sb.AppendLine($"- **Average Perception Latency**: {avgLatency:F1} ms (Worst: {worstLatency:F1} ms)");
            sb.AppendLine($"- **False Positive Rate**: {fpRate:F1}% ({falsePositives} occurrences)");
            sb.AppendLine($"- **False Negative Rate**: {fnRate:F1}% ({falseNegatives} occurrences)");
            sb.AppendLine();
            sb.AppendLine("### Detailed Execution Log");
            sb.AppendLine();
            sb.AppendLine("| Scenario | Ground Truth | TEVISH Detection | GT Dist | Est Dist | Error | Direction GT/Est | Latency | Result |");
            sb.AppendLine("|---|---|---|---|---|---|---|---|---|");

            foreach (var r in benchmarkRecords)
            {
                string outcome = r.isDetectionCorrect && r.isDirectionCorrect ? "PASS" : "FAIL";
                sb.AppendLine($"| {r.scenarioId} | {r.groundTruthObject} | {r.tevishDetection} | {r.groundTruthDistance:F1}m | {r.tevishDistance:F1}m | {r.distanceErrorMeters:F2}m | {r.groundTruthDirection}/{r.tevishDirection} | {r.latencyMs:F0}ms | {outcome} |");
            }

            return sb.ToString();
        }

        public void ExportReportToFile(string destinationPath = null)
        {
            if (string.IsNullOrEmpty(destinationPath))
            {
                string timestamp = DateTime.Now.ToString("yyyyMMdd_HHmmss");
                destinationPath = Path.Combine(Application.dataPath, "..", $"TEVISH_Benchmark_{timestamp}.md");
            }

            string content = GenerateMarkdownReport();
            File.WriteAllText(destinationPath, content);
            Debug.Log($"[SimulationBenchmarkManager] Exported benchmark report to {destinationPath}");
        }

        public void Clear()
        {
            benchmarkRecords.Clear();
        }
    }
}
