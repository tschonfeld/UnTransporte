# Un Transporte: rutas de un solo medio en el AMBA

Tocás el mapa dos veces (origen y destino) y la app lista las líneas de colectivo, subte o tren que te llevan **sin trasbordar**, ordenadas por tiempo total: caminata (hasta 15 min en cada punta) + espera estimada + viaje. Tocás una opción y la dibuja en el mapa.

Cómo funciona por dentro, en dos archivos:

- `herramientas/preparar_datos.py` convierte los GTFS oficiales en `app/src/main/assets/lineas.txt` (paradas y recorridos con minutos).
- `app/src/main/java/ar/untransporte/Red.kt` busca, para cada recorrido, la mejor parada para subir cerca del origen y bajar cerca del destino **más adelante en el mismo sentido**.
- `MainActivity.kt` es la pantalla (mapa + lista). El mapa es MapLibre con el estilo gratuito de [OpenFreeMap](https://openfreemap.org/) (datos de OpenStreetMap): no necesita clave, cuenta de Google Cloud ni tarjeta.

## Cómo se compila (no hace falta instalar nada)

GitHub lo hace solo con `.github/workflows/compilar.yml`: cada cambio en `main` (o el botón *Run workflow* en la pestaña **Actions**) baja los GTFS oficiales, corre `herramientas/preparar_datos.py`, compila y publica en **Releases**:
- `UnTransporte.apk`: para instalar en el celular.
- `UnTransporte-play.aab`: para subir a Google Play, firmado con la clave de los *secrets* `CLAVE_JKS` (archivo .jks en base64) y `CLAVE_PASS` (si faltan, se firma con una clave de prueba).

Para instalarla y publicarla, seguí [GUIA.md](GUIA.md). Los textos e imágenes de la ficha de Play y la política de privacidad están en `play/`.

### Compilar en tu compu (opcional)
Android Studio → *Open* → esta carpeta. Antes, generá los datos: bajá los tres zip que figuran en el workflow y corré
`python herramientas/preparar_datos.py colectivos.zip subte.zip trenes.zip`.

## Límites conocidos (versión 0.1)
- Los GTFS públicos son viejos (colectivos 2019, trenes 2020): puede haber líneas o recorridos cambiados.
- La espera es una estimación fija (colectivo 8 min, subte 4, tren 10), no un horario real.
- Caminata en línea recta x1,3; no sigue calles.
- El buscador de direcciones (`Buscador.kt`) usa la [API Georef](https://www.argentina.gob.ar/georef): calle y altura o esquinas; antes busca sin internet estaciones y lugares conocidos como "Obelisco" (`Lugares.kt`). "Mi ubicación" (`Ubicacion.kt`) usa el GPS sin Google Play Services; Casa, Trabajo y recientes se guardan en el teléfono (`Favoritos.kt`); los chips y la lista de recientes están en `Atajos.kt`.

Fuentes de datos: [Colectivos GTFS](https://mobilitydatabase.org/feeds/gtfs/mdb-1220), [Subte GTFS](https://mobilitydatabase.org/feeds/gtfs/mdb-6), [Trenes GTFS](https://mobilitydatabase.org/feeds/gtfs/mdb-647) (Mobility Database, que apunta a BA Data).
