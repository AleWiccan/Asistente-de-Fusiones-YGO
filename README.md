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
| **Buscar** | Búsqueda por nombre o contraseña (con o sin guiones). Filtro **YFM / FL / Ambos**. |
| **Ficha de carta** | Imagen, tipo, atributo, nivel, ATK/DEF, estrellas, descripción, estadísticas YFM/FL, **fusiones** (con qué carta -> qué resulta), **búsqueda inversa** ("¿cómo consigo esta carta?") y **equipos**. Botones de favorito y de añadir al combinador. |
| **Combinar** | Selecciona varias cartas y muestra **todas las fusiones posibles entre ellas** (pares), con el resultado y el juego. |
| **Favoritos** | Cartas favoritas y combinaciones guardadas (persistidas en preferencias). |

Extras: tema claro/oscuro automático, paginación ("Ver más"), chips de cartas seleccionadas, iconos de tipo/atributo.

## Estructura

```
android/
├─ app/src/main/
│  ├─ assets/
│  │  ├─ fusion.db          # base normalizada (5,6 MB)
│  │  ├─ img/               # 1.367 jpg de carta
│  │  ├─ types/             # iconos de tipo (webp)
│  │  └─ attribute/         # iconos de atributo (webp)
│  ├─ java/com/ygobd/fusionassistant/
│  │  ├─ MainActivity.kt    # pestañas Buscar / Combinar / Favoritos
│  │  ├─ SearchFragment.kt  # búsqueda de cartas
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
| `cards` | 1.439 cartas canónicas (una por nombre): `id, name, name_key, description, type, attribute, level, attack, defense, star1, star2, password, games, v_yfm, v_fl, img` |
| `variants` | 2.132 variantes originales (para estadísticas YFM/FL cuando difieren) |
| `fusions` | 74.832 fusiones unificadas `(m1, m2, result, games)` con `m1 <= m2`; `games` in `YFM / FL` |
| `equipping` | 4.041 equipos `(equip, equipped)` |
| `meta` | conteos y versión |
| `cardmap` | mapa `games, orig_id -> card id` |

## Instalar en un dispositivo

```powershell
adb install -r android\app\build\outputs\apk\debug\app-debug.apk
```

## Notas sobre los datos

- La app es fiel a `data/YFM.db`: por ejemplo, **Blue-Eyes White Dragon tiene 0 fusiones YFM** en esa base (solo FL), porque el volcado YFM del sitio no incluye filas para esa carta como material. No es un fallo de la app.
- 91 cartas no tienen imagen (se muestra un marcador).
- Los iconos de `types/` incluyen `Field`, `spell continuous` y `trap continuous`; `attribute/` incluye `DIVINE`.
