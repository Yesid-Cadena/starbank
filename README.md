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
- **GUI PostgreSQL**: configurar variables y ejecutar `--gui --postgres`
- **CLI menú**: `--menu` (con `--memoria` o `--postgres`)
- **Servidor (fase 1/2, auth + banca cliente remota)**: `java -jar target/starbank-1.0-SNAPSHOT.jar --servidor --postgres --puerto=8080` (por defecto HTTP loopback de desarrollo; TLS opcional con `STARBANK_TLS_KEYSTORE` y `STARBANK_TLS_CLAVE`)
- **GUI remota**: `java -jar target/starbank-1.0-SNAPSHOT.jar --gui --remoto --api=http://127.0.0.1:8080`

## PostgreSQL

Variables de entorno:

- `STARBANK_DB_URL` (ej. `jdbc:postgresql://localhost:5432/starbank`)
- `STARBANK_DB_USER`
- `STARBANK_DB_PASSWORD`

Inicializar esquema: `java -jar target/starbank-1.0-SNAPSHOT.jar --postgres --init-db`  
Crear admin: `java -jar target/starbank-1.0-SNAPSHOT.jar --postgres --crear-admin`

Pruebas JDBC (`*IT`) usan BD de prueba: `STARBANK_DB_TEST_URL`, `STARBANK_DB_TEST_USER`, `STARBANK_DB_TEST_PASSWORD` (la URL debe contener `test`). Si no están configuradas, se omiten.

## Pruebas

```bash
./mvnw -B -ntp clean verify
```

## Notas

- Clonar el repositorio **no** copia datos de PostgreSQL; la BD se configura por entorno.
- No se deben publicar credenciales, `.env` o datos reales.
