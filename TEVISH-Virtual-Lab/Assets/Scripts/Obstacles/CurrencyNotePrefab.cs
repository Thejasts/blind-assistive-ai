using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum CurrencyDenomination
    {
        INR_10,
        INR_20,
        INR_50,
        INR_100,
        INR_200,
        INR_500
    }

    [RequireComponent(typeof(ObstacleBase))]
    public class CurrencyNotePrefab : MonoBehaviour
    {
        [Header("Banknote Configuration")]
        [SerializeField] private CurrencyDenomination denomination = CurrencyDenomination.INR_500;
        [SerializeField] private bool isFolded = false;
        [SerializeField] private float rotationAngle = 0f;

        private ObstacleBase obstacleBase;
        private Renderer noteRenderer;
        private TextMesh noteValueText;

        private void Awake()
        {
            obstacleBase = GetComponent<ObstacleBase>();
            obstacleBase.ObstacleType = ObstacleType.Box; // General small target
            BuildNoteGeometry();
        }

        public void Configure(CurrencyDenomination denom, bool folded, float rotAngle)
        {
            denomination = denom;
            isFolded = folded;
            rotationAngle = rotAngle;
            UpdateAppearance();
        }

        private void BuildNoteGeometry()
        {
            // Standard Indian Rupee Note Aspect Ratio approx ~150mm x 66mm = 0.15m x 0.066m
            float width = 0.15f;
            float height = 0.066f;
            if (isFolded) width *= 0.5f;

            GameObject quad = GameObject.CreatePrimitive(PrimitiveType.Quad);
            quad.name = "BanknoteMesh";
            quad.transform.SetParent(transform, false);
            quad.transform.localScale = new Vector3(width, height, 1f);
            quad.transform.localRotation = Quaternion.Euler(90f, rotationAngle, 0f);

            noteRenderer = quad.GetComponent<Renderer>();

            // Value text on banknote
            GameObject textObj = new GameObject("DenominationText");
            textObj.transform.SetParent(quad.transform, false);
            textObj.transform.localPosition = new Vector3(0, 0, -0.01f);
            noteValueText = textObj.AddComponent<TextMesh>();
            noteValueText.fontSize = 20;
            noteValueText.characterSize = 0.02f;
            noteValueText.alignment = TextAlignment.Center;
            noteValueText.anchor = TextAnchor.MiddleCenter;

            UpdateAppearance();
        }

        private void UpdateAppearance()
        {
            Color noteColor = Color.white;
            string label = "";

            switch (denomination)
            {
                case CurrencyDenomination.INR_10:
                    noteColor = new Color(0.60f, 0.45f, 0.35f); // Chocolate brown
                    label = "₹10";
                    break;
                case CurrencyDenomination.INR_20:
                    noteColor = new Color(0.85f, 0.85f, 0.45f); // Greenish yellow
                    label = "₹20";
                    break;
                case CurrencyDenomination.INR_50:
                    noteColor = new Color(0.35f, 0.75f, 0.85f); // Fluorescent blue
                    label = "₹50";
                    break;
                case CurrencyDenomination.INR_100:
                    noteColor = new Color(0.65f, 0.55f, 0.80f); // Lavender
                    label = "₹100";
                    break;
                case CurrencyDenomination.INR_200:
                    noteColor = new Color(0.95f, 0.65f, 0.20f); // Bright orange
                    label = "₹200";
                    break;
                case CurrencyDenomination.INR_500:
                    noteColor = new Color(0.65f, 0.70f, 0.65f); // Stone grey
                    label = "₹500";
                    break;
            }

            if (noteRenderer != null)
            {
                noteRenderer.material.color = noteColor;
            }
            if (noteValueText != null)
            {
                noteValueText.text = label;
                noteValueText.color = Color.black;
            }
        }
    }
}
