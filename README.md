# SMS-C — App Android de SMS con cifrado de extremo a extremo (sin internet)

[English version → README.en.md](README.en.md)

**SMS-C** es una aplicación de mensajería **SMS para Android** con **cifrado de extremo a extremo opcional (AES-256-GCM)**, de código abierto y **sin acceso a internet**. Tiene una interfaz muy parecida a Google Mensajes, así que cualquier persona sabe usarla desde el primer minuto, y está pensada para **situaciones de crisis donde la privacidad es clave**: desastres naturales, censura, cortes de datos móviles o lugares sin Wi-Fi, donde un SMS sigue llegando.

![Licencia MIT](https://img.shields.io/badge/licencia-MIT-green)
![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Sin internet](https://img.shields.io/badge/permiso%20INTERNET-ninguno-blue)
![Estado](https://img.shields.io/badge/estado-beta-orange)

> ## ⚠️ Aviso importante: conexión inestable o muy lenta
>
> **La app tiene fallos conocidos cuando la señal móvil es inestable o muy lenta**: puede tardar en enviar, mostrar un mensaje como «No enviado» aunque luego llegue, o tardar en actualizar estados de entrega. SMS-C depende de la red de tu operador y, en cobertura débil, el sistema Android puede demorar o reintentar los envíos.
>
> **Estoy trabajando en ello y pronto saldrá una actualización** que mejorará el comportamiento en redes malas. Mientras tanto, si un mensaje queda como «No enviado», toca el mensaje para **reintentarlo** y, si es algo vital, confirma por otra vía que llegó.
>
> Es un proyecto en beta: **no lo uses como único medio de comunicación en situaciones donde esté en juego la vida o la seguridad de alguien.**

---

## Índice

- [¿Qué es y para qué sirve?](#qué-es-y-para-qué-sirve)
- [Características](#características)
- [Instalación](#instalación)
- [Cómo usarla correctamente (paso a paso)](#cómo-usarla-correctamente-paso-a-paso)
- [Cómo funciona el cifrado](#cómo-funciona-el-cifrado)
- [Privacidad y modelo de seguridad](#privacidad-y-modelo-de-seguridad)
- [Limitaciones conocidas](#limitaciones-conocidas)
- [Compilar desde el código fuente](#compilar-desde-el-código-fuente)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Tecnologías y licencias](#tecnologías-y-licencias)
- [Contribuir](#contribuir)
- [Preguntas frecuentes](#preguntas-frecuentes)
- [Licencia](#licencia)

## ¿Qué es y para qué sirve?

SMS-C reemplaza tu app de SMS. Funciona igual que cualquier otra: ves tus conversaciones, escribes y envías. La diferencia es que, **en los chats que tú elijas**, activas una contraseña compartida con la otra persona y a partir de ahí **los mensajes viajan cifrados**: ni tu operador ni nadie que intercepte los SMS puede leerlos.

Casos de uso:

- Comunicación privada cuando **no hay datos móviles ni Wi-Fi** (solo señal de voz/SMS).
- Entornos con **censura o vigilancia de internet**, donde WhatsApp, Signal o Telegram no están disponibles.
- **Desastres y emergencias**: la red de SMS suele resistir cuando las redes de datos se saturan.
- Personas **no técnicas** que necesitan privacidad sin aprender una app nueva: la interfaz imita a Google Mensajes.

## Características

- 🔒 **Cifrado de extremo a extremo opcional por chat** — AES-256-GCM con clave derivada por PBKDF2-HMAC-SHA256 (150 000 iteraciones).
- 📵 **Sin internet** — la app no declara el permiso `INTERNET`: técnicamente no puede enviar datos a ningún servidor. Sin analíticas, sin anuncios, sin cuentas.
- 💬 **Interfaz tipo Google Mensajes** (Material 3): lista de conversaciones, búsqueda, burbujas, estados de envío/entrega.
- ✅ **Compatible con cualquier teléfono**: los mensajes sin cifrar son SMS normales; los cifrados llegan como texto «SMSC:…» a quien no use SMS-C.
- 🔔 **Notificaciones con respuesta rápida** y «marcar como leído» (los mensajes cifrados no muestran su contenido en la notificación).
- 🔁 **Reintento de envíos fallidos** con un toque, con el motivo del error en lenguaje claro (sin señal, modo avión, saldo, etc.).
- 📱 **Doble SIM** soportada.
- 🔑 **Contraseñas guardadas en el Android Keystore**, excluidas de copias de seguridad y de transferencias entre dispositivos.
- 🧾 **Historial de contraseñas por chat**: tras cambiar la contraseña, los mensajes antiguos siguen siendo legibles.
- 🪶 **APK ligero** (~1,4 MB) y compatible con **Android 7.0 (API 24) o superior**.

## Instalación

### Opción A — APK ya compilado

1. Ve a la sección **[Releases](../../releases)** del repositorio y descarga el último `SMS-C-x.y.apk`.
2. En tu teléfono, permite instalar apps de «orígenes desconocidos» para tu navegador o gestor de archivos.
3. Abre el APK e instala.
4. Compara el hash SHA-256 publicado en la release con el de tu archivo (`sha256sum SMS-C-x.y.apk`) para verificar que no fue alterado.

### Opción B — Compilarla tú mismo

Ver [Compilar desde el código fuente](#compilar-desde-el-código-fuente). Al ser código abierto, puedes auditar y construir tu propio APK.

## Cómo usarla correctamente (paso a paso)

> Guía ampliada con capturas conceptuales y solución de problemas: [`docs/USAGE.md`](docs/USAGE.md).

### 1. Primer arranque

1. Abre SMS-C y toca **«Establecer como predeterminada»**. Android lo exige para que una app pueda **recibir y guardar** SMS (sin esto no recibirás mensajes al instante ni podrás borrar conversaciones).
2. Toca **«Conceder permisos»** y acepta: SMS, contactos y notificaciones. Los contactos solo sirven para mostrar nombres; no salen del teléfono.

### 2. Enviar un mensaje normal

Toca **«Iniciar chat»**, escribe un nombre o número y envía. Sin cifrado es un SMS corriente.

### 3. Activar el cifrado con otra persona

El cifrado funciona **solo si ambas personas usan SMS-C y escriben exactamente la misma contraseña**.

1. **Acuerden la contraseña en persona o por llamada.** Nunca la envíen por SMS.
2. Abre el chat → toca el icono ⓘ (Detalles del contacto) arriba → **«Establecer cifrado»**.
3. Escribe la contraseña (mínimo 8 caracteres, con letra, número y símbolo) y repítela.
4. **Tu contacto debe hacer lo mismo** en su teléfono, con la misma contraseña (respetando mayúsculas, minúsculas y símbolos).
5. Desde ese momento, lo que envíes a ese contacto sale cifrado y lo que recibas se descifra automáticamente. Un candado verde y la etiqueta «Cifrado» indican que el chat está protegido.

### 4. Cambiar o desactivar la contraseña

En el icono ⓘ del chat: *Cambiar contraseña* o *Desactivar cifrado*. Avisa siempre a tu contacto para que haga lo mismo; si no, no podrán leerse.

### Buenas prácticas

- Usa **una contraseña distinta por cada contacto**.
- **Cambia la contraseña** si sospechas que tu teléfono o el de tu contacto fue comprometido.
- Pon **bloqueo de pantalla** en el teléfono: quien tenga el teléfono desbloqueado puede leer los mensajes ya descifrados.
- Si ves «Cifrado · no se pudo leer»: tu contacto aún no activó el cifrado o la contraseña no coincide.

## Cómo funciona el cifrado

Resumen (detalle completo y formato del mensaje en [`docs/HOW_IT_WORKS.md`](docs/HOW_IT_WORKS.md)):

1. Ambos usuarios introducen la **misma contraseña** en su teléfono. Nunca viaja por la red.
2. Al enviar, se genera una **sal aleatoria** y se deriva una **clave de 256 bits** con **PBKDF2-HMAC-SHA256 (150 000 iteraciones)**.
3. El texto se cifra con **AES-256-GCM** con un IV aleatorio por mensaje. GCM autentica el mensaje: si alguien lo altera o la contraseña no coincide, el descifrado falla en vez de mostrar basura.
4. El resultado se codifica en Base64 con el prefijo `SMSC:` y se envía como un SMS de texto normal (solo caracteres GSM-7, para no encarecer ni fragmentar más el SMS).
5. El receptor detecta el prefijo, deriva la misma clave con la sal incluida en el mensaje y descifra.

```
SMS en el aire:  SMSC:AQ3x...  (Base64 de versión | sal | IV | texto cifrado + etiqueta GCM)
```

Las contraseñas de cada chat se guardan cifradas con una clave AES-256 que vive en el **Android Keystore** (respaldada por hardware seguro cuando el teléfono lo tiene).

## Privacidad y modelo de seguridad

**Lo que protege:** el **contenido** de los mensajes frente a operadores, intermediarios e interceptación de SMS.

**Lo que NO protege (sé consciente de esto):**

- Los **metadatos**: quién habla con quién, cuándo y con qué frecuencia siguen siendo visibles para el operador.
- No hay **secreto hacia adelante** (forward secrecy): si alguien conoce la contraseña compartida, puede leer los mensajes antiguos que haya capturado.
- La seguridad depende de la **calidad de la contraseña** compartida y de que no se filtre.
- No oculta que usas cifrado: el prefijo `SMSC:` es visible.
- No protege frente a malware en tu teléfono ni a alguien con tu teléfono desbloqueado.
- **No ha pasado una auditoría de seguridad independiente.** Revisa el código en [`app/src/main/java/com/smsc/app/crypto`](app/src/main/java/com/smsc/app/crypto).

Para reportar una vulnerabilidad de forma responsable lee [`SECURITY.md`](SECURITY.md).

### Permisos que pide la app y por qué

| Permiso | Motivo |
|---|---|
| `READ_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH` | Mostrar y recibir conversaciones (necesario para ser app SMS predeterminada). |
| `SEND_SMS` | Enviar mensajes. |
| `READ_CONTACTS` | Mostrar nombres en lugar de números. |
| `POST_NOTIFICATIONS` | Avisarte de mensajes nuevos (Android 13+). |
| `VIBRATE` | Vibración de notificaciones. |

**No** pide `INTERNET`, ubicación, micrófono, cámara ni almacenamiento.

## Limitaciones conocidas

- ⚠️ **Redes inestables o muy lentas:** envíos tardíos, falsos «No enviado» y estados de entrega retrasados. *Mejora en desarrollo, actualización próxima.*
- **MMS:** se pueden **leer** los mensajes multimedia ya existentes (texto e imágenes), pero esta versión **no descarga MMS entrantes ni envía MMS**; los chats de grupo son de solo lectura.
- **Ambos extremos necesitan SMS-C** para el cifrado.
- Un SMS cifrado ocupa más espacio: ~80 caracteres de texto caben en un SMS; los más largos se fragmentan en varios (esto puede aumentar el coste según tu plan).
- Solo **Android** (usa la API de SMS del sistema; iOS no lo permite).
- Solo interfaz en **español** por ahora.
- Los remitentes no numéricos (p. ej. nombres de empresas) no se pueden cifrar.

## Compilar desde el código fuente

**Requisitos:** JDK 17 o superior (probado con 21), Android SDK (API 37) y conexión a internet la primera vez para descargar dependencias. No necesitas instalar Gradle: se usa el *wrapper* incluido.

```bash
git clone https://github.com/kriswarrior/SMS-C.git
cd SMS-C

# Indica dónde está tu Android SDK (una de las dos formas)
export ANDROID_HOME=$HOME/Android/Sdk
# o crea local.properties con:  sdk.dir=/ruta/a/tu/Android/Sdk

./gradlew testDebugUnitTest     # pruebas del módulo de cifrado
./gradlew assembleDebug         # APK de depuración → app/build/outputs/apk/debug/
./gradlew assembleRelease       # APK de release (sin firmar si no hay keystore)
```

**Firmar el APK de release (opcional):** copia `keystore.properties.example` a `keystore.properties`, rellénalo con tu llave (instrucciones dentro del archivo) y vuelve a ejecutar `assembleRelease`. Ese archivo y las llaves `.jks` están en `.gitignore`.

## Estructura del proyecto

```
app/src/main/java/com/smsc/app/
├── crypto/   MessageCrypto (AES-GCM + PBKDF2), PasswordStore (Android Keystore)
├── sms/      SmsSender, Receivers (SMS/MMS/estado/notificaciones), Notifications
├── data/     SmsRepository (proveedor de SMS del sistema), ContactsRepository, PhoneUtils
└── ui/       MainActivity, tema y pantallas Jetpack Compose (chat, lista, ajustes, cifrado…)
app/src/test/ Pruebas unitarias del cifrado (JUnit)
docs/         Guía de uso y explicación técnica
```

## Tecnologías y licencias

- **Lenguaje:** Kotlin · **UI:** Jetpack Compose + Material 3
- **Cifrado:** `javax.crypto` de la plataforma (AES/GCM/NoPadding, HmacSHA256) y Android Keystore — sin librerías criptográficas de terceros.
- **Build:** Gradle 9.9 (wrapper) · Android Gradle Plugin 9.5 · Kotlin 2.4
- **Dependencias:** AndroidX (Compose BOM, Activity, Core KTX, Lifecycle) — Apache 2.0. Pruebas: JUnit 4 — EPL 1.0.

Detalle de licencias de terceros en [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Este proyecto fue desarrollado desde cero, con el apoyo de un asistente de IA en el proceso.

## Contribuir

¡Las contribuciones son bienvenidas! Lee [`CONTRIBUTING.md`](CONTRIBUTING.md). Ideas para empezar: mejorar el comportamiento en redes malas, soporte de envío/descarga de MMS, traducciones, modo oscuro, y revisión criptográfica.

## Preguntas frecuentes

**¿Es una alternativa a Signal o WhatsApp?** Es una alternativa para cuando **no hay internet**. Si tienes datos, Signal ofrece más garantías (secreto hacia adelante, ocultación de metadatos parcial).

**¿Gasta saldo?** Envía SMS normales: aplican las tarifas de tu plan.

**¿Puedo recuperar mis contraseñas si cambio de teléfono?** No. Por seguridad no se incluyen en copias de seguridad; deberás acordar contraseñas nuevas.

**¿Funciona con una persona que no tiene SMS-C?** Puedes escribirle SMS normales, pero no leerá los cifrados.

**¿Por qué tengo que establecerla como app predeterminada?** Android solo permite a la app predeterminada recibir SMS de forma fiable y escribir en el almacén de mensajes. Puedes volver a tu app anterior cuando quieras desde Ajustes de Android.

## Licencia

Distribuido bajo la licencia **MIT**. Consulta [`LICENSE`](LICENSE).

---

<sub>Palabras clave: app SMS cifrado Android, mensajería segura sin internet, cifrado de extremo a extremo SMS, AES-256-GCM, PBKDF2, mensajería para emergencias y crisis, alternativa a Google Mensajes, open source, Kotlin, Jetpack Compose, privacidad, comunicación offline.</sub>
