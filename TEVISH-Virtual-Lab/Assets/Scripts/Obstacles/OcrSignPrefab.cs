using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public class OcrSignPrefab : MonoBehaviour
    {
        [Header("Sign Content")]
        [SerializeField] private string signText = "EXIT";
        [SerializeField] private Color textColor = Color.white;
        [SerializeField] private Color backgroundColor = new Color(0.08f, 0.5f, 0.15f); // Green exit sign default
        [SerializeField] private float textScale = 0.04f;
        [SerializeField] private Vector2 boardSize = new Vector2(0.8f, 0.3f);

        private TextMesh textMesh;
        private Renderer boardRenderer;

        private void Awake()
        {
            BuildSign();
        }

        public void Configure(string text, Color txtColor, Color bgColor, float scale)
        {
            signText = text;
            textColor = txtColor;
            backgroundColor = bgColor;
            textScale = scale;
            if (textMesh != null)
            {
                textMesh.text = text;
                textMesh.color = txtColor;
                textMesh.characterSize = scale;
            }
            if (boardRenderer != null)
            {
                boardRenderer.material.color = bgColor;
            }
        }

        private void BuildSign()
        {
            // Backing board
            GameObject board = GameObject.CreatePrimitive(PrimitiveType.Cube);
            board.name = "SignBoard";
            board.transform.SetParent(transform, false);
            board.transform.localScale = new Vector3(boardSize.x, boardSize.y, 0.02f);
            boardRenderer = board.GetComponent<Renderer>();
            if (boardRenderer != null)
            {
                boardRenderer.material.color = backgroundColor;
            }

            // 3D Text
            GameObject textObj = new GameObject("SignText");
            textObj.transform.SetParent(transform, false);
            textObj.transform.localPosition = new Vector3(0, 0, -0.015f);

            textMesh = textObj.AddComponent<TextMesh>();
            textMesh.text = signText;
            textMesh.fontSize = 28;
            textMesh.characterSize = textScale;
            textMesh.fontStyle = FontStyle.Bold;
            textMesh.alignment = TextAlignment.Center;
            textMesh.anchor = TextAnchor.MiddleCenter;
            textMesh.color = textColor;
        }
    }
}
