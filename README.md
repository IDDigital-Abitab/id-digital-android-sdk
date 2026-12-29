# ID Digital SDK para Android

SDK nativa de ID Digital para aplicaciones Android (`IDDigitalClient`).

## Requisitos de Instalación

- **minSdk:** 26 (Android 8.0) o superior.
- **Java 8+ API desugaring:** la SDK requiere habilitar `coreLibraryDesugaring` en el archivo `build.gradle.kts` de la aplicación integradora debido al uso de APIs modernas de Java (por ejemplo, `java.time` dentro de los módulos de AWS Amplify / Face Liveness).

```kotlin
android {
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("uy.com.abitab:iddigitalsdk:<version>")
}
```

## Inicialización

```kotlin
val sdk = IDDigitalClient.initialize(
    context = applicationContext,
    apiKey = BuildConfig.ID_DIGITAL_API_KEY,
    environment = IDDigitalSDKEnvironment.STAGING, // o .PRODUCTION
    onError = { error -> /* manejo de error */ },
    onCompleted = { /* SDK lista */ }
)
```

La aplicación debe inyectar el ambiente y la API key correspondiente desde la configuración de cada build. La misma versión de la SDK validada en staging se promueve a producción.

## Documentación

- **Guía de integración (MVP 3 canales):** disponible en el plano de control `id-2.0-workspace` bajo `docs/initiatives/mobile-sdk/contratos/cliente/` (`01-resumen-flujos.md`, `01-arquitectura-y-flujos.md` y `04-integracion-sdk.md`). En el alcance MVP, la SDK se invoca desde la misma aplicación móvil del integrador mediante deep link same-device (`/v2/sdk/authorize`).
- **Referencia de API Kotlin y Java:** se genera desde el KDoc de la superficie pública mediante Dokka (requisito local: JDK 17).

En Linux o macOS:

```shell
./gradlew :IDDigitalSDK:dokkaHtml
```

En Windows:

```powershell
.\gradlew.bat :IDDigitalSDK:dokkaHtml
```

El índice generado queda en `IDDigitalSDK/build/dokka/html/index.html`.

GitHub Actions ejecuta la misma tarea en pull requests, `main` y tags. El resultado se descarga desde la ejecución del workflow **API documentation**, en el artefacto `iddigital-android-api-docs-<commit>`.

## App de ejemplo

La integración de referencia está documentada en [`app/README.md`](app/README.md).
