# Graph Report - ru-remont-android  (2026-12-27)

## Corpus Check
- 48 files · ~13,030 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 3 file(s) not represented in the graph (top: .xml 2, .properties 1)

## Summary
- 455 nodes · 900 edges · 25 communities (12 shown, 13 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 118 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- ScanActivity
- ScanActivity.java
- test_floor_ui.cjs
- MainActivity.java
- test_floor.cjs
- FloorDepthGrid
- .projectFrame
- RuRemontQuestExporter
- test_cloud.cjs
- floor-ui.js
- VisualPatch
- ArClip
- .fit
- AGENTS.md
- .reset
- repack_native.py
- cloud-ui.js
- Hit
- WallRayTest
- Sign.java
- README_RU.md
- Snapshot

## God Nodes (most connected - your core abstractions)
1. `ScanActivity` - 77 edges
2. `Point` - 18 edges
3. `MeasureOverlay` - 17 edges
4. `SameFrameOverlay` - 14 edges
5. `Result` - 14 edges
6. `ArDiagnostics` - 13 edges
7. `FloorDepthGrid` - 13 edges
8. `Snapshot` - 11 edges
9. `MainActivity` - 9 edges
10. `current()` - 9 edges

## Surprising Connections (you probably didn't know these)
- `ScanActivity` --calls--> `PreScanMap`  [INFERRED]
  app/src/main/java/com/ruremont/planner/ScanActivity.java → app/src/main/java/com/ruremont/planner/PreScanMap.java
- `ScanActivity` --references--> `ArDiagnostics`  [EXTRACTED]
  app/src/main/java/com/ruremont/planner/ScanActivity.java → app/src/main/java/com/ruremont/planner/ArDiagnostics.java
- `ScanActivity` --references--> `PreScanCollector`  [EXTRACTED]
  app/src/main/java/com/ruremont/planner/ScanActivity.java → app/src/main/java/com/ruremont/planner/PreScanCollector.java
- `ScanActivity` --references--> `RawFloorScan`  [EXTRACTED]
  app/src/main/java/com/ruremont/planner/ScanActivity.java → app/src/main/java/com/ruremont/planner/RawFloorScan.java
- `ScanActivity` --references--> `RoomBinding`  [EXTRACTED]
  app/src/main/java/com/ruremont/planner/ScanActivity.java → app/src/main/java/com/ruremont/planner/RoomBinding.java

## Import Cycles
- None detected.

## Communities (25 total, 13 thin omitted)

### Community 2 - "test_floor_ui.cjs"
Cohesion: 0.05
Nodes (28): current(), render(), stats(), validate(), a, assert, m, p (+20 more)

### Community 3 - "MainActivity.java"
Cohesion: 0.11
Nodes (4): MainActivity, Bridge, WebChromeClient, WebViewClient

### Community 5 - "test_floor.cjs"
Cohesion: 0.11
Nodes (18): clip(), half(), inside(), makeGrid(), signed(), triangles(), assert, g (+10 more)

### Community 6 - "FloorDepthGrid"
Cohesion: 0.16
Nodes (4): FloorDepthGrid, Cell, RawFloorScan, FloorDepthGridTest

### Community 7 - ".projectFrame"
Cohesion: 0.10
Nodes (7): CameraLuma, MeasureOverlay, Projection, Segment, Surface, Opening, Point

### Community 8 - "RuRemontQuestExporter"
Cohesion: 0.20
Nodes (4): RuRemontQuestExporter, Opening, Packet, Point

### Community 9 - "test_cloud.cjs"
Cohesion: 0.15
Nodes (6): quantile(), range(), ascii, assert, pr, result

### Community 10 - "floor-ui.js"
Cohesion: 0.41
Nodes (11): canvas(), csv(), current(), error(), num(), readGrid(), readPoint(), render() (+3 more)

### Community 11 - "VisualPatch"
Cohesion: 0.24
Nodes (3): VisualPatch, Match, VisualPatchTest

### Community 13 - ".fit"
Cohesion: 0.09
Nodes (8): CornerFit, Result, RoomBinding, TrackingRecovery, CornerFitTest, LocalWallTest, RoomBindingTest, TrackingRecoveryTest

### Community 17 - "cloud-ui.js"
Cohesion: 0.70
Nodes (4): clearCorners(), draw(), setup(), updateSlice()

### Community 25 - "Snapshot"
Cohesion: 0.13
Nodes (5): ArDiagnostics, PreScanCollector, PreScanMap, Snapshot, PreScanMapTest

## Knowledge Gaps
- **13 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ScanActivity` connect `ScanActivity` to `ScanActivity.java`, `MainActivity.java`, `FloorDepthGrid`, `.projectFrame`, `VisualPatch`, `.fit`, `.reset`, `Snapshot`?**
  _High betweenness centrality (0.312) - this node is a cross-community bridge._
- **Should `ScanActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.09725158562367865 - nodes in this community are weakly interconnected._
- **Why does `RawFloorScan` connect `FloorDepthGrid` to `ScanActivity`, `ScanActivity.java`, `.projectFrame`?**
  _High betweenness centrality (0.066) - this node is a cross-community bridge._
- **Should `ScanActivity.java` be split into smaller, more focused modules?**
  _Cohesion score 0.05079825834542816 - nodes in this community are weakly interconnected._
- **Why does `SameFrameOverlay` connect `ScanActivity.java` to `ScanActivity`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Should `test_floor_ui.cjs` be split into smaller, more focused modules?**
  _Cohesion score 0.05426356589147287 - nodes in this community are weakly interconnected._
- **Should `MainActivity.java` be split into smaller, more focused modules?**
  _Cohesion score 0.10837438423645321 - nodes in this community are weakly interconnected._