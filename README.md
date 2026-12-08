# Panel Auto

Pantalla de manejo para radios Android de auto (probada para plataforma TS7, Android 9/10, ARMv7):

- **Carretera animada** con tu auto: las líneas avanzan a tu velocidad real y se dibujan las **pistas reales** de la calle, con sus flechas.
- **Velocidad** grande y **límite de la calle** (en rojo si te pasas).
- **Música**: canción actual y botones anterior / pausa / siguiente.
- **Mapa** de Chile guardado en la radio: funciona **sin internet**. Toca el mapa chico para verlo en grande.
- **Modo noche** automático y accesos directos a tus apps.

## Instalar en la radio

1. Conecta la radio a internet una vez (WiFi de la casa o Compartir Internet del iPhone).
2. En la radio abre **Chrome** y entra a:
   `https://github.com/lantoniocponce4-glitch/Panel-auto/releases/download/app/panel-auto.apk`
3. Abre el archivo descargado con **Instalador de APK** y acepta.
4. Abre **Panel Auto** y:
   - Acepta el permiso de **ubicación**.
   - Toca **Permitir ver canción** y activa *Panel Auto* en la lista (para ver el título de la canción).
5. La primera vez descarga el mapa de Chile (puede tardar unos minutos). Después ya no necesita internet.

Para actualizar, repite los pasos 2 y 3: se instala encima sin perder nada.

## Cómo funciona

- `tools/` genera `chile-roads.bin` desde OpenStreetMap (Geofabrik) en GitHub Actions, una vez al mes (workflow *Datos de Chile*).
- `app/` es la app Android en Kotlin, sin librerías externas. GitHub Actions la compila en cada cambio (workflow *App*).
- Los datos de pistas y límites vienen de OpenStreetMap: en ciudades grandes están bastante completos; en rutas rurales a veces faltan y en ese caso no se muestran.

Datos de mapa © colaboradores de OpenStreetMap, licencia ODbL.
