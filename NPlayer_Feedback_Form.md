# Google Form — Feedback N-Player (v1.0)

Copia cada sección como una pregunta en Google Forms (forms.google.com → "En blanco").  
Configura el formulario como "Recopilar direcciones de correo electrónico" (opcional) y activa "Limitar a 1 respuesta" si quieres evitar duplicados.

---

## Configuración del formulario

- **Título:** Feedback — N-Player v1.0
- **Descripción:** Gracias por probar N-Player. Tu opinión ayuda a mejorar la app. Este formulario toma ~2 minutos. Las respuestas son anónimas si lo prefieres.
- **Tema:** usa el color rojo/negro para que coincida con la app.

---

## Sección 1 — Sobre ti (opcional)

1. **Nombre o apodo** — Respuesta corta (opcional)
2. **Correo electrónico** — Respuesta corta (opcional, solo si quieres que te contacte)
3. **Modelo de tu teléfono** — Respuesta corta (ej: Xiaomi Redmi Note 12)
4. **Versión de Android** — Lista desplegable
   - Android 10
   - Android 11
   - Android 12
   - Android 13
   - Android 14
   - Android 15
   - Otro

---

## Sección 2 — Experiencia general

5. **¿Qué tan fácil fue usar la app por primera vez?** — Escala lineal 1–5
   - 1 = Muy difícil · 5 = Muy fácil

6. **Calificación general de la app** — Escala lineal 1–5 (estrellas)
   - 1 = Mala · 5 = Excelente

7. **¿La app se sintió fluida (sin lag/trabas)?** — Opción múltiple
   - Sí, muy fluida
   - Aceptable, con pequeños tirones
   - No, se traba bastante

8. **¿Encontraste algún crash o cierre inesperado?** — Opción múltiple
   - No
   - Sí, una vez
   - Sí, varias veces

---

## Sección 3 — Reproducción de audio

9. **¿La calidad del sonido te pareció buena?** — Escala lineal 1–5

10. **¿Qué formatos de audio probaste?** — Casillas de verificación (múltiple)
    - MP3
    - FLAC
    - WAV
    - AAC / M4A
    - OGG
    - Otro

11. **¿El ecualizador funcionó bien?** — Opción múltiple
    - No lo probé
    - Sí, funciona bien
    - Tuve problemas

12. **¿Usaste el temporizador de sueño?** — Opción múltiple
    - No
    - Sí, funciona bien
    - Sí, pero no funcionó correctamente

13. **¿Usaste el control de velocidad de reproducción?** — Opción múltiple
    - No
    - Sí, funciona bien
    - Sí, pero no funcionó correctamente

---

## Sección 4 — Interfaz y navegación

14. **¿Te gustó el diseño visual (tema oscuro/claro)?** — Escala lineal 1–5

15. **¿El modo claro (letras/textos) se leía bien?** — Opción múltiple
    - Sí
    - No, poco legible
    - No lo probé

16. **¿La barra de navegación inferior te resultó útil?** — Opción múltiple
    - Sí
    - Aceptable
    - No, confusa

17. **¿Fue fácil encontrar tus canciones/playlists?** — Opción múltiple
    - Sí
    - Aceptable
    - No

---

## Sección 5 — Funcionalidades

18. **¿Qué funciones usaste?** — Casillas de verificación (múltiple)
    - Biblioteca local
    - Playlists
    - Búsqueda
    - Ecualizador
    - Temporizador de sueño
    - Velocidad de reproducción
    - Letras (lyrics)

19. **¿Alguna función no funcionó o te dio error?** — Párrafo (opcional)
    - Placeholder: "Describe qué falló y en qué pantalla..."

---

## Sección 6 — Rendimiento y batería

20. **¿El consumo de batería te pareció razonable?** — Opción múltiple
    - Sí
    - Aceptable
    - Excesivo

21. **¿El tamaño de la APK (11 MB) te parece aceptable?** — Opción múltiple
    - Sí
    - Me gustaría más pequeña
    - No me importa

---

## Sección 7 — Bugs y sugerencias

22. **Describe cualquier bug o problema que encontraste** — Párrafo (opcional)
    - Placeholder: "Qué pasó, en qué pantalla, pasos para reproducir..."

23. **¿Qué función te gustaría que se agregara?** — Párrafo (opcional)
    - Placeholder: "Ej: soporte de letras sincronizadas, widgets, etc."

24. **¿Recomendarías N-Player a un amigo?** — Opción múltiple
    - Definitivamente sí
    - Tal vez
    - No

---

## Sección 8 — Cierre

25. **Comentarios adicionales** — Párrafo (opcional)

26. **¿Puedo contactarte para más detalles?** — Opción múltiple
    - Sí, por correo
    - Sí, por WhatsApp/Telegram
    - No, gracias

---

## Recomendaciones de configuración

- **Notificaciones por correo**: activa "Recibir notificaciones por correo de nuevas respuestas".
- **Secciones**: divide el form en 3 páginas (General / Audio / Bugs) para que no se vea largo.
- **Lógica condicional**: si en la pregunta 8 responden "Sí, varias veces", muestra la pregunta 22 automáticamente.
- **Compartir**: usa el enlace acortado (forms.gle/...) y ponlo en el mensaje que envíes junto con la APK.
- **Respuestas**: en "Respuestas" → "Crear hoja de cálculo" para analizar en Google Sheets.

## Mensaje sugerido para enviar con la APK

> Hola! Te comparto N-Player v1.0, un reproductor de música local para Android. Instálala (puede pedir "instalar apps desconocidas"). Me encantaría tu feedback: [LINK DEL FORM]. Gracias! 🎵
---

## Ideas de mejoras futuras (basadas en feedback típico)

- Widget de reproducción en pantalla de inicio
- Letras sincronizadas (LRC)
- Soporte de carátulas embebidas
- Modo conducción / controles grandes
- Backup/restauración de playlists
- Integración con Android Auto
