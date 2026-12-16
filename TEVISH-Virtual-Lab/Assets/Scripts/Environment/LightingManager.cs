using UnityEngine;

namespace Tevish.VirtualLab.Environment
{
    public enum LightingPreset
    {
        Daylight,
        Cloudy,
        Indoor,
        LowLight,
        Dark,
        Backlight,
        Shadow,
        Glare
    }

    public enum WeatherPreset
    {
        Clear,
        Cloudy,
        Fog,
        Rain,
        LowVisibility
    }

    public class LightingManager : MonoBehaviour
    {
        public static LightingManager Instance { get; private set; }

        [Header("Light References")]
        [SerializeField] private Light mainDirectionalLight;
        [SerializeField] private Light secondaryFillLight;

        [Header("Active State")]
        [SerializeField] private LightingPreset currentPreset = LightingPreset.Daylight;
        [SerializeField] private WeatherPreset currentWeather = WeatherPreset.Clear;

        public LightingPreset CurrentPreset => currentPreset;
        public WeatherPreset CurrentWeather => currentWeather;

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

            if (mainDirectionalLight == null)
            {
                // Find or create directional light
                Light[] lights = FindObjectsOfType<Light>();
                foreach (var l in lights)
                {
                    if (l.type == LightType.Directional)
                    {
                        mainDirectionalLight = l;
                        break;
                    }
                }

                if (mainDirectionalLight == null)
                {
                    GameObject lightObj = new GameObject("MainDirectionalLight");
                    lightObj.transform.SetParent(transform);
                    mainDirectionalLight = lightObj.AddComponent<Light>();
                    mainDirectionalLight.type = LightType.Directional;
                }
            }

            ApplyLightingPreset(currentPreset);
            ApplyWeatherPreset(currentWeather);
        }

        public void ApplyLightingPreset(LightingPreset preset)
        {
            currentPreset = preset;
            if (mainDirectionalLight == null) return;

            switch (preset)
            {
                case LightingPreset.Daylight:
                    mainDirectionalLight.intensity = 1.2f;
                    mainDirectionalLight.color = new Color(1f, 0.96f, 0.88f);
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(50f, -30f, 0f);
                    RenderSettings.ambientLight = new Color(0.4f, 0.4f, 0.45f);
                    RenderSettings.ambientIntensity = 1.0f;
                    break;

                case LightingPreset.Cloudy:
                    mainDirectionalLight.intensity = 0.6f;
                    mainDirectionalLight.color = new Color(0.85f, 0.88f, 0.92f);
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(65f, 0f, 0f);
                    RenderSettings.ambientLight = new Color(0.5f, 0.52f, 0.55f);
                    RenderSettings.ambientIntensity = 0.8f;
                    break;

                case LightingPreset.Indoor:
                    mainDirectionalLight.intensity = 0.7f;
                    mainDirectionalLight.color = new Color(1f, 0.92f, 0.82f); // Warm fluorescent/LED
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(80f, 45f, 0f);
                    RenderSettings.ambientLight = new Color(0.35f, 0.35f, 0.35f);
                    RenderSettings.ambientIntensity = 0.7f;
                    break;

                case LightingPreset.LowLight:
                    mainDirectionalLight.intensity = 0.15f;
                    mainDirectionalLight.color = new Color(0.6f, 0.65f, 0.8f); // Dusk / dim blue
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(15f, -80f, 0f);
                    RenderSettings.ambientLight = new Color(0.1f, 0.1f, 0.12f);
                    RenderSettings.ambientIntensity = 0.2f;
                    break;

                case LightingPreset.Dark:
                    mainDirectionalLight.intensity = 0.02f;
                    mainDirectionalLight.color = new Color(0.3f, 0.35f, 0.5f); // Night starlight
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(20f, 0f, 0f);
                    RenderSettings.ambientLight = new Color(0.02f, 0.02f, 0.03f);
                    RenderSettings.ambientIntensity = 0.05f;
                    break;

                case LightingPreset.Backlight:
                    // Light shines directly into the player's camera facing z forward
                    mainDirectionalLight.intensity = 1.5f;
                    mainDirectionalLight.color = new Color(1f, 0.95f, 0.85f);
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(10f, 180f, 0f);
                    RenderSettings.ambientLight = new Color(0.2f, 0.2f, 0.2f);
                    RenderSettings.ambientIntensity = 0.4f;
                    break;

                case LightingPreset.Shadow:
                    mainDirectionalLight.intensity = 1.0f;
                    mainDirectionalLight.color = new Color(1f, 0.98f, 0.95f);
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(15f, 90f, 0f); // Low angle side harsh shadows
                    RenderSettings.ambientLight = new Color(0.08f, 0.08f, 0.1f);
                    RenderSettings.ambientIntensity = 0.2f;
                    break;

                case LightingPreset.Glare:
                    mainDirectionalLight.intensity = 2.2f; // Overexposed glare
                    mainDirectionalLight.color = Color.white;
                    mainDirectionalLight.transform.rotation = Quaternion.Euler(25f, 175f, 0f);
                    RenderSettings.ambientLight = new Color(0.6f, 0.6f, 0.6f);
                    RenderSettings.ambientIntensity = 1.5f;
                    break;
            }
        }

        public void ApplyWeatherPreset(WeatherPreset weather)
        {
            currentWeather = weather;

            switch (weather)
            {
                case WeatherPreset.Clear:
                    RenderSettings.fog = false;
                    break;

                case WeatherPreset.Cloudy:
                    RenderSettings.fog = false;
                    break;

                case WeatherPreset.Fog:
                    RenderSettings.fog = true;
                    RenderSettings.fogColor = new Color(0.75f, 0.78f, 0.82f);
                    RenderSettings.fogMode = FogMode.ExponentialSquared;
                    RenderSettings.fogDensity = 0.04f;
                    break;

                case WeatherPreset.Rain:
                    RenderSettings.fog = true;
                    RenderSettings.fogColor = new Color(0.5f, 0.55f, 0.6f);
                    RenderSettings.fogMode = FogMode.Exponential;
                    RenderSettings.fogDensity = 0.02f;
                    break;

                case WeatherPreset.LowVisibility:
                    RenderSettings.fog = true;
                    RenderSettings.fogColor = new Color(0.4f, 0.42f, 0.45f);
                    RenderSettings.fogMode = FogMode.ExponentialSquared;
                    RenderSettings.fogDensity = 0.08f;
                    break;
            }
        }
    }
}
