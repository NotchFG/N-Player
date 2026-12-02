# N-Player

Reproductor de música para Android, construido con Kotlin y Jetpack Compose. N-Player combina reproducción local, una interfaz moderna y controles pensados para una experiencia fluida.

## Capturas

| Inicio | Reproduciendo |
|---|---|
| ![Inicio](docs/evidence/spotify/01_home.png) | ![Now Playing](docs/evidence/spotify/05_nowplaying.png) |

## Características

- Reproducción de música local en Android
- Interfaz moderna con Jetpack Compose / Material 3
- Motor de reproducción con Media3 / ExoPlayer
- Cola, biblioteca, búsqueda y pantalla de reproducción
- Ecualizador, temporizador de sueño y control de velocidad
- Base local con Room y arquitectura con Hilt

## Stack

- **Lenguaje:** Kotlin
- **UI:** Jetpack Compose, Material 3
- **Reproducción:** Media3 (ExoPlayer, Session, UI)
- **Datos local:** Room, DataStore
- **DI:** Hilt
- **Imágenes/color:** Coil, Palette
- **Build:** Gradle Kotlin DSL

## Estructura

```text
app/      Código principal Android
docs/     Evidencia visual y documentación
gradle/   Catálogo de versiones y wrapper
tools/    Utilidades de apoyo
```

## Desarrollo

1. Abre el proyecto en Android Studio.
2. Sincroniza Gradle.
3. Si quieres habilitar Jamendo, agrega en `local.properties`:

   ```properties
   jamendo.clientId=TU_CLIENT_ID
   ```

4. Ejecuta la app en un emulador o dispositivo Android.

## Estado

Proyecto en evolución. Este repositorio reemplaza el antiguo `MiMusica` y concentra el desarrollo actual de N-Player.

## Autor

**NOTCH**  
- GitHub: [NotchFG](https://github.com/NotchFG)
- Email: taitubr24@gmail.com
