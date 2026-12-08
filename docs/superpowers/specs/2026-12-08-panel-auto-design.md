# Panel Auto — Diseño

## Intención
La radio Android del auto (plataforma TS7, ARMv7 32 bits, 4 GB RAM, 64 GB) no corre Waze y no trae CarPlay. El dueño quiere su propia pantalla de manejo: su auto en un mapa grande, las pistas de la calle, la música y la velocidad, sin depender del internet del iPhone.

## Objetivos
- Mapa a pantalla casi completa con el auto al centro, girando según el rumbo (GPS de la radio).
- Pistas de la calle actual: cantidad de carriles y flechas de giro por carril (dato `lanes` / `turn:lanes` de OpenStreetMap).
- Velocidad actual grande y límite de la calle (`maxspeed` de OSM); número en rojo al superarlo.
- Música: canción actual (si la fuente la publica) y botones anterior / pausa / siguiente.
- Mapa de Chile guardado en la radio: funciona sin internet.
- Modo noche automático según hora de atardecer.
- Se abre sola al encender la radio.
- Botones grandes para abrir YouTube, Radio y Screen Mirroring.

## Fuera de alcance
- Rutas de navegación paso a paso, tráfico o cortes en tiempo real.
- Mostrar Waze o la pantalla del iPhone.
- Cambiar el sistema o el launcher de la radio.

## Anti-objetivos
- Que distraiga al manejar: nada de texto chico ni menús profundos; todo se lee de un vistazo.
- Que deje la radio inestable o difícil de volver a como estaba.

## Restricciones
- CPU ARMv7 de 32 bits: el APK debe incluir `armeabi-v7a`.
- Versión de Android aún no confirmada → minSdk 21 para cubrir casi todo.
- La pantalla es horizontal (aprox. 1024×600 o 1280×720).
- Sin computador del dueño: el APK se compila en GitHub Actions y se descarga en la radio con Chrome.
- El token de GitHub de esta sesión no funciona; el dueño crea el repo vacío y se conecta con permiso de escritura.

## Enfoques
1. **App Android nativa (Kotlin) — elegida.** Acceso a GPS, control de música por Bluetooth, arranque automático y mapas sin internet.
2. Página web en Chrome: no puede controlar música ni abrirse sola; Chrome de la radio puede ser viejo.
3. Modificar el sistema de la radio: riesgo de dejarla inservible.

## Decisiones (de Claude, corregibles)
- Datos: un solo archivo `chile-roads.bin` generado en GitHub Actions desde el extracto OSM de Chile (Geofabrik): todas las calles con geometría, clase, nombre, sentido único, `lanes`, `turn:lanes`, `maxspeed`, agrupadas en celdas de 0,01°. Se publica como asset de un Release; la app lo descarga una vez (con internet del iPhone) y luego funciona sin internet.
- Mapa: dibujado por la propia app (Canvas) desde ese archivo — sin librerías de mapas, sin dependencias nativas, compatible con cualquier Android 5+. (Cambio respecto a MapLibre: menos riesgo en ARMv7 y un solo archivo de datos.)
- Pistas y límite: del mismo archivo; se busca la vía más cercana a la posición y compatible con el rumbo. La cobertura depende de OSM: buena en ciudades grandes, más incompleta en rutas rurales; si falta el dato, no se muestra (nunca se inventa).
- Música: botones vía eventos de tecla multimedia (funcionan con casi cualquier fuente). Título y artista vía MediaSession con permiso de notificaciones; si la app de Bluetooth de la radio no lo publica, se muestra "Bluetooth" sin título.
- Diseño (elegido por el dueño, vista A, inspirado en su launcher actual): tres columnas.
  - Izquierda: música (título/artista, ⏮ ⏯ ⏭).
  - Centro: carretera animada en perspectiva con un auto propio (dibujo original, no el del launcher). Las líneas avanzan a la velocidad GPS real y se detienen al estar detenido. Se dibuja la cantidad real de pistas de la vía actual con sus flechas de giro; si no hay dato, se dibujan 2 pistas genéricas sin flechas. El auto va siempre centrado (el GPS no distingue la pista).
  - Derecha: velocidad grande, límite, mini-mapa con el auto. Tocar el mini-mapa → mapa a pantalla completa; tocar de nuevo → vuelve.
  - Barra inferior: accesos directos grandes.
- El dueño confirmó que la radio ya muestra el título de la canción Bluetooth en su launcher → MediaSession probablemente disponible.
- Modo noche: cálculo local de salida/puesta de sol según posición.

## Riesgos a verificar en la radio
- Versión de Android y resolución exacta.
- Si la radio permite apps de arranque automático.
- Si la app de Bluetooth publica título de canción.

## Para el constructor
Estructura del proyecto, pipeline de preprocesamiento de OSM (puede correr en GitHub Actions), formato exacto de los mapas, estilos visuales.
