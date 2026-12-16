using UnityEngine;

namespace Tevish.VirtualLab.Obstacles
{
    public enum DoorState
    {
        Closed,
        PartiallyOpen,
        Open,
        DoubleDoorClosed,
        DoubleDoorOpen
    }

    [RequireComponent(typeof(ObstacleBase))]
    public class DoorPrefab : MonoBehaviour
    {
        [Header("Door Configuration")]
        [SerializeField] private DoorState doorState = DoorState.Closed;
        [SerializeField] private float doorWidth = 0.9f;
        [SerializeField] private float doorHeight = 2.1f;
        [SerializeField] private float doorThickness = 0.05f;

        [Header("OCR Sign")]
        [SerializeField] private string signText = "ROOM 204";
        [SerializeField] private bool includeSign = true;

        [Header("References")]
        [SerializeField] private Transform leftDoorPanel;
        [SerializeField] private Transform rightDoorPanel;
        [SerializeField] private TextMesh signTextMesh;

        private ObstacleBase obstacleBase;

        private void Awake()
        {
            obstacleBase = GetComponent<ObstacleBase>();
            obstacleBase.ObstacleType = ObstacleType.Door;
            BuildDoorGeometry();
        }

        public void SetDoorState(DoorState state)
        {
            doorState = state;
            UpdateDoorRotation();
        }

        public void SetSignText(string text)
        {
            signText = text;
            if (signTextMesh != null)
            {
                signTextMesh.text = text;
            }
        }

        private void BuildDoorGeometry()
        {
            // Frame Left Post
            CreateFramePiece("LeftFrame", new Vector3(-doorWidth / 2f - 0.04f, doorHeight / 2f, 0), new Vector3(0.08f, doorHeight, 0.1f));
            // Frame Right Post
            CreateFramePiece("RightFrame", new Vector3(doorWidth / 2f + 0.04f, doorHeight / 2f, 0), new Vector3(0.08f, doorHeight, 0.1f));
            // Frame Top Lintel
            CreateFramePiece("TopLintel", new Vector3(0, doorHeight + 0.04f, 0), new Vector3(doorWidth + 0.16f, 0.08f, 0.1f));

            // Left Door Panel
            GameObject panelObj = GameObject.CreatePrimitive(PrimitiveType.Cube);
            panelObj.name = "DoorPanel_Left";
            panelObj.transform.SetParent(transform, false);
            panelObj.transform.localPosition = new Vector3(0, doorHeight / 2f, 0);
            panelObj.transform.localScale = new Vector3(doorWidth, doorHeight, doorThickness);
            leftDoorPanel = panelObj.transform;

            // Simple Wood/Metal coloring
            Renderer panelRend = panelObj.GetComponent<Renderer>();
            if (panelRend != null)
            {
                panelRend.material.color = new Color(0.45f, 0.25f, 0.12f); // Wood brown
            }

            // OCR Sign above or on door
            if (includeSign)
            {
                GameObject signObj = new GameObject("DoorSign_OCR");
                signObj.transform.SetParent(transform, false);
                signObj.transform.localPosition = new Vector3(0, doorHeight + 0.25f, -0.06f);
                
                signTextMesh = signObj.AddComponent<TextMesh>();
                signTextMesh.text = signText;
                signTextMesh.fontSize = 24;
                signTextMesh.characterSize = 0.04f;
                signTextMesh.alignment = TextAlignment.Center;
                signTextMesh.anchor = TextAnchor.MiddleCenter;
                signTextMesh.color = Color.white;

                // Sign backing board
                GameObject plate = GameObject.CreatePrimitive(PrimitiveType.Cube);
                plate.name = "SignPlate";
                plate.transform.SetParent(signObj.transform, false);
                plate.transform.localPosition = new Vector3(0, 0, 0.01f);
                plate.transform.localScale = new Vector3(0.6f, 0.15f, 0.02f);
                Renderer plateRend = plate.GetComponent<Renderer>();
                if (plateRend != null)
                {
                    plateRend.material.color = new Color(0.1f, 0.2f, 0.4f); // Deep navy blue sign
                }
            }

            UpdateDoorRotation();
        }

        private void CreateFramePiece(string name, Vector3 pos, Vector3 scale)
        {
            GameObject frame = GameObject.CreatePrimitive(PrimitiveType.Cube);
            frame.name = name;
            frame.transform.SetParent(transform, false);
            frame.transform.localPosition = pos;
            frame.transform.localScale = scale;
            Renderer r = frame.GetComponent<Renderer>();
            if (r != null)
            {
                r.material.color = new Color(0.2f, 0.2f, 0.2f);
            }
        }

        private void UpdateDoorRotation()
        {
            if (leftDoorPanel == null) return;

            switch (doorState)
            {
                case DoorState.Closed:
                case DoorState.DoubleDoorClosed:
                    leftDoorPanel.localRotation = Quaternion.identity;
                    leftDoorPanel.localPosition = new Vector3(0, doorHeight / 2f, 0);
                    break;
                case DoorState.PartiallyOpen:
                    leftDoorPanel.localRotation = Quaternion.Euler(0, 45f, 0);
                    leftDoorPanel.localPosition = new Vector3(doorWidth * 0.15f, doorHeight / 2f, doorWidth * 0.15f);
                    break;
                case DoorState.Open:
                case DoorState.DoubleDoorOpen:
                    leftDoorPanel.localRotation = Quaternion.Euler(0, 90f, 0);
                    leftDoorPanel.localPosition = new Vector3(doorWidth * 0.45f, doorHeight / 2f, doorWidth * 0.45f);
                    break;
            }
        }
    }
}
