# Changelog

Todos los cambios notables de este SDK se documentan en este archivo.

## 2.0.0 (próximo release)

### Breaking change: superficie pública previa a producción

- Se elimina `sendToKeycloak()`. Ese método pertenecía al direct grant del POC y fue
  reemplazado por el flujo vigente: `associate()` o `createValidationSession()`, seguido de
  `completeTransaction()`.
- Se eliminan la implementación `KeycloakService`, los entry points genéricos comentados
  `executeChallenge()`/`validateChallenge()` y sus residuos internos.
- El wrapper Java queda alineado con la API Kotlin: agrega deep link, QR, polling y
  `completeTransaction()`. Las llamadas Java antes de `initialize()` informan
  `NotInitializedError`.
- Las clases de implementación pasan a ser internas. La API soportada queda limitada a
  `IDDigitalSDK`, `IDDigitalSDKJavaWrapper`, sus modelos contractuales y la jerarquía de
  errores.

### Correcciones MVP Same-Device y Endurecimiento

- **PIN (P0):** corrección de comparación de código `invalid-pin` en `PinService` (de `===`
  a `==`) y validación del valor `Boolean` devuelto por `validatePinChallengeUseCase` en
  `DeviceAssociationViewModel` y `ValidationSessionViewModel`.
- **Cancelación (E5):** emisión garantizada de `UserCancelledError` al cerrar o retroceder
  desde las actividades del SDK.
- **Red y mapeo de errores:** corrección de timeouts OkHttp de 30.000s a 30s; mapeo
  centralizado en `BaseService.mapHttpError()` para códigos contractuales (`invalid-sdk-api-key`,
  `liveness-failed`, `invalid-challenge`, `challenge-not-found`, `forbidden`, `too-many-attempts`,
  entre otros) y alineación `camelCase` de payloads.
- **Paridad UX y seguridad:** emisión de `CameraPermissionError` (E6), limpieza de PIN/biometría
  en E8 (`DeviceNotAssociatedError`), apertura de la app ID Digital antes de Play Store en E12,
  `DeviceAssociationActivity` marcada `exported="false"` y tráfico cleartext deshabilitado en
  el sample.
- **Deprecaciones no breaking:** `associateViaQrScan`, `validateViaQrScan`,
  `startActiveTransactionPolling` y `stopActiveTransactionPolling` marcadas `@Deprecated` por
  quedar fuera del alcance MVP same-device.

## 3.1.0 (próximo tag)

### ✨ Nueva funcionalidad: `startActiveTransactionPolling()` / `stopActiveTransactionPolling()`

Canal redundante al push: polling opcional (10s por defecto) que detecta un login
pendiente sin depender de la notificación, replicando el mecanismo que ya usa la app
default de ID Digital. Solo cubre login recurrente (`validation`) — sin asociación
local no hay bearer token contra el cual preguntar, así que mientras no exista el
polling queda en espera silenciosa (no es un error). Ver
[`.docs/sdk/cliente/05-polling-transaccion-activa.md`](../.docs/sdk/cliente/05-polling-transaccion-activa.md).

```kotlin
sdk.startActiveTransactionPolling(
    intervalMs = 10_000L, // opcional, este es el default
    onTransactionDetected = { transactionId ->
        // Mismo manejo que type: "validation" por push (ver 04-integracion-sdk.md)
    }
)

sdk.stopActiveTransactionPolling()
```

Se pausa/reanuda automáticamente con el foreground/background de la app, y se detiene
sola apenas reporta una transacción (evita re-disparar la misma mientras se resuelve) -
hay que volver a llamar `startActiveTransactionPolling` para habilitarlo de nuevo.

**Nueva dependencia:** `androidx.lifecycle:lifecycle-process` (para observar
`ProcessLifecycleOwner` y pausar el polling en background).

## 3.0.0 (próximo tag)

### ⚠️ Breaking change

`associate()`/`associateViaQrScan()` dejan de recibir un `Document`; `canAssociate()` se
elimina de la API pública:

```kotlin
// Antes
sdk.associate(
    context = context,
    document = Document(number = documentNumber, type = documentType, country = documentCountry),
    onError = { error -> /* ... */ },
    onCompleted = { idToken, validationSessionId -> /* ... */ }
)
sdk.associateViaQrScan(
    context = context,
    document = Document(number = documentNumber, type = documentType, country = documentCountry),
    onError = { error -> /* ... */ },
    onCompleted = { finishUrl -> /* ... */ }
)

// Ahora
sdk.associate(
    context = context,
    transactionId = transactionId,
    onError = { error -> /* ... */ },
    onCompleted = { idToken, validationSessionId -> /* ... */ }
)
sdk.associateViaQrScan(
    context = context,
    onError = { error -> /* ... */ },
    onCompleted = { finishUrl -> /* ... */ }
)
```

**Motivo:** el `transactionId` (recibido en la notificación push, extraído del deep link
same-device, o decodificado del QR) ya identifica de forma unívoca al citizen del lado del
backend — `complete_oidc_transaction` siempre validó `citizen_id` contra la transacción, así
que pedirle el documento a la app antes de asociar era redundante y, en el caso de QR
(registro reducido), directamente incoherente: ese flujo existe justo para el Usuario que
todavía no está identificado en la app del Integrador. El backend ahora resuelve el citizen
desde la transacción (`create_association_session` vía `resolve_transaction_pk`) en vez de
por documento. `canAssociate()` deja de tener sentido en este camino (una transacción OIDC
viva ya garantiza que el citizen existe) y se elimina.

**Migración para Integradores:**

1. Dejar de construir `Document` para `associate()`/`associateViaQrScan()`: pasar el
   `transactionId` que la app ya recibe por push (en crudo), deep link same-device o QR
   (token firmado) — ver [`04-integracion-sdk.md`](../.docs/sdk/cliente/04-integracion-sdk.md).
2. Eliminar cualquier llamada a `canAssociate()`.
3. El endpoint de push hacia el Integrador (`03-endpoint-push.md`) no cambia — sigue
   enviando `documentNumber`/`documentType`/`documentCountry` porque el Integrador los
   sigue necesitando para resolver a qué dispositivo notificar. Solo deja de ser necesario
   reenviarlos a la SDK.
4. Esto **supera y simplifica** el breaking change de la v2.0.0 (`Document.type`/`country`
   requeridos): al no requerirse más ningún `Document` para asociar, ese problema deja de
   existir.

`createValidationSession()`/`validateViaQrScan()` (validación recurrente) no cambian: esa
rama nunca recibió `Document`.

## 2.0.0 (próximo tag)

### ⚠️ Breaking change

`Document.type` y `Document.country` pasan a ser **requeridos** (antes `String? = null`):

```kotlin
// Antes
Document(number = documentNumber)

// Ahora
Document(number = documentNumber, type = documentType, country = documentCountry)
```

**Motivo:** la SDK defaulteaba en silencio `type`/`country` a `"ci"`/`"UY"` cuando no se
pasaban. El backend de ID Digital resuelve al citizen filtrando por los 3 campos del
documento, así que cualquier persona con pasaporte (`psp`) o documento no-UY
(`AR`/`BR`/`CL`/`PY`) fallaba silenciosamente al asociar dispositivo (`can_associate`/
`createDeviceAssociation` no encontraban al citizen real). Ver
[`.docs/sdk/cliente/03-endpoint-push.md`](../.docs/sdk/cliente/03-endpoint-push.md) y
[`04-integracion-sdk.md`](../.docs/sdk/cliente/04-integracion-sdk.md).

**Migración para Integradores:**

1. Actualizar el propio backend para reenviar `documentType`/`documentCountry` recibidos
   en el push de asociación (`type="association"`, ver `03-endpoint-push.md`) hacia la
   app.
2. Si se usa el deep link same-device, leer los nuevos query params `documentType`/
   `documentCountry` (ver [`01-arquitectura-y-flujos.md`](../.docs/sdk/cliente/01-arquitectura-y-flujos.md)) -
   no requiere ningún método nuevo de la SDK, son query params planos de la URL.
3. Actualizar toda construcción de `Document(...)` para pasar `type`/`country` reales -
   ya no hay valor por defecto.

No hay cambios en `createValidationSession()` (validación recurrente): esa rama nunca
recibió `Document`, un dispositivo ya asociado no necesita reenviar su documento.

### ✨ Nueva funcionalidad: `associateViaQrScan()`

Registro reducido cuando no hay asociación (el Integrador no reconoce al citizen, o el
Usuario elige registrarse directamente): la SDK presenta su propia pantalla de cámara,
decodifica un QR mostrado por el navegador y completa la asociación + login sin salir de
la app. Ver [`.docs/sdk/cliente/01-arquitectura-y-flujos.md`](../.docs/sdk/cliente/01-arquitectura-y-flujos.md).

```kotlin
sdk.associateViaQrScan(
    context = context,
    document = Document(number = documentNumber, type = documentType, country = documentCountry),
    onError = { error -> /* ... */ },
    onCompleted = { finishUrl -> /* solo informativo, no hay nada que abrir */ }
)
```

**Nueva dependencia:** CameraX + ML Kit Barcode Scanning (implementación interna, no
requiere ningún cambio en el consumidor más allá de actualizar la versión de la SDK).
Requiere el permiso `CAMERA`, que la SDK ya declara en su propio manifest.

### ✨ Nueva funcionalidad: `validateViaQrScan(type)`

Simétrico a `associateViaQrScan()`, pero para un dispositivo **ya asociado**: reemplaza el
primer paso de `createValidationSession(type)` en vez de `associate()`. No requiere
`Document` — la asociación local ya identifica al citizen. Si `isAssociated()` es `false`,
falla con `DeviceNotAssociatedError` antes de abrir la cámara. Ver
[`.docs/sdk/cliente/01-arquitectura-y-flujos.md`](../.docs/sdk/cliente/01-arquitectura-y-flujos.md).

```kotlin
sdk.validateViaQrScan(
    context = context,
    type = ChallengeType.Pin, // o ChallengeType.Liveness, segun configuracion
    onError = { error -> /* ... */ },
    onCompleted = { finishUrl -> /* solo informativo, no hay nada que abrir */ }
)
```

## v1.0.0

Versión inicial.
