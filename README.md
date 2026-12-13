![Logo de UranusData](public/logo-largo-color.svg)

UranusData es una plataforma centralizada que digitaliza y automatiza el control de
inventario de la I.E. Santa Isabel de Hungría. Permite seguir la trazabilidad de los
equipos registrados y gestionar su ciclo de vida mediante módulos de reservas, préstamos
y mantenimientos preventivos o correctivos.

---

##  Arquitectura

El sistema son dos piezas: una aplicación web y una API.

- **Frontend:** Angular 22. Interfaz y experiencia de usuario.
- **Backend:** Spring Boot 4 sobre Java 25, con PostgreSQL 17. Expone una API REST y
  concentra la lógica de negocio.

El backend es un **monolito modular**: una sola aplicación que se despliega entera,
dividida por dentro en módulos con fronteras claras.

```
com.uranusdata
├── shared              Respuestas de la API, errores, CORS, correo, límites de peticiones
├── auth                Login, logout y recuperación de contraseña
├── usuarios            Perfil propio y gestión de usuarios
├── dashboard           Los números del panel de inicio
├── reservas            Solicitud, revisión y catálogo de lo reservable
└── inventario
    ├── equipos         Activos con serial, catálogos e historial de bajas
    ├── accesorios      Repuestos por cantidad y sus existencias por ubicación
    └── exportacion     Descarga del inventario en Excel (Apache POI)
```

Cada módulo se divide siempre igual, y esas son sus fronteras:

| Capa | Qué hace | Qué no hace |
| --- | --- | --- |
| `controller` | Recibe la petición y devuelve la respuesta | Nunca toca la base de datos |
| `service` | Las reglas de negocio y las transacciones | No sabe de HTTP |
| `repository` | Todo el SQL y el acceso por JPA | No decide nada |
| `domain` | Las entidades | — |
| `dto` | Lo que entra y sale en JSON | — |


### Migración en curso

El backend original en Laravel ya se eliminó del repositorio: Spring Boot es el único
backend. Conserva la misma URL base y los mismos nombres de campo en el JSON, así que el
frontend no tuvo que cambiar.

| Módulo | Estado |
| --- | --- |
| Autenticación (login y logout) | ✅ migrado |
| Recuperación de contraseña | ✅ migrado |
| Perfil de usuario | ✅ migrado |
| Gestión de usuarios | ✅ migrado |
| Inventario: equipos, accesorios, bajas y exportación a Excel | ✅ migrado |
| Mantenimiento | ⏳ parcial: se envía a mantenimiento desde inventario, falta el módulo propio |
| Reservas, préstamos y dashboard | ⏳ pendientes de migrar |


---

## 🚀 Cómo descargar, construir y ejecutar

### Camino rápido, todo con Docker

Solo necesitas [Git](https://git-scm.com/downloads) y
[Docker Desktop](https://www.docker.com/products/docker-desktop/).

```bash
git clone https://github.com/juandiegomm27/UranusData.git
```

```bash
cd UranusData
```

Crea el archivo **.env** en la raíz con el secreto de los tokens:

```bash
printf 'JWT_SECRET=%s\n' "$(openssl rand -base64 48)" > .env
```

Levanta el stack actual, que son cuatro contenedores:

```bash
docker compose up -d --build postgres mailpit spring-backend frontend
```

Cuando termine, abre **http://localhost:4200**. La base de datos y los datos de prueba se
crean solos con Flyway al arrancar el backend.

### En local, con los scripts de npm

Angular vive en la raíz del repositorio. Necesitas
[Node.js LTS](https://nodejs.org/es/download/) y, para el backend, el
[JDK 25](https://adoptium.net/).

```bash
npm ci
```

Levanta la base de datos y el buzón de correo, que sí van en contenedores:

```bash
npm run start:db
```

Y arranca Angular y Spring Boot juntos:

```bash
npm start
```

| Script | Qué levanta |
| --- | --- |
| **npm start** | Angular + Spring Boot, el stack actual |
| **npm run start:frontend** | solo Angular, en el 4200 |
| **npm run start:backend** | solo Spring Boot, en el 8000 |
| **npm run start:db** | PostgreSQL y Mailpit en Docker |


---


## Guías completas

| Guía | |
| --- | --- |
| [Spring Boot con Docker](./spring-backend/instalacion_docker.md) | levantar el sistema actual en contenedores |
| [Spring Boot sin Docker](./spring-backend/depuracion_local.md) | compilar, ejecutar y depurar en tu máquina |
| [README del backend Spring Boot](./spring-backend/README_BACKEND_SPRING-BOOT.md) | arquitectura, módulos, base de datos y usuarios de prueba |
| [Documentación de la API REST](./DOCUMENTATION.md) | endpoints, formatos de respuesta y códigos de estado |
| [Errores y soluciones](./ERRORES.md) | fallos que ya nos pasaron, su causa real y cómo se arreglaron |

---

## 🔑 Roles y funcionalidades

| Rol |  |
| --- | --- |
| Docente | Consultar disponibilidad, solicitar reservas y seguir sus préstamos |
| Técnico | Registrar inventario, enviar y cerrar mantenimientos, entregar y recibir equipos |
| Gerente | Gestión de usuarios, supervisión de inventario, mantenimientos y préstamos |

## 👤 Credenciales de prueba

Todos los usuarios de prueba comparten la contraseña **1234567890**.

| Documento | Nombre | Rol |
| --- | --- | --- |
| 1234567890 | Juan Diego Medina Mahecha | Docente |
| 1234567891 | Juan Diego Medina Mahecha | Técnico |
| 1234567892 | Juan Diego Medina Mahecha | Gerente |

La lista completa, con los usuarios en estado inactivo y bloqueado que sirven para probar
esos caminos, está en
[spring-backend/README_BACKEND_SPRING-BOOT.md](./spring-backend/README_BACKEND_SPRING-BOOT.md).




## 👥 Autores

- Juan Diego Medina Mahecha
- Sofia Avila Martinez
- Juan David Bernal Torres
- Juan Camilo Aguirre Rojas

## 📄 Licencia

Proyecto académico para el SENA · Sistema Integrado de Gestión
