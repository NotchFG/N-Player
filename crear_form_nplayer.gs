/**
 * Crea el formulario "Feedback — N-Player v1.0" en tu cuenta de Google.
 *
 * Cómo usar:
 *  1. Abre https://script.google.com  →  "Nuevo proyecto"
 *  2. Borra el contenido del editor y pega TODO este archivo
 *  3. Pulsa "Ejecutar" (▶) y autoriza con tu cuenta de Google
 *  4. El formulario y la hoja de respuestas aparecen en tu Drive;
 *     los enlaces públicos salen en el "Registro de ejecución"
 */

function crearFormularioNPlayer() {
  // Limpia ejecuciones anteriores con el mismo nombre (evita duplicados)
  var oldForms = DriveApp.getFilesByName('Feedback — N-Player v1.0');
  while (oldForms.hasNext()) { oldForms.next().setTrashed(true); }
  var oldSheets = DriveApp.getFilesByName('Respuestas — N-Player v1.0');
  while (oldSheets.hasNext()) { oldSheets.next().setTrashed(true); }

  // Crea un formulario NUEVO
  var form = FormApp.create('Feedback — N-Player v1.0');

  form.setDescription(
    'Gracias por probar N-Player. Tu opinión ayuda a mejorar la app. '
    + 'Este formulario toma ~2 minutos. Las respuestas son anónimas si lo prefieres.');
  form.setProgressBar(true);
  form.setConfirmationMessage('¡Gracias por tu feedback! 🎵');
  form.setShowLinkToRespondAgain(false);
  form.setLimitOneResponsePerUser(true);
  form.setCollectEmail(false);

  // ============ PÁGINA 1 — Sobre ti + Experiencia general ============

  form.addSectionHeaderItem().setTitle('Sobre ti (opcional)');

  form.addTextItem()
    .setTitle('Nombre o apodo')
    .setHelpText('Opcional — puedes dejarlo vacío.');

  form.addTextItem()
    .setTitle('Correo electrónico')
    .setHelpText('Opcional, solo si quieres que te contacte.')
    .setValidation(FormApp.createTextValidation()
      .setHelpText('Ingresa un correo electrónico válido')
      .requireTextIsEmail()
      .build());

  form.addTextItem()
    .setTitle('Modelo de tu teléfono')
    .setHelpText('Ej: Xiaomi Redmi Note 12')
    .setRequired(true);

  form.addListItem()
    .setTitle('Versión de Android')
    .setChoiceValues(['Android 10', 'Android 11', 'Android 12', 'Android 13', 'Android 14', 'Android 15', 'Otro'])
    .setRequired(true);

  form.addSectionHeaderItem().setTitle('Experiencia general');

  form.addScaleItem()
    .setTitle('¿Qué tan fácil fue usar la app por primera vez?')
    .setBounds(1, 5)
    .setLabels('Muy difícil', 'Muy fácil')
    .setRequired(true);

  form.addScaleItem()
    .setTitle('Calificación general de la app')
    .setBounds(1, 5)
    .setLabels('Mala', 'Excelente')
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿La app se sintió fluida (sin lag/trabas)?')
    .setChoiceValues(['Sí, muy fluida', 'Aceptable, con pequeños tirones', 'No, se traba bastante'])
    .setRequired(true);

  var q8 = form.addMultipleChoiceItem()
    .setTitle('¿Encontraste algún crash o cierre inesperado?')
    .setChoiceValues(['No', 'Sí, una vez', 'Sí, varias veces'])
    .setRequired(true);

  // ============ PÁGINA 2 — Audio, interfaz, funciones, rendimiento ============

  var pagina2 = form.addPageBreakItem()
    .setTitle('Audio, interfaz y funciones')
    .setHelpText('Sobre la reproducción de música y el diseño de la app.');

  form.addSectionHeaderItem().setTitle('Reproducción de audio');

  form.addScaleItem()
    .setTitle('¿La calidad del sonido te pareció buena?')
    .setBounds(1, 5)
    .setLabels('Mala', 'Excelente')
    .setRequired(true);

  form.addCheckboxItem()
    .setTitle('¿Qué formatos de audio probaste?')
    .setChoiceValues(['MP3', 'FLAC', 'WAV', 'AAC / M4A', 'OGG'])
    .showOtherOption(true)
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿El ecualizador funcionó bien?')
    .setChoiceValues(['No lo probé', 'Sí, funciona bien', 'Tuve problemas'])
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿Usaste el temporizador de sueño?')
    .setChoiceValues(['No', 'Sí, funciona bien', 'Sí, pero no funcionó correctamente'])
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿Usaste el control de velocidad de reproducción?')
    .setChoiceValues(['No', 'Sí, funciona bien', 'Sí, pero no funcionó correctamente'])
    .setRequired(true);

  form.addSectionHeaderItem().setTitle('Interfaz y navegación');

  form.addScaleItem()
    .setTitle('¿Te gustó el diseño visual (tema oscuro/claro)?')
    .setBounds(1, 5)
    .setLabels('No me gustó', 'Me encantó')
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿El modo claro (letras/textos) se leía bien?')
    .setChoiceValues(['Sí', 'No, poco legible', 'No lo probé'])
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿La barra de navegación inferior te resultó útil?')
    .setChoiceValues(['Sí', 'Aceptable', 'No, confusa'])
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿Fue fácil encontrar tus canciones/playlists?')
    .setChoiceValues(['Sí', 'Aceptable', 'No'])
    .setRequired(true);

  form.addSectionHeaderItem().setTitle('Funcionalidades');

  form.addCheckboxItem()
    .setTitle('¿Qué funciones usaste?')
    .setChoiceValues([
      'Biblioteca local', 'Playlists', 'Búsqueda', 'Ecualizador',
      'Temporizador de sueño', 'Velocidad de reproducción', 'Letras (lyrics)'
    ])
    .setRequired(true);

  form.addParagraphTextItem()
    .setTitle('¿Alguna función no funcionó o te dio error?')
    .setHelpText('Describe qué falló y en qué pantalla...');

  form.addSectionHeaderItem().setTitle('Rendimiento y batería');

  form.addMultipleChoiceItem()
    .setTitle('¿El consumo de batería te pareció razonable?')
    .setChoiceValues(['Sí', 'Aceptable', 'Excesivo'])
    .setRequired(true);

  form.addMultipleChoiceItem()
    .setTitle('¿El tamaño de la APK (11 MB) te parece aceptable?')
    .setChoiceValues(['Sí', 'Me gustaría más pequeña', 'No me importa'])
    .setRequired(true);

  // ============ PÁGINA 3 — Bugs, sugerencias y cierre ============

  var pagina3 = form.addPageBreakItem()
    .setTitle('Bugs, sugerencias y cierre')
    .setHelpText('Cuéntanos qué falló y qué te gustaría ver en la app.');

  form.addParagraphTextItem()
    .setTitle('Describe cualquier bug o problema que encontraste')
    .setHelpText('Qué pasó, en qué pantalla, pasos para reproducir...');

  form.addParagraphTextItem()
    .setTitle('¿Qué función te gustaría que se agregara?')
    .setHelpText('Ej: soporte de letras sincronizadas, widgets, etc.');

  form.addMultipleChoiceItem()
    .setTitle('¿Recomendarías N-Player a un amigo?')
    .setChoiceValues(['Definitivamente sí', 'Tal vez', 'No'])
    .setRequired(true);

  form.addSectionHeaderItem().setTitle('Cierre');

  form.addParagraphTextItem()
    .setTitle('Comentarios adicionales');

  form.addMultipleChoiceItem()
    .setTitle('¿Puedo contactarte para más detalles?')
    .setChoiceValues(['Sí, por correo', 'Sí, por WhatsApp/Telegram', 'No, gracias'])
    .setRequired(true);

  // ============ Lógica condicional (opcional) ============
  // Google Apps Script a veces falla al asignar navegación entre páginas
  // programáticamente ("Datos no válidos"). Por eso se omite aquí.
  // Para activarla a mano: en el form, edita la pregunta del crash →
  // en la opción "Sí, varias veces" elige "Ir a la sección" →
  // "Bugs, sugerencias y cierre".

  // ============ Hoja de cálculo de respuestas ============
  var ss = SpreadsheetApp.create('Respuestas — N-Player v1.0');
  form.setDestination(FormApp.DestinationType.SPREADSHEET, ss.getId());

  // ============ Resultado ============
  Logger.log('FORMULARIO CREADO ✔');
  Logger.log('EDITAR:      ' + form.getEditUrl());
  Logger.log('RESPONDER:   ' + form.getPublishedUrl());
  Logger.log('HOJA:        ' + ss.getUrl());
  Logger.log('Están en tu Drive como "Feedback — N-Player v1.0" y "Respuestas — N-Player v1.0"');
}
