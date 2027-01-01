# RU REMONT — модуль Quest 3, прототип экспортера

Требуется Unity с совместимым Meta XR SDK и MR Utility Kit (MRUK), сцена с XR Origin/камерой, MRUK и разрешением пространственных данных. Сканирование выполняется средствами Horizon OS; приложение получает уже сохранённую модель комнаты. Нужен реальный Quest 3 для проверки.

1. Создать сцену MRUK / загрузки данных реального пространства в Unity.
2. Добавить Assets/Scripts/RuRemontQuestExporter.cs в проект. Создать объект с компонентом. При желании назначить TMP_Text для статуса.
3. Подключить кнопку в мире XR к ExportCurrentRoom; вызывать только после загрузки Scene.
4. Собрать Android для Quest с OpenXR, разрешением пространственных данных, включить Developer Mode и установить тестовую сборку через ADB.
5. Нажать экспорт. Файл лежит в Application.persistentDataPath; точный путь покажет статус/лог. Извлечь на компьютер через ADB там, где разрешено, и перенести на телефон.
6. В RU REMONT 3D 0.6 нажать «Открыть проект / обмер», выбрать JSON. Проверить размеры. Окна/двери пока добавить вручную.

Схема: format=ru-remont-scan, version=1, units=m, source=quest3, points — упорядоченные углы пола xyz в метрах (ось y вверх), height — высота (м), openings — список {type,first,second} (door/window/opening; два диагональных угла).
Обмер не включает текстуры, фото или точные перепады пола. Не отправляет ничего в интернет.
Прототип использует GetRoomOutline (List<Vector3>), GetFloorAnchor и GetCeilingAnchor согласно документации MRUK v210:
https://developers.meta.com/vr/reference/mruk/v210/class_meta_x_r_m_r_utility_kit_m_r_u_k_room/
https://developers.meta.com/vr/documentation/unity/unity-mr-utility-kit-manage-scene-data/

Компонент не скомпилирован в Unity, не проверен на очках; автоматические проёмы, визуализация и готовая XR-сцена — следующий этап.
