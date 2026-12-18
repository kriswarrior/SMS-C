# Cómo funciona SMS-C (explicación técnica)

## Visión general

SMS-C es una app de SMS estándar de Android (lee/escribe el proveedor `Telephony` del sistema, recibe `SMS_DELIVER`, envía con `SmsManager`). Encima añade una capa de cifrado **opcional por conversación**, aplicada justo antes de enviar y justo antes de mostrar.

```
 Escribes "Hola"                                         Lees "Hola"
      │                                                        ▲
      ▼                                                        │
 ¿Chat con contraseña? ──no──► SMS normal ──► red ──► SMS normal
      │ sí                                                     ▲
      ▼                                                        │ descifra (AES-GCM)
 MessageCrypto.encrypt ──► "SMSC:AQ…" ──► red de SMS ──► "SMSC:AQ…"
```

## Esquema criptográfico

| Elemento | Valor |
|---|---|
| Derivación de clave | PBKDF2-HMAC-SHA256, 150 000 iteraciones, 256 bits |
| Contraseña | Normalizada Unicode NFC y codificada en UTF-8 (teclados distintos producen la misma clave) |
| Sal | 8 bytes aleatorios, **una por chat y por emisor**, viaja en el mensaje |
| Cifrado | AES-256-GCM, etiqueta de 128 bits |
| IV | 12 bytes aleatorios **por mensaje** |
| AAD | La cabecera completa (`versión‖sal‖IV`) queda autenticada |
| Política de contraseña | ≥ 8 caracteres, con letra, número y símbolo |

PBKDF2 se implementa en `MessageCrypto.pbkdf2` en lugar de usar `SecretKeyFactory`, porque `PBKDF2WithHmacSHA256` no existe en Android 6–7 y así todos los dispositivos derivan exactamente la misma clave. Una prueba unitaria comprueba que coincide con la implementación estándar de Java.

## Formato del mensaje

```
"SMSC:" + Base64( versión[1] ‖ sal[8] ‖ IV[12] ‖ texto_cifrado ‖ etiqueta_GCM[16] )
```

- Solo caracteres del alfabeto GSM-7 (Base64 + `:`), para que el SMS no pase a codificación UCS-2 (70 caracteres) y siga costando lo mínimo.
- Sobrecarga fija: 5 (prefijo) + ⌈37·4/3⌉ ≈ 55 caracteres. Un SMS de 160 caracteres deja espacio para ~80 bytes de texto; el resto se fragmenta en varios SMS concatenados.
- El primer byte es la versión del formato (`1`), reservado para evolucionar el protocolo sin romper compatibilidad.
- Los mensajes sin cifrar se envían tal cual, sin prefijos ni metadatos.

## Almacenamiento de contraseñas

`PasswordStore` guarda, por cada chat, la contraseña actual, la sal propia, hasta 10 contraseñas anteriores y la fecha. Todo se serializa a JSON y se cifra con **AES-256-GCM usando una clave del Android Keystore** (no exportable; en hardware seguro si el dispositivo lo tiene). Está excluido de copias en la nube y de transferencias entre dispositivos (`allowBackup=false` + `data_extraction_rules.xml`).

Las contraseñas anteriores permiten leer mensajes antiguos tras un cambio de contraseña: `MessageCrypto.open` prueba primero la actual y luego las previas.

## Recepción y entrega

1. `SmsDeliverReceiver` recibe el SMS (solo la app predeterminada lo recibe), lo guarda en el proveedor del sistema y notifica.
2. La UI llama a `MessageCrypto.open(body, passwords)` y obtiene un resultado: `Plain`, `Decrypted`, `NoPassword` o `WrongPassword`.
3. El texto cifrado **nunca se reescribe** en la base de datos: lo que está guardado en el sistema sigue siendo `SMSC:…`; el descifrado ocurre solo en memoria al mostrar.
4. Las notificaciones **no** muestran el contenido cifrado: por privacidad solo dicen «🔒 Mensaje cifrado» (el texto real solo se ve dentro de la app).

## Envío y reintentos

`SmsSender.send` cifra (si procede), guarda el mensaje como «enviando» **antes** de pasarlo a `SmsManager` (para que aparezca al instante) y registra `PendingIntent`s de envío/entrega por cada parte. `SmsStatusReceiver` actualiza el estado. Si falla, el mensaje queda como «No enviado», con el motivo traducido (`describeSendError`), y se puede reintentar con `SmsSender.resend` (reenvía el texto ya cifrado, sin volver a pedir contraseña).

> ⚠️ En redes inestables o muy lentas, los estados de envío pueden resolverse tarde o de forma incorrecta. Es un problema conocido y en desarrollo.

## Arquitectura de código

| Paquete | Responsabilidad |
|---|---|
| `crypto` | `MessageCrypto` (cifrado, política de contraseñas), `PasswordStore` (Keystore) |
| `sms` | `SmsSender`, receivers (SMS/MMS/estado/acciones de notificación), `Notifications`, servicio «responder con mensaje» |
| `data` | `SmsRepository` (proveedor de SMS/MMS), `ContactsRepository`, `PhoneUtils` (normalización de números por últimos 9 dígitos), modelos |
| `ui` | `MainActivity`, tema Material 3, animaciones y pantallas Compose |

Sin ViewModel/DI/Room: la fuente de verdad es el proveedor de SMS del sistema y la UI se recarga mediante un observador de contenido.

## Límites del modelo de amenazas

Protege el **contenido** frente a operadores e interceptación. No protege metadatos, no ofrece secreto hacia adelante, no oculta el uso de cifrado y depende de la fortaleza de la contraseña compartida. No ha sido auditado externamente.
