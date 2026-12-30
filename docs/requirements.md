# Requisitos aprobados — ZeroPisto

## Principios
Android nativo (Samsung Galaxy S20+), APK, Kotlin/Compose, offline-first, español Honduras/HNL, BAC débito HNL y USD inactiva, Occidente débito HNL, efectivo. Otras cuentas permitidas. Sin servidor propio, publicidad, suscripciones ni IA de pago; objetivo $0. Gmail solo lectura, sin credenciales bancarias. Datos locales cifrados. Nada mueve dinero realmente. Saldo inicial y fecha de referencia manuales; no volver a sumar movimientos anteriores al saldo de referencia.

## Estadísticas y UI
Graphite Premium claro/oscuro/sistema; paleta intensa, Nunito redondeada, iconos lineales, bordes moderados 12–16dp, degradados sutiles, animaciones elásticas y hápticas configurables. Moneda multicolor con cero central, nombre ZeroPisto. Gráfica circular protagonista, segmentos proporcionales con iconos y selección directa (sin botones duplicados), datos de categoría en centro, regresar tocando centro, filtros discretos encima, lista separada desplazable que no cubra gráfica. Mes calendario o últimos 31 días, también periodos personalizados, semana/quincena; filtro por cuenta/unificada, entradas/salidas, comparación periodos. Animar cifras y geometría, respetar reducción de movimiento. Barra inferior Estadísticas, Movimientos, Cuentas, Presupuestos, Calendario; otras funciones accesibles desde ellos/configuración.

## Notificaciones
Umbrales editables por categoría/presupuesto múltiples (incl. 50/80/100), recordatorios configurables, privacidad y alertas de saldo, metas, vencimientos, suscripciones. Evitar duplicar alertas.

## Movimientos
Historial, búsqueda y filtros por cuenta/categoría/fecha/tipo, edición, ingresos manuales, gastos efectivo, transferencias internas, desglose en categorías sin duplicar gasto, adjuntar fotos/PDF, reglas automáticas editables y aprendizaje de correcciones, referencia al mensaje, gestos, selección múltiple, papelera. Moneda original + importe liquidado en moneda de cuenta si conocido. Autorización no equivale a liquidación.

## Cuentas
Crear y personalizar cuentas adicionales, excluir del total, historial de saldos, archivar sin perder historial, tipo de cambio automático gratuito y corrección manual, reconciliar mediante ajustes no inventar gastos, ocultar montos, retiros como transferencias a efectivo. Transferencias propias no son consumo/ingreso.

## Presupuestos
Generales, por categoría, por cuenta; semanales, quincenales, mensuales simultáneos; fechas de corte personalizadas, acumulación opcional de sobrantes, historial, proyección, asignación porcentual de ingresos, alertas. Evitar doble asignación de sobrantes; proyecciones estimadas.

## Metas
Múltiples metas, fecha opcional, aportes programados, aportes basados en ingresos, vincular cuenta, transferir sobrantes de presupuestos, proyección de cumplimiento, notificaciones de progreso, personalización (nombre/icono/color/imagen), historial de aportes y retiros, pausar y archivar, prioridad. Reservas virtuales sin duplicar dinero ni contabilizar como consumo.

## Calendario
Ingresos/pagos programados, eventos recurrentes, recordatorios anticipados, proyección de saldo futuro, alertas saldo insuficiente, confirmación automática de pagos, reprogramar, filtro por cuenta, historial de atrasos, exportar calendario Android. No afectar saldo hasta confirmar; vincular sin duplicar.

## Suscripciones
Detección automática con confirmación de patrones dudosos, registro manual, alertas de precio, recordatorios, pruebas gratuitas, historial de precios, proyección mensual/anual, compartidas, archivar canceladas, detección duplicados, recurrentes no digitales y enlace de administración. No cancelar servicios reales.

## Préstamos
Registrar dinero prestado/recibido, pagos parciales, fechas opcionales, recordatorios, intereses, historial por persona, comprobantes, vincular cuenta, confirmación de abonos mediante Gmail, HNL/USD, archivar liquidados, incobrables/perdonados. Capital no es gasto/ingreso ordinario; interés sí.

## Configuración
Múltiples cuentas Gmail, historial completo, segundo plano (intervalos no garantizados), offline y sincronizar al volver conexión, respaldos automáticos cifrados locales y Google Drive, autenticación biométrica/PIN, ocultar sensibles, exportar PDF/CSV/Excel, importar CSV, widget Android, registro errores sin datos sensibles, papelera 30 días, actualizaciones GitHub con firma verificada, modo demo, control animación/vibración.

## Formatos verificados en muestras de correo (sin datos personales)
BAC notificacion_hn@baccredomatic.com, asunto BAC Credomatic Informa: comercio, moneda/importe, hora, terminación tarjeta, tipo y estado. alerta@baccredomatic.com, Notificación Movimiento Monetario: cuenta enmascarada, fecha, monto enviado. Occidente notificaciones@bancocci.hn, TRANSACCION AUTORIZADA: monto L. o $, comercio, fecha/hora, terminación. Ingresos por email no confirmados. Procesar cada ID Gmail individual, no conversación; deduplicar por ID por cuenta, revisar coincidencias dudosas, no borrar por importe igual. Reconciliar con saldos reales. No publicar muestras reales. No asumir saldo disponible en email.

## Roadmap
0.1 infraestructura y demo; 0.2 núcleo contable, 0.3 Gmail, 0.4 estadísticas reales, 0.5 presupuestos/metas, 0.6 calendario/suscripciones/notificaciones, 0.7 préstamos, 0.8 respaldos/exportaciones/widgets/actualizaciones, 0.9 pruebas/seguridad, 1.0 APK firmado estable. Todo salvo infraestructura y demo queda pendiente de implementación.
