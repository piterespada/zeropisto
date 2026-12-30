# ZeroPisto 0.3.0
Android nativo, local-first, finanzas personales para Honduras. Núcleo financiero manual: cuentas, movimientos, estadísticas, transferencias, conciliación, categorías, reglas y comprobantes. Importación Gmail de solo lectura con revisión y actualizador GitHub Releases; sin conexión bancaria directa ni publicidad.

## Compilar
JDK 17, Android SDK 35, Gradle 8.9.
```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
APK debug en app/build/outputs/apk/debug/app-debug.apk; artefacto de GitHub Actions. Android 11+. El APK de debug de un runner nuevo puede tener otra firma: no desinstalar una versión con datos reales sin respaldo. Se requiere bloqueo de pantalla. Probar primero con datos ficticios. El modo demo no modifica la bóveda.

## Alcance
Ver [guía y limitaciones v0.2](docs/v0.2.md), [requisitos](docs/requirements.md) y [seguridad](docs/security.md).

Consulta [v0.3, Gmail, firma y actualización](docs/v0.3.md).
