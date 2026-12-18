# Changelog

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y versionado [SemVer](https://semver.org/lang/es/).

## [Sin publicar]

### Pendiente
- Mejorar la fiabilidad del envío y de los estados de entrega con **conexión inestable o muy lenta**.

## [1.0] — Primera versión pública (beta)

### Añadido
- App de SMS completa con interfaz estilo Google Mensajes (Material 3, Jetpack Compose).
- Cifrado de extremo a extremo opcional por chat: AES-256-GCM + PBKDF2-HMAC-SHA256 (150 000 iteraciones).
- Almacén de contraseñas en Android Keystore, excluido de copias de seguridad.
- Notificaciones con respuesta rápida y «marcar como leído».
- Reintento de mensajes fallidos con motivo del error.
- Soporte de doble SIM, búsqueda de conversaciones y lectura de MMS (texto e imágenes).
- Pruebas unitarias del módulo de cifrado.

### Limitaciones conocidas
- Fallos con conexión inestable o muy lenta (en trabajo).
- Sin descarga ni envío de MMS; chats de grupo de solo lectura.
