# Panel Auto Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android para la radio del auto con carretera animada (pistas reales), velocidad + límite, música y mapa de Chile sin internet.

**Architecture:** Dos piezas. (1) `tools/` en Python genera `chile-roads.bin` desde OSM en GitHub Actions y lo publica en un Release. (2) App Kotlin con Views propias (Canvas) — lógica pura en `core/` (sin Android, testeable en JVM) y UI en `ui/`.

**Tech Stack:** Python 3 + pyosmium; Kotlin, Android Gradle Plugin 8.x, minSdk 21, sin Compose, sin librerías de mapas; JUnit 4; GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-08-panel-auto-design.md`

## Global Constraints

- APK `armeabi-v7a` compatible (sin código nativo → automático), minSdk 21, targetSdk 34, orientación horizontal.
- El entorno de desarrollo no alcanza Google Maven: la app solo compila en GitHub Actions. Estado vía API pública (`api.github.com/repos/lantoniocponce4-glitch/panel-auto/actions/runs`, anotaciones de check-runs).
- Nunca inventar datos: sin `lanes` → 2 pistas genéricas sin flechas; sin `maxspeed` → no mostrar límite.
- Textos de la app en español de Chile.
- Auto dibujado es original (formas simples), no copia del launcher.

## Review Focus

1. Sin señal GPS (túnel, arranque) → velocidad "--", carretera quieta, sin crash.
2. Archivo de datos ausente o a medio descargar → app usable (carretera genérica, mapa "Descargando mapa…"), reintento.
3. GPS con velocidad ruido a 0–3 km/h detenido → tratar < 3 km/h como 0 (carretera quieta).
4. Rumbo inválido detenido (bearing 0 sin movimiento) → mantener último rumbo válido.
5. `turn:lanes` con valores raros (`none`, vacío, `slight_left;through`, `|` extra) → se parsea sin excepción.

---

### Task 1: Formato binario y generador de datos (Python)

**Files:**
- Create: `tools/build_roads.py`, `tools/roadfile.py`, `tools/test_roadfile.py`, `tools/requirements.txt`

**Interfaces:**
- Produces formato `chile-roads.bin` (little-endian):
  - Header: magic `PAR1` (4B), version u16=1, cellSizeE6 i32=10000, nCells u32, luego índice nCells × (cellX i32, cellY i32, offset u64, length u32) ordenado por (cellY, cellX). `cellX = floor(lonE6 / cellSizeE6)`.
  - Celda: nWays u16; por vía: cls u8, flags u8 (bit0 oneway), lanes u8 (0=desconocido), maxspeed u8 (km/h, 0=desconocido), nameLen u8 + UTF-8, turnLen u8 + ASCII `turn:lanes`, nPts u16, primer punto (lonE6 i32, latE6 i32), resto deltas i16 (si delta no cabe en i16, se parte la vía).
  - Clases: 1 motorway, 2 trunk, 3 primary, 4 secondary, 5 tertiary, 6 residential/unclassified, 7 service/living_street.
  - Vía que cruza celdas se recorta por segmentos y se guarda en cada celda que toca.
- `roadfile.py`: `write_file(path, ways: list[Way])`, `read_file(path) -> dict[(cx,cy), list[Way]]`, `parse_maxspeed(s: str) -> int` (`"60"`→60, `"CL:urban"`→50, `"CL:rural"`→100, `"CL:motorway"`→120, `"60 mph"`→97, otro→0).

- [ ] **Step 1:** Tests `test_roundtrip` (2 vías, una cruzando 2 celdas → aparece en ambas con mismos atributos), `test_parse_maxspeed` (valores de arriba), `test_long_segment_split` (segmento de 0,05° → deltas caben en i16).
- [ ] **Step 2:** `pytest tools -q` → FAIL.
- [ ] **Step 3:** Implementar `roadfile.py` y `build_roads.py <in.pbf> <out.bin>` con pyosmium (solo `highway` de las clases listadas).
- [ ] **Step 4:** `pytest tools -q` → PASS.
- [ ] **Step 5:** Commit `feat: road data format and builder`.

### Task 2: Workflow de datos

**Files:** Create `.github/workflows/data.yml`

- Manual (`workflow_dispatch`) + mensual. Descarga `https://download.geofabrik.de/south-america/chile-latest.osm.pbf`, corre pytest y `build_roads.py`, publica `chile-roads.bin` en Release con tag `datos` (reemplaza asset). `permissions: contents: write`.
- [ ] Commit `ci: build Chile road data`. Verificación: tras el push del usuario/disparo, el release `datos` tiene el asset (vía API pública).

### Task 3: Proyecto Android + workflow APK

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/wrapper/*`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/cl/panelauto/MainActivity.kt`, `.github/workflows/apk.yml`

- Paquete `cl.panelauto`, nombre "Panel Auto", tema fullscreen oscuro, `screenOrientation="sensorLandscape"`.
- `apk.yml`: en cada push a main: JDK 17, `./gradlew test assembleDebug`, sube APK a Release tag `app` como `panel-auto.apk` (URL fija: `.../releases/download/app/panel-auto.apk`).
- Wrapper generado localmente con `gradle wrapper --gradle-version 8.7`.
- [ ] Commit `feat: android skeleton and APK workflow`; verificar run verde vía API.

### Task 4: Núcleo puro (core/, tests JVM)

**Files:** `app/src/main/java/cl/panelauto/core/{RoadFile.kt,RoadMatcher.kt,TurnLanes.kt,SunCalc.kt,SpeedFilter.kt}` + tests en `app/src/test/java/cl/panelauto/core/`

**Interfaces (Produces):**
- `data class Way(cls:Int, oneway:Boolean, lanes:Int, maxspeed:Int, name:String, turnLanes:String, lon:IntArray, lat:IntArray)`
- `class RoadFile(file: java.io.File) { fun waysNear(latE6:Int, lonE6:Int): List<Way> /* celda + 8 vecinas, cache LRU 64 celdas */ }`
- `object RoadMatcher { fun match(ways:List<Way>, lat:Double, lon:Double, bearingDeg:Float?): Match? }` con `data class Match(way:Way, distanceM:Double)`; descarta > 30 m; penaliza diferencia de rumbo (vía oneway en contra → descartar).
- `enum class Arrow { LEFT, SLIGHT_LEFT, THROUGH, SLIGHT_RIGHT, RIGHT, UTURN, NONE }`; `object TurnLanes { fun parse(s:String, lanes:Int): List<Set<Arrow>> }` — vacío y lanes=0 → 2 × `{NONE}`.
- `object SunCalc { fun isNight(lat:Double, lon:Double, epochMs:Long): Boolean }`
- `class SpeedFilter { fun update(mps:Float?): Int? }` — null → null; <3 km/h → 0; suavizado EMA α=0.5.
- [ ] Tests: `RoadFileTest` (lee archivo de fixture generado por Task 1 en `app/src/test/resources/sample.bin`), `RoadMatcherTest` (punto a 5 m de vía → match; a 50 m → null; oneway contra rumbo → null), `TurnLanesTest` (`"left|through|through;right"`, `"none||"`, `""` con lanes 3 → 3×NONE, `"slight_left;through|"`), `SunCalcTest` (Santiago 2026-12-08 13:00 local → día; 23:30 → noche), `SpeedFilterTest`.
- [ ] Commit `feat: core logic`; run verde.

### Task 5: Vistas

**Files:** `ui/RoadView.kt`, `ui/MiniMapView.kt`, `ui/SpeedView.kt`, `ui/MusicView.kt`, `res/layout/activity_main.xml`

- `RoadView.setState(lanes: List<Set<Arrow>>, speedKmh: Int)`: perspectiva con punto de fuga, líneas discontinuas que avanzan `speedKmh * k` por frame (Choreographer), flechas al fondo de cada pista, auto original al centro inferior.
- `MiniMapView.setData(ways: List<Way>, lat, lon, bearing, night)`: rumbo arriba, escala 150 m (mini) / 600 m (completo), grosor por clase, nombre de la calle actual abajo; toque → `onToggle`.
- `SpeedView.set(speed: Int?, limit: Int)`: "--" si null; rojo si speed > limit > 0.
- `MusicView`: título/artista, ⏮ ⏯ ⏭ → callbacks.
- Layout: columnas 25 % / 45 % / 30 %; barra inferior con accesos (YouTube, Radio, Screen Mirroring, Maps) que lanzan por `getLaunchIntentForPackage`; se ocultan si no existen (búsqueda por nombre de app).
- [ ] Commit; run verde.

### Task 6: Servicios y cableado

**Files:** `MainActivity.kt`, `media/MediaListener.kt` (NotificationListenerService), `media/MediaControl.kt`, `data/DataDownloader.kt`, `BootReceiver.kt`, `AndroidManifest.xml`

- GPS: `LocationManager.GPS_PROVIDER` 1 s; permiso en tiempo de ejecución.
- Música: `MediaSessionManager.getActiveSessions` vía listener; botones con `AudioManager.dispatchMediaKeyEvent` (funcionan aun sin permiso). Si falta permiso, botón "Permitir ver canción" abre ajustes de notificaciones.
- Datos: `DownloadManager` desde `.../releases/download/datos/chile-roads.bin` a `getExternalFilesDir`, archivo `.part` → renombrar al completar; reintento al abrir.
- Arranque: `BOOT_COMPLETED` abre `MainActivity`.
- Modo noche: `SunCalc` cada minuto → paleta clara/oscura.
- [ ] Commit; run verde; APK publicado.

### Task 7: Verificación final

- [ ] `pytest tools` local verde; runs `apk` y `data` verdes; assets `panel-auto.apk` y `chile-roads.bin` existen vía API.
- [ ] README en español con instalación paso a paso en la radio.
