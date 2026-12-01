# StarBank

Sistema bancario digital ficticio (proyecto académico, Universidad Distrital Francisco José de Caldas). Java 21, Maven Wrapper, MVC, Swing/FlatLaf. Soporta memoria y PostgreSQL/JDBC.

## Requisitos

- Java 21
- Maven Wrapper incluido (`./mvnw` / `mvnw.cmd`)
- PostgreSQL solo para modo persistente

## Compilar

```bash
./mvnw -B -ntp clean package
```

En Windows: `mvnw.cmd -B -ntp clean package`

## Ejecutar

- **Memoria (demo)**: `java -jar target/starbank-1.0-SNAPSHOT.jar --memoria`
- **GUI memoria**: `java -jar target/starbank-1.0-SNAPSHOT.jar --gui --memoria`
- **GUI PostgreSQL local**: configurar variables y ejecutar `--gui --postgres`
- **CLI menú**: `--menu` (con `--memoria` o `--postgres`)
- **Servidor HTTPS (habitual, PostgreSQL)**: `java -jar target/starbank-1.0-SNAPSHOT.jar --servidor --postgres --puerto=8443`
- **Servidor HTTP solo desarrollo explícito**: `java -jar target/starbank-1.0-SNAPSHOT.jar --servidor --postgres --http --puerto=8080`
- **GUI remota HTTPS**: `java -jar target/starbank-1.0-SNAPSHOT.jar --gui --remoto --api=https://localhost:8443`

## PostgreSQL

Variables de entorno:

- `STARBANK_DB_URL` (ej. `jdbc:postgresql://localhost:5432/starbank`)
- `STARBANK_DB_USER`
- `STARBANK_DB_PASSWORD`

Inicializar esquema: `java -jar target/starbank-1.0-SNAPSHOT.jar --postgres --init-db`  
Crear admin: `java -jar target/starbank-1.0-SNAPSHOT.jar --postgres --crear-admin`

Pruebas JDBC (`*IT`) usan BD de prueba: `STARBANK_DB_TEST_URL`, `STARBANK_DB_TEST_USER`, `STARBANK_DB_TEST_PASSWORD` (la URL debe contener `test`). Si no están configuradas, se omiten.

## HTTPS

El modo cliente-servidor habitual usa HTTPS en loopback. Configure variables privadas (no versionadas):

- `STARBANK_TLS_KEYSTORE`, `STARBANK_TLS_CLAVE`, `STARBANK_TLS_TIPO` (servidor)
- `STARBANK_TLS_TRUSTSTORE`, `STARBANK_TLS_TRUSTSTORE_CLAVE`, `STARBANK_TLS_TRUSTSTORE_TIPO` (cliente)

No deshabilite la validación de certificados. No publique keystores, truststores con secretos ni contraseñas.

## Scripts privados (Linux)

En `~/.config/starbank/` se pueden mantener scripts privados:

- `run-server.sh`: carga PostgreSQL y TLS, inicia servidor HTTPS en 8443.
- `run-client.sh`: carga truststore TLS e inicia GUI remota en `https://localhost:8443` (permite varias instancias).
- `run-gui.sh`: conserva modo local PostgreSQL.
- `run-all.sh`: inicia servidor si no está disponible y luego abre cliente.

## Pruebas

```bash
./mvnw -B -ntp clean verify
```

## Notas

- Clonar el repositorio **no** copia datos de PostgreSQL; la BD se configura por entorno.
- No se deben publicar credenciales, `.env`, keystores privados o datos reales.
- Los módulos Solicitudes y Reportes quedan pendientes para integración posterior.
