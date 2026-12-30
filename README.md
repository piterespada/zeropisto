# ZeroPisto 0.1.0
Android nativo, local-first, finanzas personales para Honduras. Esta versión es infraestructura y demostración, no un gestor bancario listo para uso real.

## Compilar
JDK 17, Android SDK 35, Gradle 8.9. En Android Studio abrir la raíz y sincronizar Gradle, o ejecutar:
```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
APK: app/build/outputs/apk/debug/app-debug.apk (firmado con clave de desarrollo, no distribución estable). GitHub Actions ejecuta estos pasos y publica el APK como artefacto si pasan. No requiere servidor propio. El repositorio privado está sujeto a la cuota gratuita de Actions; no habilitar gasto adicional.
Min SDK 30 (Android 11). No incluye Gmail ni credenciales. En el teléfono, configurar bloqueo de pantalla para acceder a la base de datos protegida; sin él solo funciona la demostración.

## Alcance
Navegación, tema Graphite claro/oscuro/sistema, Nunito local, icono, gráfica demo interactiva, base Room cifrada y bloqueo del sistema. Las demás secciones son puntos de navegación explícitamente pendientes. Ver [requisitos](docs/requirements.md) y [seguridad](docs/security.md).
