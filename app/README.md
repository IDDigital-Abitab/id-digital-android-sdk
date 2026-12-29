# App de ejemplo — SDK ID Digital (Android)

Esta aplicación demuestra la integración de referencia de `IDDigitalClient` para el alcance **MVP de 3 canales** (documentado en `id-2.0-workspace/docs/initiatives/mobile-sdk/contratos/cliente/`): inicio de sesión desde la misma app móvil vía Keycloak (`/v2/sdk/authorize`) → deep link same-device (`iddigitalsample://sdkauth?transactionId=...`) → `IDDigitalClient.parseAuthenticationLink()` → `associate()` o `createValidationSession()` → `completeTransaction()` → apertura de `finishUrl`.

El sample utiliza el application ID `uy.com.abitab.iddigital.sdk.sample` y conserva además herramientas internas para probar capacidades de fase posterior (push cross-device FCM y respaldo QR).

## Configuración previa

Completar `local.properties` (no versionado) en la raíz de `id-digital-android-sdk/`:

```properties
SDK_ENVIRONMENT=STAGING
API_KEY=<api key del sdk.Client de prueba, entregado por ID Digital>
API_BASE_URL=<opcional, ver abajo>
KEYCLOAK_BASE_URL=https://bqm-keycloak-dev.alabamasolutions.com
KEYCLOAK_REALM=bqm-realm
KEYCLOAK_CLIENT_ID=<client_id habilitado en ese realm para esta app>
KEYCLOAK_REDIRECT_URI=iddigitalsample://auth
```

- `SDK_ENVIRONMENT` acepta `STAGING` (valor por defecto si se omite) o `PRODUCTION`. Debe corresponder al ambiente de `API_KEY` y del Keycloak configurado; cualquier otro valor detiene el build.
- `KEYCLOAK_BASE_URL` y `KEYCLOAK_REALM` tienen valor por defecto en `app/build.gradle.kts` apuntando al entorno de staging utilizado por la SDK.
- `KEYCLOAK_CLIENT_ID` no tiene valor por defecto: debe corresponder al cliente registrado en Keycloak para la app móvil (con broker OIDC apuntando a `/v2/sdk/authorize`). Ese cliente no debe agregarse a `MOBILE_CLIENTS` ni a mecanismos de deep link propio de Keycloak, dado que el flujo SDK utiliza `redirect_uri` HTTPS estándar.
- `KEYCLOAK_REDIRECT_URI` debe coincidir con el `intent-filter` de `AndroidManifest.xml` (`iddigitalsample://auth`) y figurar como redirect URI válido en Keycloak.
- Deep link same-device del flujo SDK: `iddigitalsample://sdkauth` (debe coincidir con `android_deep_link_url` cargado en el `sdk.Client` en Django Admin).
- `API_BASE_URL` es un override opcional reservado para desarrollo interno (por ejemplo `http://<host>/api/v2/sdk` contra un entorno local o el droplet de desarrollo; debe apuntar al mismo backend que Keycloak). Si el host usa HTTP sin TLS en desarrollo, declararlo en [`network_security_config.xml`](src/main/res/xml/network_security_config.xml) sin trasladar excepciones HTTP a producción.

Al cambiar manualmente entre `STAGING` y `PRODUCTION` con el mismo `applicationId`, ejecutar `removeAssociation()` o limpiar los datos de la app antes de probar para evitar reutilizar una asociación del ambiente anterior.

## Flujo principal MVP (deep link same-device)

1. Confirmar en Django Admin que el `sdk.Client` de prueba tiene `android_deep_link_url = iddigitalsample://sdkauth`, `app_name` y vínculo `ClientSDKFallback` con el `openid.Client` móvil.
2. En la app de ejemplo, seleccionar **Iniciar sesión con Keycloak**. Se abre un Custom Tab hacia el realm configurado, que redirige a `/v2/sdk/authorize`.
3. Ingresar un documento con cuenta ID Digital activa. La SPA crea la transacción con `sameDeviceDeepLink=true` (omitiendo push) y dispara el deep link `iddigitalsample://sdkauth?transactionId=<token_opaco>`.
4. La app extrae el identificador con `IDDigitalClient.parseAuthenticationLink(uri)`, consulta `isAssociated()` y ejecuta:
   - Primera vinculación: `associate(context, transactionId)` (prueba de vida + creación de PIN).
   - Login recurrente: `createValidationSession(context, type)` (prueba de vida o PIN según configuración).
5. Completada la validación, la app invoca `completeTransaction(transactionId, validationSessionId)` y abre el `finishUrl` devuelto en el navegador embebido para cerrar el login en Keycloak.

## Pruebas de capacidades de fase posterior (fuera del alcance MVP)

Las siguientes secciones del sample se conservan únicamente para pruebas internas de capacidades cross-device que **no forman parte del MVP aprobado**:

- **Push FCM cross-device (`IDDigitalSampleFcmService.kt`):** permite probar recepción de avisos push con `transactionId`, `type` y `documentNumber` contra un entorno de desarrollo con mock push y Firebase configurados (copiando el token FCM desde **Herramientas / debug**). También es posible ingresar un `transactionId` manualmente en **Resolver verificación pendiente**.
- **Respaldo QR cross-device:** ante `sdk_push_failed=true` en una pantalla web de escritorio, la sección **Fallback QR cross-device** enruta según `isAssociated()` entre `associateViaQrScan()` y `validateViaQrScan()`, resolviendo la verificación y el cierre de la transacción internamente sin abrir `finishUrl`.

## Sección "Herramientas / debug"

Expone los métodos de `IDDigitalClient` de forma aislada (`associate`, `associateViaQrScan`, `validateViaQrScan`, `isAssociated`, `getDeviceAssociation`, `removeAssociation`, `createValidationSession`, `completeTransaction`) para depuración granular sin pasar por Keycloak.

## Fuera de alcance de esta app

- Intercambio de tokens OIDC contra `/protocol/openid-connect/token` de Keycloak: la app solo dispara el login y muestra el `code`/`error` final como confirmación de cierre.
- Manejo de clientes en `MOBILE_CLIENTS` de un Keycloak de terceros: el flujo estándar de la SDK utiliza `redirect_uri` HTTPS convencional.
