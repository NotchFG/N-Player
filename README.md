# N-Player

Reproductor de música para Android, desarrollado con Kotlin y Jetpack Compose. N-Player combina reproducción local, una interfaz moderna y controles pensados para una experiencia fluida en el día a día.

## Capturas

| Inicio | Reproducción |
|---|---|
| ![Pantalla de inicio de N-Player](docs/screenshots/home.png) | ![Pantalla de reproducción de N-Player](docs/screenshots/now-playing.png) |

## Características

- Reproducción de música local en Android
- Interfaz moderna con Jetpack Compose y Material 3
- Motor de reproducción con Media3 / ExoPlayer
- Pantallas de biblioteca, búsqueda y reproducción
- Cola de reproducción y controles multimedia
- Ecualizador, temporizador de sueño y control de velocidad
- Persistencia local con Room y DataStore
- Inyección de dependencias con Hilt

## Stack

- **Lenguaje:** Kotlin
- **UI:** Jetpack Compose, Material 3
- **Reproducción:** Media3 (ExoPlayer, Session, UI)
- **Datos local:** Room, DataStore
- **DI:** Hilt
- **Imágenes/color:** Coil, Palette
- **Build:** Gradle Kotlin DSL

## Estructura del proyecto

```text
app/      Código principal de la app Android
docs/     Capturas y documentación
gradle/   Catálogo de versiones y wrapper
tools/    Utilidades de apoyo
```

## Desarrollo local

1. Abre el proyecto en Android Studio.
2. Sincroniza Gradle.
3. (Opcional) Si quieres habilitar Jamendo, agrega en `local.properties`:

   ```properties
   jamendo.clientId=TU_CLIENT_ID
   ```

4. Ejecuta la app en un emulador o dispositivo Android.

## Estado

Proyecto en evolución. Este repositorio concentra el desarrollo actual de N-Player.

## Autor

**NOTCH**  
- GitHub: [NotchFG](https://github.com/NotchFG)
- Email: taitubr24@gmail.com
