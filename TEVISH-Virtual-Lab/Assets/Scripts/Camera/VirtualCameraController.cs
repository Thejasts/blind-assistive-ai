using System;
using UnityEngine;

namespace Tevish.VirtualLab.CameraSystem
{
    /// <summary>
    /// Virtual Camera Controller simulating smartphone camera optics and kinematics for TEVISH testing.
    ///
    /// Configurable parameters:
    ///   - Resolution: 320x320 (TEVISH native model input size)
    ///   - Target FPS: 15 (Standard assistive frame rate)
    ///   - Field of view (FOV): 60° (typical wide smartphone lens)
    ///   - Height: 1.55m (chest/head level for visually impaired smartphone holder)
    ///   - Walking bobbing motion simulation (mimics natural handheld gait sway)
    /// </summary>
    [RequireComponent(typeof(Camera))]
    public class VirtualCameraController : MonoBehaviour
    {
        [Header("Optics Configuration")]
        [SerializeField] private int resolutionWidth = 320;
        [SerializeField] private int resolutionHeight = 320;
        [SerializeField] private int targetFps = 15;
        [SerializeField] [Range(30f, 90f)] private float fieldOfView = 60f;

        [Header("Mount & Kinematics")]
        [SerializeField] private float cameraHeight = 1.55f;
        [SerializeField] private float downwardTiltAngle = 12f; // Slight downward tilt toward walking path
        [SerializeField] private bool enableWalkBobbing = true;
        [SerializeField] private float bobbingFrequency = 1.8f;
        [SerializeField] private float bobbingAmount = 0.035f;

        private Camera virtualCamera;
        private RenderTexture targetRenderTexture;
        private float bobbingTimer = 0f;
        private Vector3 initialLocalPosition;

        public Camera UnityCamera => virtualCamera;
        public RenderTexture TargetTexture => targetRenderTexture;
        public int ResolutionWidth => resolutionWidth;
        public int ResolutionHeight => resolutionHeight;
        public int TargetFps => targetFps;

        private void Awake()
        {
            virtualCamera = GetComponent<Camera>();
            initialLocalPosition = new Vector3(0f, cameraHeight, 0.15f);
            transform.localPosition = initialLocalPosition;
            transform.localRotation = Quaternion.Euler(downwardTiltAngle, 0f, 0f);

            ConfigureCamera();
            InitializeRenderTexture();
        }

        public void ConfigureCamera()
        {
            if (virtualCamera == null) virtualCamera = GetComponent<Camera>();
            virtualCamera.fieldOfView = fieldOfView;
            virtualCamera.nearClipPlane = 0.15f;
            virtualCamera.farClipPlane = 50f;
            virtualCamera.depth = 1;
        }

        private void InitializeRenderTexture()
        {
            if (targetRenderTexture != null)
            {
                targetRenderTexture.Release();
                Destroy(targetRenderTexture);
            }

            targetRenderTexture = new RenderTexture(resolutionWidth, resolutionHeight, 24, RenderTextureFormat.ARGB32)
            {
                filterMode = FilterMode.Bilinear,
                antiAliasing = 1,
                name = "TEVISH_Simulated_Camera_RT"
            };
            targetRenderTexture.Create();

            virtualCamera.targetTexture = targetRenderTexture;
        }

        public void ApplyWalkingMotion(bool isWalking, float speed)
        {
            if (!enableWalkBobbing) return;

            if (isWalking)
            {
                bobbingTimer += Time.deltaTime * bobbingFrequency * (speed > 0f ? speed : 1f);
                float waveSliceX = Mathf.Cos(bobbingTimer * 0.5f);
                float waveSliceY = Mathf.Sin(bobbingTimer);

                float horizontalOffset = waveSliceX * (bobbingAmount * 0.6f);
                float verticalOffset = waveSliceY * bobbingAmount;

                transform.localPosition = initialLocalPosition + new Vector3(horizontalOffset, verticalOffset, 0f);
            }
            else
            {
                bobbingTimer = 0f;
                transform.localPosition = Vector3.Lerp(transform.localPosition, initialLocalPosition, Time.deltaTime * 6f);
            }
        }

        public void SetResolution(int width, int height)
        {
            resolutionWidth = width;
            resolutionHeight = height;
            InitializeRenderTexture();
        }

        public void SetFps(int fps)
        {
            targetFps = Mathf.Clamp(fps, 1, 60);
        }

        public void SetFov(float fov)
        {
            fieldOfView = Mathf.Clamp(fov, 30f, 90f);
            if (virtualCamera != null) virtualCamera.fieldOfView = fieldOfView;
        }

        public void SetCameraHeight(float height)
        {
            cameraHeight = height;
            initialLocalPosition = new Vector3(0f, cameraHeight, 0.15f);
            transform.localPosition = initialLocalPosition;
        }

        private void OnDestroy()
        {
            if (targetRenderTexture != null)
            {
                targetRenderTexture.Release();
                Destroy(targetRenderTexture);
                targetRenderTexture = null;
            }
        }
    }
}
