# Guía de uso de SMS-C

## Antes de empezar

- Necesitas un teléfono **Android 7.0 o superior** con tarjeta SIM y plan de SMS.
- Para cifrar, **la otra persona también debe instalar SMS-C**.
- Los SMS tienen el coste habitual de tu plan.

## 1. Instalar y configurar

1. Instala el APK (ver [README](../README.md#instalación)).
2. Pantalla de bienvenida → **Establecer como predeterminada** → confirma el diálogo de Android.
3. **Conceder permisos** → acepta SMS, Contactos y Notificaciones.

Para volver a tu app anterior: Ajustes de Android → Apps → Apps predeterminadas → App de SMS.

## 2. Pantalla principal

- **Iniciar chat** (botón inferior): nueva conversación por nombre o número.
- **Buscar conversaciones**: barra superior.
- **Menú ⋮**: *Ajustes* y *Sobre nosotros*.
- Los chats cifrados muestran un **candado**.
- Mantén pulsada una conversación para eliminarla (requiere ser app predeterminada).

## 3. Dentro de un chat

- Escribe y envía. Debajo de cada mensaje verás su estado (enviando, enviado, entregado, no enviado).
- **Mantén pulsado** un mensaje: *Copiar texto*, *Reintentar envío* (si falló), *Ver detalles*, *Eliminar*.
- **Toca un mensaje «No enviado»** para reintentarlo.

## 4. Activar el cifrado (paso a paso)

1. **Acuerden una contraseña** por un canal seguro: en persona o por llamada. **No por SMS.**
2. Persona A: chat → icono ⓘ (Detalles del contacto) de la barra superior → **Establecer cifrado** → lee el aviso → escribe la contraseña dos veces → **Activar cifrado**.
3. Persona B: hace exactamente lo mismo, con **la misma contraseña** (cuidado con mayúsculas, minúsculas, tildes y símbolos).
4. Prueba con un mensaje corto. Si ambos lo ven descifrado (etiqueta verde «Cifrado»), listo.

## 5. Cambiar o quitar la contraseña

Icono ⓘ del chat → **Cambiar contraseña** / **Desactivar cifrado**. Avisa a la otra persona. Los mensajes antiguos siguen siendo legibles tras cambiar (se conservan las últimas 10 contraseñas); al **desactivar**, la contraseña se borra y los mensajes cifrados antiguos dejarán de poder leerse.

## Solución de problemas

| Síntoma | Causa probable | Qué hacer |
|---|---|---|
| «Cifrado · no se pudo leer» | La otra persona no ha activado el cifrado, o la contraseña es distinta | Verificar contraseña con tu contacto y repetir el paso 4 |
| Texto `SMSC:AQ…` en el teléfono del contacto | No usa SMS-C | Pídele que instale SMS-C |
| «No enviado» | Sin señal, modo avión, sin saldo, o **red inestable/lenta** | Esperar a tener mejor cobertura y tocar el mensaje para reintentar |
| El mensaje llegó pero aparece «No enviado» | Estado de envío perdido por red inestable (**fallo conocido**) | Confirma con tu contacto; no reenvíes si ya llegó |
| No llegan mensajes al instante | SMS-C no es la app predeterminada | Ajustes → App de SMS predeterminada |
| No puedo cifrar con un remitente | Es un nombre (empresa), no un número | Solo se pueden cifrar chats con números de teléfono |
| Cambié de teléfono y no se lee nada | Las contraseñas no se transfieren, por seguridad | Acuerden contraseñas nuevas |
| Grupo (MMS) no deja escribir | Los grupos son de solo lectura en esta versión | Escribe a cada persona individualmente |

## Consejos de seguridad

- Una contraseña distinta por contacto; largas y no relacionadas contigo.
- Bloqueo de pantalla activado.
- Si pierdes el teléfono o sospechas de un compromiso, cambia las contraseñas de tus chats.
- Recuerda: **el operador sigue viendo quién te escribe y cuándo**; solo se protege el contenido.
