![Logo de UranusData](../public/logo-largo-color.svg)

# UranusData · Backend Spring Boot

API REST de UranusData y único backend del proyecto. Sustituyó al backend de Laravel, que
ya se eliminó del repositorio, conservando la misma URL base (http://localhost:8000/api) y
los mismos nombres de campo en el JSON, para que el frontend Angular no tuviera que cambiar.
Esa es la razón de que algunos campos tengan nombres poco habituales.

## Guías de esta carpeta

- 🐳 [Instalación con Docker](./instalacion_docker.md) — levanta API, PostgreSQL, correo y frontend en contenedores
- ☕ [Ejecutar y depurar sin Docker](./depuracion_local.md) — compilar con el wrapper de Maven y enganchar el depurador

## Requisitos

| Herramienta | Versión | |
| --- | --- | --- |
| [Git](https://git-scm.com/downloads) | cualquiera | descargar el repositorio |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | cualquiera | PostgreSQL, el buzón de correo y las pruebas |
| [JDK Temurin](https://adoptium.net/) | **25** | compilar y ejecutar en local |


Comprueba la versión de Java antes de empezar:

```bash
java -version
```

Si no dice 25, el proyecto no compilará.

---

## Descargar el proyecto

```bash
git clone https://github.com/juandiegomm27/UranusData.git
```

```bash
cd UranusData
```

---

## Preparar el entorno

### Crear el archivo **.env** en la raíz

```bash
printf 'JWT_SECRET=%s\n' "$(openssl rand -base64 48)" > .env
```

Si no tienes **openssl**, crea el archivo a mano con una línea **JWT_SECRET=** y al menos
32 bytes aleatorios detrás.

### Levantar la base de datos y el buzón de correo

```bash
docker compose up -d postgres mailpit
```

```bash
docker compose ps
```

---

## Construir

Desde la carpeta **spring-backend**:

```bash
cd spring-backend
```

Compilar y empaquetar sin ejecutar las pruebas:

```bash
.\mvnw.cmd clean package -DskipTests
```

---

## Ejecutar

### Opción A — en local

```bash
.\mvnw.cmd spring-boot:run
```

Queda lista cuando el log muestra **Tomcat started on port 8000 (http) with context
path '/api'** seguido de **Started UranusdataApplication**. Los detalles de depuración
están en [depuracion_local.md](./depuracion_local.md).

### Opción B — dentro de Docker

```bash
docker compose up -d --build spring-backend
```

## Comprobar que funciona

```bash
curl -X POST http://localhost:8000/api/login -H "Content-Type: application/json" -d "{\"documento\":\"1234567892\",\"password\":\"1234567890\"}"
```

Debe responder 200 con un JSON que incluye "success": true y un token.

| Servicio | URL |
| --- | --- |
| API | http://localhost:8000/api |
| Buzón de correo  | http://localhost:8025 |
| pgAdmin | http://localhost:5050 |

---

## Ejecutar las pruebas

```bash
.\mvnw.cmd test
```

**Docker Desktop tiene que estar corriendo.** Las pruebas levantan su propio PostgreSQL
con Testcontainers, independiente del de Docker Compose, así que no tocan tus datos de
desarrollo.

---

## Base de datos

El esquema lo crea **Flyway** al arrancar, a partir de los archivos de
**src/main/resources/db/migration**:

| Migración | Contenido |
| --- | --- |
| **V1__nucleo.sql** | 20 tablas del núcleo |
| **V2__complementarias.sql** | 4 tablas de apoyo: recuperación de contraseña, notificaciones, historial de bajas y movimientos |
| **V3__catalogos.sql** | roles, estados, tipos, ubicaciones y marcas |
| **V4__usuarios_prueba.sql** | 15 usuarios de prueba |
| **V5__usuario_bloqueado.sql** | un usuario en estado Bloqueado |
| **V6__inventario_demostracion.sql** | 7 equipos, 2 vínculos padre–componente y lotes de accesorios |
| **V7__catalogos_mantenimiento.sql** | tipos y estados de mantenimiento |
| **V8__datos_accesorios.sql** | catálogo de accesorios y sus existencias por ubicación |

Las ocho juntas dejan la base lista para trabajar: estructura y datos de prueba. Es lo
que hace que un compañero pueda clonar el repositorio y tener el sistema funcionando sin
ejecutar una sola línea de SQL a mano.

ddl-auto está en validate: Hibernate **no** modifica el esquema, solo comprueba que
las entidades cuadran con lo que creó Flyway.

> **Una migración ya aplicada no se edita.** Flyway guarda el checksum de cada archivo;
> si cambias uno que ya corrió, la base de cualquiera que lo tenga aplicado deja de
> arrancar con *Migration checksum mismatch*. Los cambios de esquema van siempre en una
> migración nueva. La única excepción es durante el desarrollo, cuando se borra la base
> entera y se vuelve a crear desde cero (ver «Empezar de cero»).

### Usuarios de prueba

Todos comparten la contraseña **1234567890**.

| Documento | Rol | Estado |
| --- | --- | --- |
| 1234567890 | Docente | Activo |
| 1234567891 | Técnico | Activo |
| 1234567892 | Gerente | Activo |
| 1000000001 – 1000000005 | Docente | Activo |
| 1000000006 | Docente | **Inactivo** |
| 1000000007 – 1000000010 | Técnico | Activo |
| 1000000011 – 1000000012 | Gerente | Activo |
| 1000000013 | Docente | **Bloqueado** |

### Empezar de cero

Para borrar los datos y que Flyway vuelva a crearlo todo:

```bash
docker compose down -v
```

```bash
docker compose up -d postgres mailpit
```

El `-v` es lo que importa: borra el volumen, no solo los contenedores. Al volver a
arrancar el backend, Flyway encuentra la base vacía y aplica V1 a V8 en orden.

Si trabajas contra un PostgreSQL instalado en Windows en vez del de Docker, el
equivalente es vaciar el esquema:

```powershell
psql -h localhost -U uranusdata_user -d uranusdata -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
```

Hazlo también cada vez que **edites una migración ya aplicada**: es la forma de que
Flyway vuelva a leerlas todas sin chocar con el checksum viejo.