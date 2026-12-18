# Guía de contribución

¡Gracias por querer mejorar SMS-C! Toda ayuda cuenta: código, pruebas en dispositivos reales, traducciones, documentación y revisión criptográfica.

## Cómo empezar

1. Haz un *fork* y clona tu copia.
2. Necesitas JDK 17+ y Android SDK (API 37). Define `ANDROID_HOME` o crea `local.properties` con `sdk.dir=...` (no se sube al repo).
3. Comprueba que todo funciona:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. Crea una rama (`fix/envio-red-lenta`, `feat/modo-oscuro`…) y abre un Pull Request hacia `main`.

## Reglas

- **Cambios en `crypto/`**: explica el motivo, añade/actualiza pruebas en `MessageCryptoTest` y **no rompas la compatibilidad** del formato `SMSC:` (si cambias el formato, incrementa el byte de versión y mantén la lectura de la anterior).
- **Nunca** registres en logs contraseñas, texto de mensajes ni números de teléfono.
- **No añadas el permiso `INTERNET`** ni librerías de analítica/anuncios/red: es una garantía central del proyecto.
- Mantén las dependencias al mínimo; si añades una, actualiza `THIRD_PARTY_NOTICES.md` (licencia compatible con MIT).
- Estilo: Kotlin oficial (`kotlin.code.style=official`), comentarios y textos de UI en español.
- Un PR = un propósito; descríbelo y enlaza el issue si existe.

## Áreas donde más ayuda hay

- 🔧 **Fiabilidad en redes inestables o lentas** (estados de envío, reintentos automáticos).
- 📨 Envío y descarga de **MMS**.
- 🌍 Traducción de la interfaz (inglés, portugués…) usando recursos `strings.xml`.
- 🌙 Modo oscuro.
- 🔍 Revisión del protocolo y pruebas con vectores de test.

## Reportar errores

Usa las plantillas de *Issues*. Incluye modelo de teléfono, versión de Android, operador (si es relevante) y pasos para reproducir. **No pegues contraseñas ni mensajes reales.** Para vulnerabilidades, mira [SECURITY.md](SECURITY.md).

## Conducta

Participar implica aceptar el [Código de Conducta](CODE_OF_CONDUCT.md). Al contribuir aceptas que tu aporte se publique bajo la licencia MIT del proyecto.
