// Component prototype for a Unity MRUK scene, not a standalone Quest APK.
using System;
using System.Collections.Generic;
using System.IO;
using Meta.XR.MRUtilityKit;
using UnityEngine;

public sealed class RuRemontQuestExporter : MonoBehaviour
{
    [SerializeField] private string roomName = "Комната";
    [SerializeField] private TMPro.TMP_Text status;
    [Serializable] public sealed class Point { public float x,y,z; public Point(Vector3 p){ x=p.x;y=p.y;z=p.z; } }
    [Serializable] public sealed class Opening { public string type; public Point first, second; }
    [Serializable] public sealed class Packet {
        public string format="ru-remont-scan",units="m",source="quest3",name;
        public int version=1;
        public float height;
        public Point[] points;
        public Opening[] openings=Array.Empty<Opening>();
    }

    // Bind to a world-space UI button AFTER scene data has loaded.
    public void ExportCurrentRoom()
    {
        try {
            if (MRUK.Instance == null) throw new InvalidOperationException("MRUK не запущен.");
            MRUKRoom room = MRUK.Instance.GetCurrentRoom();
            if(room == null) throw new InvalidOperationException("Сначала загрузи скан помещения.");
            var floor = room.GetFloorAnchor();
            var ceiling = room.GetCeilingAnchor();
            if(floor == null || ceiling == null) throw new InvalidOperationException("Не найдены пол или потолок.");
            List<Vector3> corners = room.GetRoomOutline();
            if(corners == null || corners.Count < 3 || corners.Count > 200) throw new InvalidOperationException("Некорректный контур.");
            float fy=floor.transform.position.y;
            float height=ceiling.transform.position.y-fy;
            if(float.IsNaN(height)||float.IsInfinity(height)||height<1||height>12)
                throw new InvalidOperationException("Неверная высота. Проверь скан.");
            Vector3 origin = corners[0];
            var pts = new List<Point>();
            foreach(Vector3 corner in corners) {
                Vector3 p = corner-origin;
                if(float.IsNaN(p.x)||float.IsInfinity(p.x)||float.IsNaN(p.z)||float.IsInfinity(p.z)||Mathf.Abs(corner.y-fy)>.20f) throw new InvalidOperationException("Неплоский или недопустимый пол.");
                if(pts.Count>0 && Vector2.Distance(new Vector2(pts[pts.Count-1].x,pts[pts.Count-1].z),new Vector2(p.x,p.z))<.05f) continue;
                pts.Add(new Point(new Vector3(p.x,0,p.z)));
            }
            if(pts.Count>3 && Vector2.Distance(new Vector2(pts[0].x,pts[0].z),new Vector2(pts[pts.Count-1].x,pts[pts.Count-1].z))<.05f)pts.RemoveAt(pts.Count-1);
            if(pts.Count<3)throw new InvalidOperationException("Мало углов.");
            var data=new Packet { name=roomName,height=height,points=pts.ToArray() };
            // A unique name avoids overwriting a previous room scan.
            string output=Path.Combine(Application.persistentDataPath,"RU_REMONT_Quest_"+DateTime.UtcNow.ToString("yyyyMMdd_HHmmss_fff")+".json");
            File.WriteAllText(output,JsonUtility.ToJson(data,true));
            Report("Обмер экспортирован: "+output);
        } catch(Exception e) { Report("Ошибка: "+e.Message); }
    }
    private void Report(string message){if(status!=null)status.text=message;Debug.Log(message);}
}
