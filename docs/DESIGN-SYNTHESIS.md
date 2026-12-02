# N-Player — Síntesis de diseño (ingeniería inversa de interfaces)

Fecha: 2026-11-09
Fuentes de evidencia:
1. **Spotify (app Android real)** — 7 capturas de pantalla vía ADB desde un Infinix X6873 (`docs/evidence/spotify/`)
2. **YouTube Music (app Android real)** — 3 capturas vía ADB (`docs/evidence/ytm/`)
3. **Lark Player (APK real)** — inventario REA del APK (`base.apk`, SHA-256 `19b8a7eb5c7ccd49…`, 2348 entradas, 6 dex R8) + extracción de clases + 6 capturas de UI (`docs/evidence/lark/`)

> Los patrones de UI observados en capturas son **observación directa**. El inventario del APK es **Evidencia REA** (`ev_eccfb496…`). Los nombres de clases provienen de extracción ASCII de strings en dex (herramienta ordinaria, etiquetada como tal).

---

## 1. Patrones observados por app

### Spotify (la referencia principal de navegación)
| Pantalla | Patrón clave |
|---|---|
| Home | Chips de filtro pill (Todos/Música/…) + grid 2 columnas de accesos rápidos (collage 2×2 + título) + carruseles horizontales de tarjetas grandes con título/subtítulo debajo |
| Buscar | Barra de búsqueda blanca pill + grid 2×2 de categorías con color saturado + carrusel de tarjetas altas |
| Biblioteca | Chips (Listas/Álbumes/Artistas) + fila de orden ("Recientes" + toggle grid/lista) + filas: cover redondeado + título + "Tipo • propietario" + icono pin |
| Detalle playlist | **Degradado dinámico desde la carátula → negro** (header), cover grande centrado con sombra, fila de metadatos con avatares, fila de acciones (iconos + shuffle + FAB verde circular), chips de acciones, filas de canciones |
| Reproduciendo ahora | **Carátula desenfocada a pantalla completa fundiéndose a negro**, título/artista, barra de progreso con punto, play circular grande blanco, fila inferior (dispositivo, compartir…) |
| Mini player | Pill translúcido gris sobre la nav, cover + título + artista + acciones |
| Nav inferior | 5 pestañas con icono + label |

### YouTube Music
- Top bar con logo + campana + avatar; chips de filtro; grid de acceso rápido con **pager de puntos**; secciones con avatar de artista.
- **Reproduciendo ahora con color dinámico extraído de la carátula** (fondo completo marrón en la captura) — confirmación de que el patrón "dynamic color" es estándar de la categoría.
- Nav inferior de 4 pestañas (Inicio, Samples, Buscar, Mi biblioteca).
- Mini player con icono de cast.

### Lark Player (el reproductor local que usabas — el más relevante)
- **Header con pestañas pill**: Vídeos | Canciones | Playlists | Carpetas | Artistas (con divisor tras "Vídeos").
- Filas de canción: cover redondeado + título + **badges de metadatos** (`LETRAS`, `MV`) + subtítulo "artista - título".
- **Soporte de imagen de fondo personalizada** (el wallpaper del usuario se veía detrás de la lista).
- **Reproduciendo ahora**: fondo dinámico **rojo vino oscuro** derivado de la carátula, cover grande redondeado, título/artista, corazón + ⋮, progreso fino, prev/play/next en crema, fila inferior: **icono EQ**, etiqueta "Letras", icono cola.
- Vista de letras: fondo dinámico, letra grande centrada, línea actual resaltada, botones + / buscar.
- **Ecualizador** (evidencia clave, `l6_eq.png`): título + interruptor, contexto de dispositivo de salida, **10 bandas verticales (31·63·125·250·500·1K·2K·4K·8K·16K Hz)** con valor dB encima, tarjetas 2 columnas de **presets personalizados** (Personalizado, Aumento de graves, Aumento de voz, Aumento de agudos) y **presets de género** (Normal, Pop, HipHop, Rock).
- **No tiene nav inferior** (usa pestañas superiores) — nosotros sí usaremos nav inferior por ser el patrón dominante (Spotify/YTM).

### Del APK de Lark (inventario REA + strings de dex)
- Efectos de audio usados: `android.media.audiofx.Equalizer`, **`DynamicsProcessing`** (Eq/EqBand/Mbc/Limiter — API 28+), `LoudnessEnhancer`, `AudioEffect`, `Visualizer`.
- **Metadatos/Tags**: librería completa `com.beaglebuddy.id3` (ID3v1, v2.3, v2.4), `APETag`, `Lyrics3`, frames **`SynchronizedLyrics`** (LRC/SYLT), **`UnsynchronizedLyrics`**, `ID3v23FrameBodyEqualization` (¡presets EQ embebidos en el tag!), editor de tags (`EditTagViewHolder`), escritura de metadatos con validación (`MetaSaveFailedException`).
- **Letras** (feature completa): búsqueda, edición, sheets (add/modify/more), web view.
- **Carpetas**: escaneo de carpetas, ocultar carpetas, detalle de carpeta (`ScanFileFoldersFragment`, `AudioFolderFragment`).
- Extras: **temporizador de sueño** (`SleepTimerFragment`), **velocidad de reproducción** (`DuraSpeedConfirmDialog`), cola aleatoria (`RandomQueueGenerator`), servidor web de transferencia (`assets/transfer_web/`), Glide para imágenes.

---

## 2. Decisiones de diseño para N-Player

### Paleta (la petición del usuario)
**Tema oscuro — "rojo vino con fade negro":**
- Fondo: degradado vertical `Vino700 (#6B1226)` arriba → `#000000` al 60% de la pantalla (como el fade de Spotify playlist → negro).
- Superficies: `#121212` / `#1A1A1C`; nav y mini player sobre `#0D0D0F` translúcido.
- Acento (FAB play, estados activos, chips seleccionados): `Vino400 #C22E4E` (contraste sobre negro ≥ 4.5:1 para texto grande; FAB puede usarlo como relleno con icono blanco).
- Texto: `#FFFFFF` primario, `#B3B3B3` secundario.

**Tema claro — "borgoña con fade blanco":**
- Fondo: degradado `Borgoña #5E1024` (top) → `#FFFFFF` (como el degradado de Spotify en claro).
- Superficies: `#FFFFFF` / `#F6F6F7`; texto `#121212` / `#535353`.
- Acento: `Vino600 #8A1831`.

**Color dinámico**: al abrir Reproduciendo ahora / detalle, extraer color dominante de la carátula con `Palette` y teñir el degradado (mismo patrón que Spotify playlist y YTM now playing). Siempre fundiendo a negro/blanco para mantener legibilidad (patrón "fade").

**Fondo personalizable**: Ajustes → Apariencia → "Elegir imagen de fondo" (Photo Picker). Se guarda en almacenamiento interno, se aplica con scrim semitransparente ajustable (oscuro 55–80% en tema oscuro; blanco en tema claro) para que el contenido siga legible. Modo "Sin imagen" = degradado vino/borgoña por defecto.

### Tipografía
Spotify usa *Circular* (sans geométrico redondeado). Sustituto libre más cercano: **Manrope** (SIL OFL, GitHub) — se descargará e incrusta en `res/font/`. Escala M3 con títulos en peso ExtraBold y tracking ligeramente negativo en display.

### Formas y espaciado
- Covers en listas: 48 dp, radio 6 dp (Spotify) → usaremos radio 6 dp.
- Tarjetas de carrusel: radio 8 dp; chips: pill completo; sheets: radio 16 dp superior.
- FAB play: 56 dp circular (Spotify 64 dp en detalle de playlist → 56 es más manejable).
- Espaciado base 16 dp; márgenes de pantalla 16 dp.

### Navegación (adaptación local)
Nav inferior **4 pestañas**: **Inicio · Buscar · Biblioteca · Ajustes** (patrón YTM; sin Premium/Crear porque es app local).
Cola y Letras viven dentro de Reproduciendo ahora (patrón Spotify: swipe up / botón).

---

## 3. Lista de funcionalidades (base + propuestas)

### Requeridas por el usuario
1. Interfaz estilo Spotify adaptada a reproducción local.
2. Tema rojo vino + fade negro (oscuro) / borgoña + fade blanco (claro).
3. Fondo personalizable con imagen del usuario.
4. **Ecualizador personalizado** (no el diálogo del sistema): 10 bandas verticales estilo Lark + presets guardados + graves/virtualizador/loudness.
5. Lectura avanzada de metadatos: título, artista, álbum, año, género, pista/disco, compositor, bitrate, sample rate, carátula, letras embebidas (USLT/SYLT), ID3 v1/v2.3/v2.4 + APE.
6. Playlists, álbumes, artistas, carpetas con detalle y acciones avanzadas.

### Propuestas adicionales (heredadas del análisis)
- **Letras sincronizadas** (LRC embebido + editor) con resaltado de línea actual (patrón Lark/YTM).
- **Temporizador de sueño**.
- **Velocidad de reproducción** por canción/global.
- **Editor de tags** (escribir título/artista/álbum/género en el archivo).
- **Cola con reordenamiento** + aleatorio inteligente.
- **Reproducción gapless / crossfade** (ExoPlayer).
- **Escaneo de carpetas** con selección de carpetas a incluir/excluir.
- **Favoritos, recién añadidos, más reproducidos** (historial + contadores en Room).
- **Toggle grid/lista + orden** en Biblioteca (patrón Spotify).
- **Cabecera con degradado dinámico** por álbum/playlist (patrón Spotify).
- **Búsqueda global** (canciones/álbumes/artistas/playlists) local.
- **Widget de reproducción** y notificación personalizada (Media3 ya lo da).
- **Ecualizador por sesión con persistencia** y visualizador de onda (Visualizer API, opcional).

---

## 4. Estado del análisis

| Pregunta | Estado | Evidencia |
|---|---|---|
| Patrón de navegación Spotify | ✅ respondido | 01–07 capturas |
| Patrón now playing dinámico | ✅ respondido (Spotify, YTM, Lark) | 05, l2, l5 |
| Degradado dinámico en detalle | ✅ respondido | 04_playlist |
| UI de ecualizador de referencia | ✅ respondido | l6_eq |
| Features del reproductor local previo | ✅ respondido | inventario REA + strings dex |
| APK de Spotify (descompilación) | ⛔ no disponible (sin APK/JADX) | — |
| Manifest de Lark (permisos) | ⚠️ pendiente opcional | requiere apkanalyzer |

Desconocidos explícitos: no se descompiló código fuente de Spotify/Lark (solo UI observable + inventario/strings de Lark); el comportamiento interno de sus reproductores no fue observado en runtime más allá de las capturas.
