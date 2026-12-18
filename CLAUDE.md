# SMS-C — contexto para asistentes de código

> Archivo opcional pensado para acelerar sesiones con asistentes de IA (Claude Code u otros). Puedes ignorarlo o borrarlo sin afectar al proyecto.

## Qué es
App Android (Kotlin + Jetpack Compose, Material 3) de **SMS con cifrado E2E opcional por chat** (AES-256-GCM + PBKDF2-HMAC-SHA256). **Sin permiso INTERNET** (garantía central). Paquete `com.smsc.app`, minSdk 24, targetSdk 36, compileSdk 37.

## Comandos
```bash
export ANDROID_HOME=$HOME/Android/Sdk          # o local.properties con sdk.dir
./gradlew testDebugUnitTest                    # pruebas del cifrado (JVM, sin dispositivo)
./gradlew assembleDebug                        # app/build/outputs/apk/debug/
./gradlew assembleRelease                      # sin firmar si no existe keystore.properties
```
Gradle wrapper 9.9.3, AGP 9.5.3, Kotlin 2.4.21, JDK 17+ (probado con 21).

## Mapa del código (`app/src/main/java/com/smsc/app/`)
| Ruta | Qué hay |
|---|---|
| `crypto/MessageCrypto.kt` | `encrypt`, `open` (→ `Plain/Decrypted/NoPassword/WrongPassword`), PBKDF2 propio, política de contraseñas. Formato `SMSC:`+Base64(ver‖sal8‖iv12‖ct+tag16) |
| `crypto/PasswordStore.kt` | Contraseñas por chat, cifradas con clave del Android Keystore; guarda 10 contraseñas previas |
| `sms/SmsSender.kt` | Envío (cifra si el chat tiene clave), reenvío, traducción de errores |
| `sms/Receivers.kt` | SMS_DELIVER, MMS (solo avisa), estado de envío/entrega, acciones de notificación, «responder con mensaje» |
| `sms/Notifications.kt` | Notificaciones; los cifrados muestran «🔒 Mensaje cifrado» (no descifran por privacidad) |
| `data/SmsRepository.kt` | Lectura/escritura del proveedor `Telephony` del sistema (fuente de verdad) |
| `data/PhoneUtils.kt` | Clave de chat = últimos 9 dígitos del número |
| `ui/` | `MainActivity` (navegación), `screens/*` (Compose), `theme/Theme.kt`, `Motion.kt` |
| `app/src/test/.../MessageCryptoTest.kt` | Pruebas del cifrado (Base64 inyectable para correr en JVM) |

## Reglas del proyecto (no romper)
1. **Nunca** añadir `INTERNET` ni librerías de red/analítica/anuncios.
2. **Compatibilidad del formato `SMSC:`**: si cambia, subir el byte de versión y conservar el descifrado de la anterior. Solo alfabeto GSM-7 en el mensaje enviado.
3. No loguear contraseñas, textos de mensajes ni números.
4. Cambios en `crypto/` ⇒ actualizar/añadir pruebas en `MessageCryptoTest`.
5. Dependencias nuevas ⇒ actualizar `THIRD_PARTY_NOTICES.md` (licencia compatible con MIT).
6. Textos de UI y comentarios en español.
7. Nunca commitear `keystore.properties`, `*.jks`, `local.properties` ni APKs.

## Estado y trabajo pendiente
- ⚠️ **Prioridad:** fallos con conexión inestable/muy lenta (estados de envío tardíos o erróneos, falsos «No enviado»). Ver `SmsSender` + `SmsStatusReceiver`.
- MMS: solo lectura (texto/imágenes); sin descarga ni envío; grupos de solo lectura.
- Pendientes: modo oscuro, i18n (todo está en español en el código), auditoría criptográfica.

## Prompt sugerido para empezar una sesión
```
Lee CLAUDE.md, README.md y docs/HOW_IT_WORKS.md. Quiero trabajar en <tarea>.
Antes de editar, localiza los archivos implicados con el mapa de CLAUDE.md,
respeta las reglas del proyecto y ejecuta `./gradlew testDebugUnitTest` al terminar.
```
