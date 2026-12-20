# Asistente de Fusiones (Android, 100 % offline)

App Android que usa la base de datos del sitio **YGOBD** (Yu-Gi-Oh! *Forbidden Memories* + *Forbidden Legacy*)
para buscar cartas, consultar sus fusiones, hacer búsqueda inversa, guardar favoritos y combinar varias cartas.

- **Paquete:** `com.ygobd.fusionassistant`
- **Nombre visible:** Asistente de Fusiones
- **minSdk 21 · targetSdk 33 · compileSdk 33**
- **Sin red:** la base de datos (`fusion.db`) y las 1.367 imágenes de carta van dentro del APK.

## Funciones

| Pestaña | Qué hace |
| --- | --- |
| **Buscar** | Busca en toda la base por nombre o contraseña (con o sin guiones). Filtro **YFM / FL / Ambos**. Toca una carta para ver sus datos y la estrella para marcarla como favorita. |
| **Mazo** | Guarda tu mazo (hasta **40 cartas**, en el dispositivo). Hay **un mazo por cada opción del selector de juego** (YFM, FL y Ambos). Se añaden buscando por nombre o contraseña (o con "Añadir al mazo" en la ficha) y se quitan con la ✕. |
| **Mano** | Busca **entre las cartas del mazo y las que salen de fusionarlas** y las agrega a una selección de hasta **10 cartas**. La mano también es independiente por juego. Muestra todas las fusiones disponibles de esa selección (si agregas el resultado de una fusión, ves también sus fusiones en cadena). |
| **Combinar** | Elige cartas de **toda la base de datos** y muestra todas las fusiones posibles entre ellas. Puedes guardar la combinación. |
| **Favoritos** | Lista de cartas favoritas y de combinaciones guardadas (tocar una combinación la reabre en *Combinar*). |
| **Ficha de carta** | Imagen, tipo, atributo, nivel, ATK/DEF, estrellas, descripción, estadísticas YFM/FL, **fusiones**, **búsqueda inversa** ("¿cómo consigo esta carta?") y **equipos**. Botones de favorito, mazo y combinador. |

Extras: tema claro/oscuro automático, paginación ("Ver más"), chips de cartas seleccionadas, iconos de tipo/atributo, filtro de juego global (YFM / FL / Ambos) en todas las pestañas.

> Las imágenes (`app/src/main/assets/img/`) **no se versionan** (están en `.gitignore`): se generan con `tools/build-db.ps1` y deben existir en tu copia local antes de compilar.

## Estructura

```
android/
├─ app/src/main/
│  ├─ assets/
│  │  ├─ fusion.db          # base normalizada
│  │  ├─ img/               # jpg/webp de las cartas
│  │  ├─ types/             # iconos de tipo (webp)
│  │  └─ attribute/         # iconos de atributo (webp)
│  ├─ java/com/ygobd/fusionassistant/
│  │  ├─ MainActivity.kt    # pestañas Buscar / Mazo / Mano / Combinar / Favoritos
│  │  ├─ SearchFragment.kt  # búsqueda de cartas
│  │  ├─ DeckFragment.kt    # mazo (máx. 40)
│  │  ├─ HandFragment.kt    # mano: selección (máx. 10) desde el mazo y sus fusiones
│  │  ├─ ComboFragment.kt   # combinador multi-carta
│  │  ├─ FavoritesFragment.kt
│  │  ├─ CardActivity.kt    # ficha: fusiones, búsqueda inversa, equipos
│  │  ├─ Db.kt              # SQLiteAssetHelper manual + consultas
│  │  ├─ AppState.kt        # estado compartido (filtro, selección, favoritos)
│  │  ├─ CardImages.kt      # carga de imágenes desde assets
│  │  ├─ FavStore.kt        # persistencia de favoritos
│  │  └─ *Adapter.kt        # listas
│  └─ res/                  # layouts, temas, iconos (mipmap + adaptive)
└─ tools/
   ├─ build-assets.sql      # genera la BD normalizada
   ├─ build-images.sql      # añade columna img y valida imágenes
   ├─ build-db.ps1          # pipeline completo de assets (BD + imágenes + iconos)
   └─ make-icon.ps1         # genera iconos PNG por densidad + adaptive icon
```

## Compilar

Requisitos:

- **JDK 17**: `C:\Users\AleWiccan\.jdks\jbr-17.0.14`.
- **Android SDK**: `D:\Programas\AndroidSDK` (platform 33, build-tools 33.0.1).
- **Conexión a Internet**: Necesaria para la primera descarga de Gradle y dependencias.

Para compilar, abre el proyecto en Android Studio y deja que sincronice, o usa el comando:

```powershell
./gradlew :app:assembleDebug
```

Salida: `app/build/outputs/apk/debug/app-debug.apk`.

## Regenerar assets (solo si cambia `data/YFM.db` o las imágenes)

```powershell
powershell -ExecutionPolicy Bypass -File android\tools\build-db.ps1
powershell -ExecutionPolicy Bypass -File android\tools\make-icon.ps1   # opcional
```

`build-db.ps1` usa el `sqlite3.exe` del SDK para:

1. Crear `fusion.db` con las tablas `cards`, `variants`, `fusions`, `equipping`, `meta`, `cardmap`.
2. Calcular `cards.img` a partir de las contraseñas (prefiere YFM) y copiar las imágenes a `assets/img/`.
3. Copiar `types/` y `attribute/`.

### Esquema de `fusion.db`

| Tabla | Contenido |
| --- | --- |
| `cards` | cartas canónicas (una por nombre): `id, name, name_key, description, type, attribute, level, attack, defense, star1, star2, password, games, v_yfm, v_fl, img` |
| `variants` | variantes originales (para estadísticas YFM/FL cuando difieren) |
| `fusions` | fusiones unificadas `(m1, m2, result, games)` con `m1 <= m2`; `games` in `YFM / FL` |
| `equipping` | equipos `(equip, equipped)` |
| `meta` | conteos y versión |
| `cardmap` | mapa `games, orig_id -> card id` |

## Instalar en un dispositivo

```powershell
adb install -r android\app\build\outputs\apk\debug\app-debug.apk
```

## Notas sobre los datos

- La app es fiel a `data/YFM.db`: por ejemplo, **Blue-Eyes White Dragon tiene 0 fusiones YFM** en esa base (solo FL), porque el volcado YFM del sitio no incluye filas para esa carta como material. No es un fallo de la app.
- Las cartas que no tienen imagen (se muestra un marcador).
- Los iconos de `types/` incluyen `Field`, `spell continuous` y `trap continuous`; `attribute/` incluye `DIVINE`.
