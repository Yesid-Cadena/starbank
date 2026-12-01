# Solicitudes y reportes: decisiones documentales

Fuente revisada: `StarBank .pdf`, 84 páginas (paginación física del PDF).
El PDF original no se modifica.

## Alcance confirmado

- **A — explícito:** RQF016 (p.31), RF-16 (p.60), RU-11 (p.39),
  RU-18 (p.40), RS-11 (p.42): registrar, consultar, atender y conservar
  solicitudes y su historial. Apartados 2.2–2.3 (pp.16–23): identificador,
  cliente, tipo, descripción, fecha, estado y respuesta.
- **A — explícito:** NI-11 (p.23), RU-20 (p.40), información administrativa
  (pp.22–23), casos de uso (p.73) y componentes (p.83): informes de clientes,
  cuentas, operaciones y registros de actividad.
- **B — derivado:** identidad desde la sesión; propiedad de solicitudes;
  historial acumulativo con actor/fecha; claves foráneas; versión para evitar
  pérdida de cambios concurrentes; importes exactos y una fila por operación.
- **C — decisión técnica:** el documento no enumera tipos, estados ni
  transiciones de solicitudes. Se usa tipo descriptivo libre (máximo 80
  caracteres), descripción/respuesta de hasta 4000, UUID y flujo mínimo
  `REGISTRADA → EN_ATENCION → RESUELTA`, sin retrocesos. Al tomar la solicitud
  se asigna al administrador autenticado; solo él la atiende. Los demás
  administradores pueden consultarla. Una respuesta es opcional, conforme
  a “cuando corresponda” de RF-16; las respuestas previas se conservan.
- **C — decisión técnica:** informes calculados al consultar, sin tabla de
  reportes; filtros por fechas inclusivas y tipo/estado cuando aplican;
  fechas de alta para clientes/cuentas y fecha de evento para operaciones
  y actividad. Los saldos de cuentas son actuales, no saldos históricos.
- **C — decisión técnica:** DTOs explícitos, gateways comunes, JDBC
  parametrizado, tareas Swing fuera del EDT y HTTPS loopback.
- **D — fuera del alcance autorizado:** exportaciones, chat, adjuntos,
  notificaciones externas, productos financieros adicionales y reportes
  de solicitudes. No se requieren para cubrir los apartados confirmados.

## Diagramas revisados y diferencias

Se leyeron el texto y las imágenes renderizadas de casos de uso (pp.73–74),
clases (p.75), estados (p.76), actividades (p.77), secuencias (pp.78–80),
componentes (p.83) y despliegue (p.84). También se revisaron descripción,
objetivos, procesos, información y requisitos funcionales, no funcionales,
de dominio, usuario y sistema.

- La clase `Solicitud` no figura en el diagrama de clases; sus datos proceden
  de 2.3 y RF-16. `SeguimientoSolicitud`, asignación y versión hacen posible
  conservar el historial y controlar concurrencia.
- El diagrama de estados es de **transferencias**, no de solicitudes.
- El diagrama de clases usa `double`/`Date`; la implementación mantiene
  `BigDecimal`/`LocalDateTime` por exactitud y compatibilidad.
- `generarReportes()` aparece en Administrador; se delega en un servicio,
  manteniendo MVC. No aparece una entidad de reporte persistente.
- Actividades p.77 muestra bloqueo tras más de tres intentos; el servicio
  previo usa cinco fallos y bloqueo temporal. Se registra la discrepancia.
- El modelo distingue Transacción/Transferencia; el software conserva
  una sola operación por identificador para evitar duplicar transferencias.
- P.84 confirma aplicación → HTTPS → servidor → SQL → base de datos.
  El despliegue académico local mantiene ambos servidores en loopback.

## Persistencia compatible

`schema.sql` añade únicamente `solicitudes` y `solicitudes_historial`
mediante `CREATE TABLE/INDEX IF NOT EXISTS`. La segunda tabla representa
las respuestas y cambios conservados por RF-16, con PK `(solicitud_id, version)`.
Las relaciones con usuarios y la solicitud usan claves foráneas sin borrado
en cascada. Los reportes consultan las tablas existentes.
