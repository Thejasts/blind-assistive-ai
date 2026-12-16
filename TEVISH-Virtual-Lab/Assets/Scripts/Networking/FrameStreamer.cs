using System;
using System.Collections;
using System.IO;
using System.Net;
using System.Threading;
using UnityEngine;
using Tevish.VirtualLab.Camera;

namespace Tevish.VirtualLab.Networking
{
    public class FrameStreamer : MonoBehaviour
    {
        public static FrameStreamer Instance { get; private set; }

        [Header("Streaming Configuration")]
        [SerializeField] private int httpPort = 8088;
        [SerializeField] private bool autoStartServer = true;
        [SerializeField] private int jpegQuality = 80;

        [Header("Frame Recording")]
        [SerializeField] private bool recordFramesToDisk = false;
        [SerializeField] private string recordDirectory = "Recordings";
        [SerializeField] private int maxRecordedFrames = 300;

        [Header("References")]
        [SerializeField] private VirtualCameraController cameraController;

        private HttpListener httpListener;
        private Thread listenerThread;
        private bool isRunning = false;
        private byte[] latestJpegBytes;
        private readonly object frameLock = new object();
        private int recordedCount = 0;
        private long totalFramesStreamed = 0;

        public bool IsRunning => isRunning;
        public long TotalFramesStreamed => totalFramesStreamed;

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

            if (cameraController == null)
            {
                cameraController = FindObjectOfType<VirtualCameraController>();
            }
        }

        private void Start()
        {
            if (cameraController != null)
            {
                cameraController.OnFrameCaptured += HandleFrameCaptured;
            }

            if (autoStartServer)
            {
                StartHttpServer();
            }
        }

        private void OnDestroy()
        {
            StopHttpServer();
            if (cameraController != null)
            {
                cameraController.OnFrameCaptured -= HandleFrameCaptured;
            }
        }

        public void StartHttpServer()
        {
            if (isRunning) return;

            try
            {
                httpListener = new HttpListener();
                httpListener.Prefixes.Add($"http://*:{httpPort}/");
                httpListener.Start();
                isRunning = true;

                listenerThread = new Thread(ListenLoop);
                listenerThread.IsBackground = true;
                listenerThread.Start();

                Debug.Log($"[FrameStreamer] HTTP Frame Server listening on http://127.0.0.1:{httpPort}/frame");
            }
            catch (Exception ex)
            {
                Debug.LogWarning($"[FrameStreamer] Failed to bind wildcard HTTP listener, trying localhost: {ex.Message}");
                try
                {
                    httpListener = new HttpListener();
                    httpListener.Prefixes.Add($"http://localhost:{httpPort}/");
                    httpListener.Prefixes.Add($"http://127.0.0.1:{httpPort}/");
                    httpListener.Start();
                    isRunning = true;

                    listenerThread = new Thread(ListenLoop);
                    listenerThread.IsBackground = true;
                    listenerThread.Start();

                    Debug.Log($"[FrameStreamer] HTTP Frame Server listening on http://127.0.0.1:{httpPort}/frame");
                }
                catch (Exception e2)
                {
                    Debug.LogError($"[FrameStreamer] Could not start HTTP Frame Server: {e2.Message}");
                }
            }
        }

        public void StopHttpServer()
        {
            isRunning = false;
            try
            {
                httpListener?.Stop();
                httpListener?.Close();
            }
            catch { }
            httpListener = null;
        }

        private void HandleFrameCaptured(Texture2D frameTexture)
        {
            if (frameTexture == null) return;

            byte[] bytes = frameTexture.EncodeToJPG(jpegQuality);
            lock (frameLock)
            {
                latestJpegBytes = bytes;
            }
            totalFramesStreamed++;

            if (recordFramesToDisk && recordedCount < maxRecordedFrames)
            {
                SaveFrameToDisk(bytes, recordedCount);
                recordedCount++;
            }
        }

        private void SaveFrameToDisk(byte[] bytes, int index)
        {
            try
            {
                string dirPath = Path.Combine(Application.dataPath, "..", recordDirectory);
                if (!Directory.Exists(dirPath))
                {
                    Directory.CreateDirectory(dirPath);
                }
                string filePath = Path.Combine(dirPath, $"frame_{index:D5}.jpg");
                File.WriteAllBytes(filePath, bytes);
            }
            catch (Exception ex)
            {
                Debug.LogWarning($"[FrameStreamer] Error saving frame to disk: {ex.Message}");
            }
        }

        private void ListenLoop()
        {
            while (isRunning && httpListener != null && httpListener.IsListening)
            {
                try
                {
                    HttpListenerContext context = httpListener.GetContext();
                    ThreadPool.QueueUserWorkItem((state) => HandleRequest(context));
                }
                catch (HttpListenerException)
                {
                    // Server stopping
                    break;
                }
                catch (Exception ex)
                {
                    Debug.LogWarning($"[FrameStreamer] Request error: {ex.Message}");
                }
            }
        }

        private void HandleRequest(HttpListenerContext context)
        {
            try
            {
                string path = context.Request.Url.AbsolutePath.ToLowerInvariant();

                if (path == "/frame" || path == "/frame.jpg")
                {
                    byte[] data = null;
                    lock (frameLock)
                    {
                        data = latestJpegBytes;
                    }

                    if (data != null && data.Length > 0)
                    {
                        context.Response.ContentType = "image/jpeg";
                        context.Response.ContentLength64 = data.Length;
                        context.Response.AddHeader("Cache-Control", "no-cache, no-store, must-revalidate");
                        context.Response.OutputStream.Write(data, 0, data.Length);
                    }
                    else
                    {
                        context.Response.StatusCode = (int)HttpStatusCode.ServiceUnavailable;
                    }
                }
                else if (path == "/status")
                {
                    string statusJson = $"{{\"status\":\"OK\",\"streamedFrames\":{totalFramesStreamed},\"fps\":15}}";
                    byte[] data = System.Text.Encoding.UTF8.GetBytes(statusJson);
                    context.Response.ContentType = "application/json";
                    context.Response.ContentLength64 = data.Length;
                    context.Response.OutputStream.Write(data, 0, data.Length);
                }
                else
                {
                    context.Response.StatusCode = (int)HttpStatusCode.NotFound;
                }
            }
            catch
            {
                // Client disconnected
            }
            finally
            {
                try { context.Response.Close(); } catch { }
            }
        }
    }
}
