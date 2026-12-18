# Avisos de licencias de terceros / Third-party notices

SMS-C se distribuye bajo licencia MIT (ver [`LICENSE`](LICENSE)). El APK incluye, o el proyecto usa para compilarse, los siguientes componentes de terceros, cada uno bajo su propia licencia.
SMS-C is MIT-licensed. The following third-party components are included in the APK or used to build it, each under its own license.

## Incluidos en el APK / Bundled in the APK

| Componente | Versión | Licencia |
|---|---|---|
| AndroidX Compose (BOM): `ui`, `foundation`, `material3`, `material-icons-core` | 2026.11.01 | Apache License 2.0 |
| AndroidX Activity Compose | 1.13.0 | Apache License 2.0 |
| AndroidX Core KTX | 1.19.1 | Apache License 2.0 |
| AndroidX Lifecycle Runtime Compose | 2.11.1 | Apache License 2.0 |
| Kotlin Standard Library y Kotlin Coroutines (dependencias transitivas) | según BOM | Apache License 2.0 |

Texto de la licencia Apache 2.0: <https://www.apache.org/licenses/LICENSE-2.0>

## Solo para compilar y probar / Build and test only (not shipped)

| Componente | Versión | Licencia |
|---|---|---|
| Android Gradle Plugin | 9.5.3 | Apache License 2.0 |
| Kotlin Compose compiler plugin | 2.4.21 | Apache License 2.0 |
| Gradle (wrapper) | 9.9.3 | Apache License 2.0 |
| JUnit | 4.13.2 | Eclipse Public License 1.0 |
| Hamcrest (transitiva de JUnit) | 1.3 | BSD 3-Clause |

## Criptografía / Cryptography

SMS-C **no incluye librerías criptográficas de terceros**: usa únicamente las APIs `javax.crypto` y Android Keystore de la plataforma Android. PBKDF2 está implementado en `MessageCrypto.kt` sobre `HmacSHA256` y verificado en las pruebas contra la implementación estándar de Java.

> Las versiones indicadas corresponden a `app/build.gradle.kts` y `build.gradle.kts`. Si actualizas dependencias, actualiza esta tabla.
