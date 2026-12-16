using UnityEngine;
using Tevish.VirtualLab.Obstacles;

namespace Tevish.VirtualLab.Environment
{
    public enum EnvironmentType
    {
        Indoor,
        Outdoor
    }

    public class EnvironmentBuilder : MonoBehaviour
    {
        [Header("Environment Setup")]
        [SerializeField] private EnvironmentType environmentType = EnvironmentType.Indoor;
        [SerializeField] private Transform environmentRoot;

        private void Start()
        {
            if (environmentRoot == null)
            {
                environmentRoot = transform;
            }
            BuildEnvironment(environmentType);
        }

        public void BuildEnvironment(EnvironmentType type)
        {
            // Clear existing environment children if any
            for (int i = environmentRoot.childCount - 1; i >= 0; i--)
            {
                Destroy(environmentRoot.GetChild(i).gameObject);
            }

            environmentType = type;

            if (type == EnvironmentType.Indoor)
            {
                BuildIndoorEnvironment();
            }
            else
            {
                BuildOutdoorEnvironment();
            }
        }

        private void BuildIndoorEnvironment()
        {
            // 1. Corridor Floor (Length: 30m, Width: 3m)
            CreatePlane("CorridorFloor", new Vector3(0, 0, 15f), new Vector3(3f, 1f, 30f), new Color(0.85f, 0.85f, 0.82f));

            // 2. Ceiling
            CreatePlane("Ceiling", new Vector3(0, 3.0f, 15f), new Vector3(3f, 1f, 30f), new Color(0.9f, 0.9f, 0.9f));

            // 3. Walls (Left & Right)
            // Left Wall with openings for Room A & Room B
            CreateWall("LeftWall_Section1", new Vector3(-1.5f, 1.5f, 5f), new Vector3(0.1f, 3f, 10f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("LeftWall_Section2", new Vector3(-1.5f, 1.5f, 22.5f), new Vector3(0.1f, 3f, 15f), new Color(0.92f, 0.91f, 0.88f));

            // Right Wall
            CreateWall("RightWall_Section1", new Vector3(1.5f, 1.5f, 10f), new Vector3(0.1f, 3f, 20f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("RightWall_Section2", new Vector3(1.5f, 1.5f, 27f), new Vector3(0.1f, 3f, 6f), new Color(0.92f, 0.91f, 0.88f));

            // End Wall
            CreateWall("EndWall", new Vector3(0, 1.5f, 30f), new Vector3(3f, 3f, 0.1f), new Color(0.8f, 0.8f, 0.8f));

            // Room A (Left side: x: -5, z: 12)
            CreatePlane("RoomA_Floor", new Vector3(-4.5f, 0, 12f), new Vector3(6f, 1f, 6f), new Color(0.75f, 0.75f, 0.7f));
            CreateWall("RoomA_Wall_North", new Vector3(-4.5f, 1.5f, 15f), new Vector3(6f, 3f, 0.1f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("RoomA_Wall_South", new Vector3(-4.5f, 1.5f, 9f), new Vector3(6f, 3f, 0.1f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("RoomA_Wall_West", new Vector3(-7.5f, 1.5f, 12f), new Vector3(0.1f, 3f, 6f), new Color(0.92f, 0.91f, 0.88f));

            // Room B (Right side: x: 4.5, z: 22)
            CreatePlane("RoomB_Floor", new Vector3(4.5f, 0, 22f), new Vector3(6f, 1f, 6f), new Color(0.75f, 0.75f, 0.7f));
            CreateWall("RoomB_Wall_North", new Vector3(4.5f, 1.5f, 25f), new Vector3(6f, 3f, 0.1f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("RoomB_Wall_South", new Vector3(4.5f, 1.5f, 19f), new Vector3(6f, 3f, 0.1f), new Color(0.92f, 0.91f, 0.88f));
            CreateWall("RoomB_Wall_East", new Vector3(7.5f, 1.5f, 22f), new Vector3(0.1f, 3f, 6f), new Color(0.92f, 0.91f, 0.88f));

            // Furniture: Tables and Chairs in rooms & along corridor
            CreateFurniture("Table1", ObstacleType.Table, new Vector3(-4.5f, 0.4f, 12f), new Vector3(1.6f, 0.8f, 0.9f), new Color(0.4f, 0.25f, 0.15f));
            CreateFurniture("Chair1", ObstacleType.Chair, new Vector3(-4.5f, 0.45f, 11.2f), new Vector3(0.5f, 0.9f, 0.5f), new Color(0.2f, 0.2f, 0.2f));
            CreateFurniture("CorridorBench", ObstacleType.Chair, new Vector3(1.1f, 0.3f, 8f), new Vector3(0.5f, 0.6f, 1.4f), new Color(0.3f, 0.3f, 0.35f));

            // Signs on walls
            CreateSign("Sign_RoomA", "ROOM 101", new Vector3(-1.45f, 2.0f, 10.2f), Quaternion.Euler(0, 90f, 0));
            CreateSign("Sign_RoomB", "ROOM 204", new Vector3(1.45f, 2.0f, 20.2f), Quaternion.Euler(0, -90f, 0));
            CreateSign("Sign_Exit", "EXIT", new Vector3(0, 2.4f, 29.9f), Quaternion.Euler(0, 180f, 0));
        }

        private void BuildOutdoorEnvironment()
        {
            // 1. Asphalt Road (Width: 8m, Length: 60m)
            CreatePlane("Road", new Vector3(3f, 0, 25f), new Vector3(8f, 1f, 60f), new Color(0.22f, 0.22f, 0.24f));

            // Road Markings (Dashed Center Line)
            for (float z = 0; z < 55; z += 5f)
            {
                CreatePlane($"RoadMarking_{z}", new Vector3(3f, 0.01f, z + 2.5f), new Vector3(0.2f, 1f, 2.5f), Color.white);
            }

            // 2. Concrete Sidewalk (Width: 3m, Length: 60m, Elevated Curb: 0.15m)
            CreatePlane("Sidewalk", new Vector3(-2.5f, 0.15f, 25f), new Vector3(3f, 1f, 60f), new Color(0.68f, 0.68f, 0.65f));

            // Curb barrier
            CreateWall("CurbStone", new Vector3(-1.0f, 0.075f, 25f), new Vector3(0.2f, 0.15f, 60f), new Color(0.55f, 0.55f, 0.55f));

            // 3. Buildings / Facades along Sidewalk
            CreateWall("Building1", new Vector3(-8f, 5f, 10f), new Vector3(8f, 10f, 18f), new Color(0.7f, 0.65f, 0.6f));
            CreateWall("Building2", new Vector3(-8f, 6f, 35f), new Vector3(8f, 12f, 25f), new Color(0.58f, 0.62f, 0.66f));

            // 4. Street Furniture / Obstacles (Poles, Trees, Benches, Trash bins)
            CreatePole("LightPole1", new Vector3(-1.4f, 2.5f, 6f), 5f);
            CreatePole("LightPole2", new Vector3(-1.4f, 2.5f, 26f), 5f);
            CreatePole("LightPole3", new Vector3(-1.4f, 2.5f, 46f), 5f);

            CreateTree("StreetTree1", new Vector3(-3.4f, 0, 15f));
            CreateTree("StreetTree2", new Vector3(-3.4f, 0, 38f));

            CreateFurniture("SidewalkBench", ObstacleType.Chair, new Vector3(-3.4f, 0.35f, 20f), new Vector3(0.6f, 0.7f, 1.8f), new Color(0.45f, 0.3f, 0.15f));
            CreateFurniture("TrashBin", ObstacleType.TrashBin, new Vector3(-1.4f, 0.5f, 32f), new Vector3(0.45f, 1.0f, 0.45f), new Color(0.15f, 0.45f, 0.2f));

            // Outdoor signs
            CreateSign("Sign_Street", "LIBRARY 200m", new Vector3(-1.4f, 3.2f, 6f), Quaternion.Euler(0, 0, 0));
        }

        private GameObject CreatePlane(string name, Vector3 pos, Vector3 scale, Color color)
        {
            GameObject plane = GameObject.CreatePrimitive(PrimitiveType.Cube);
            plane.name = name;
            plane.transform.SetParent(environmentRoot, false);
            plane.transform.localPosition = pos;
            plane.transform.localScale = scale;
            Renderer r = plane.GetComponent<Renderer>();
            if (r != null)
            {
                r.material.color = color;
            }
            return plane;
        }

        private GameObject CreateWall(string name, Vector3 pos, Vector3 scale, Color color)
        {
            GameObject wall = GameObject.CreatePrimitive(PrimitiveType.Cube);
            wall.name = name;
            wall.transform.SetParent(environmentRoot, false);
            wall.transform.localPosition = pos;
            wall.transform.localScale = scale;
            Renderer r = wall.GetComponent<Renderer>();
            if (r != null)
            {
                r.material.color = color;
            }
            return wall;
        }

        private void CreateFurniture(string name, ObstacleType type, Vector3 pos, Vector3 scale, Color color)
        {
            GameObject item = GameObject.CreatePrimitive(PrimitiveType.Cube);
            item.name = name;
            item.transform.SetParent(environmentRoot, false);
            item.transform.localPosition = pos;
            item.transform.localScale = scale;
            Renderer r = item.GetComponent<Renderer>();
            if (r != null)
            {
                r.material.color = color;
            }
            ObstacleBase obs = item.AddComponent<ObstacleBase>();
            obs.ObstacleType = type;
        }

        private void CreatePole(string name, Vector3 pos, float height)
        {
            GameObject pole = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
            pole.name = name;
            pole.transform.SetParent(environmentRoot, false);
            pole.transform.localPosition = pos;
            pole.transform.localScale = new Vector3(0.15f, height / 2f, 0.15f);
            Renderer r = pole.GetComponent<Renderer>();
            if (r != null)
            {
                r.material.color = new Color(0.3f, 0.3f, 0.35f);
            }
            ObstacleBase obs = pole.AddComponent<ObstacleBase>();
            obs.ObstacleType = ObstacleType.Pole;
        }

        private void CreateTree(string name, Vector3 pos)
        {
            GameObject treeRoot = new GameObject(name);
            treeRoot.transform.SetParent(environmentRoot, false);
            treeRoot.transform.localPosition = pos;

            // Trunk
            GameObject trunk = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
            trunk.name = "Trunk";
            trunk.transform.SetParent(treeRoot.transform, false);
            trunk.transform.localPosition = new Vector3(0, 1.5f, 0);
            trunk.transform.localScale = new Vector3(0.35f, 1.5f, 0.35f);
            trunk.GetComponent<Renderer>().material.color = new Color(0.35f, 0.22f, 0.12f);

            // Foliage
            GameObject foliage = GameObject.CreatePrimitive(PrimitiveType.Sphere);
            foliage.name = "Foliage";
            foliage.transform.SetParent(treeRoot.transform, false);
            foliage.transform.localPosition = new Vector3(0, 3.8f, 0);
            foliage.transform.localScale = new Vector3(2.5f, 2.5f, 2.5f);
            foliage.GetComponent<Renderer>().material.color = new Color(0.15f, 0.45f, 0.18f);

            ObstacleBase obs = treeRoot.AddComponent<ObstacleBase>();
            obs.ObstacleType = ObstacleType.Pole; // Trunk acts as physical obstacle
        }

        private void CreateSign(string name, string text, Vector3 pos, Quaternion rot)
        {
            GameObject sign = new GameObject(name);
            sign.transform.SetParent(environmentRoot, false);
            sign.transform.localPosition = pos;
            sign.transform.localRotation = rot;

            OcrSignPrefab ocr = sign.AddComponent<OcrSignPrefab>();
            ocr.Configure(text, Color.white, new Color(0.1f, 0.2f, 0.5f), 0.04f);
        }
    }
}
