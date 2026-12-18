# Política de seguridad

SMS-C es un proyecto de privacidad, así que tomamos en serio los reportes de seguridad.

## Versiones soportadas

Solo la última versión publicada en [Releases](../../releases) recibe correcciones de seguridad.

## Cómo reportar una vulnerabilidad

**No abras un issue público** para vulnerabilidades. Usa el canal privado de GitHub:
**Security → Report a vulnerability** (*Private vulnerability reporting*) en este repositorio.

Incluye, si puedes: versión de la app y de Android, descripción, pasos para reproducirlo e impacto. Intentaremos responder en un plazo de 7 días y coordinar la divulgación una vez exista una corrección.

## Alcance

Nos interesan especialmente: fallos en `MessageCrypto` / `PasswordStore`, fugas de contraseñas o texto plano (logs, notificaciones, copias de seguridad), componentes exportados abusables y fallos de autenticación del formato `SMSC:`.

Limitaciones **ya documentadas** (no son vulnerabilidades nuevas): exposición de metadatos, ausencia de secreto hacia adelante, dependencia de una contraseña compartida y comportamiento en redes inestables. Ver [README](README.md#privacidad-y-modelo-de-seguridad).

## Aviso

El software se ofrece «tal cual» (ver [LICENSE](LICENSE)) y **no ha sido auditado por terceros**.
