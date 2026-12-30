# Seguridad v0.1
- Modo demo independiente, sin acceso a datos reales. No se solicita Internet ni Gmail.
- Room + SQLCipher; clave aleatoria 256 bits envuelta por AES-GCM con Android Keystore. No se guarda la frase de paso en claro.
- Bloqueo con BiometricPrompt (biometría fuerte o credencial del dispositivo); pantalla protegida FLAG_SECURE y bloqueo al salir al segundo plano. La llave del Keystore no está ligada criptográficamente a la autenticación: la separación es de aplicación, no una defensa contra un proceso comprometido, root o malware. PIN propio todavía pendiente.
- No hay recuperación automática de clave perdida: falla cerrado; no se realiza migración destructiva. Backups Android deshabilitados; exportación cifrada voluntaria prevista.
- No almacenar ni registrar credenciales bancarias, cuerpo íntegro de correos, tokens o identificadores de usuario en GitHub. Fixtures sintéticos.
- OAuth futuro: consentimiento separado, permisos de lectura mínimos disponibles, tokens protegidos, filtros por remitentes y formatos, verificar autenticidad, no acceder a enlaces del correo. Google puede exigir verificación/limitaciones de OAuth; no prometer autorización permanente.
- Se requiere prueba física de bloqueo, cifrado y recuperación antes de introducir información real. Sin auditoría de seguridad externa.
