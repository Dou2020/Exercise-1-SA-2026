# API de inscripción de estudiantes y asignación de cursos

Ejercicios individuales E1–E5 · Software Avanzado · Ingeniería en Ciencias y Sistemas · CUNOC · USAC.

API REST de una unidad académica ficticia. Permite registrar estudiantes y cursos, asignar cursos a un estudiante respetando el cupo, y consultar los cursos de cada estudiante. «Asignar curso» está construido como un slice **REPR** con un **Command** como entrada del caso de uso. Las entradas se validan con **Jakarta Bean Validation**, todos los errores usan **Problem Details (RFC 9457)** y el contrato **OpenAPI** describe las respuestas de éxito y de error.

Desde E3 la API usa **PostgreSQL** (Docker Compose, volumen persistente, credenciales fuera de Git) y **Flyway** lleva las restricciones que dependen de los datos a la base de datos. Asignar un curso **registra la fecha de asignación y descuenta un lugar del cupo disponible en una sola transacción**: si no hay cupo, no cambia nada. Un endpoint nuevo consulta los estudiantes asignados a un curso en un rango de fechas, con una consulta parametrizada.

Desde E4 la API se protege con **Spring Security y JWT**. La cadena de filtros es sin estado: solo el inicio de sesión y la documentación son públicos, y todo lo demás exige un token `Bearer`. La API emite el token con su propio inicio de sesión (contraseñas en **BCrypt**) y valida su firma, su vigencia y su emisor en cada petición. Además del rol, las escrituras exigen un **permiso**: registrar un curso pide `courses:write`, y quien no lo tiene recibe **403**. Los 401 y 403 salen en el mismo formato Problem Details que el resto de errores.

Desde E5 la API se distribuye como **imagen de Docker Hub** y se diagnostica sin abrir el código: `docker compose up -d` la levanta con PostgreSQL sin compilar nada, `/actuator/health` dice si puede atender, y el log sale en **JSON** con un identificador por petición.

## Contenido

- [Requisitos](#requisitos)
- [Ejecución](#ejecución)
- [Imagen, health check y log JSON](#imagen-health-check-y-log-json)
- [Pruebas](#pruebas)
- [Endpoints y reglas de negocio](#endpoints-y-reglas-de-negocio)
- [Seguridad](#seguridad)
- [Cómo obtener un token](#cómo-obtener-un-token)
- [Ejemplos con curl](#ejemplos-con-curl)
- [Formato uniforme de errores](#formato-uniforme-de-errores)
- [Contrato OpenAPI](#contrato-openapi)
- [Arquitectura](#arquitectura)
- [Decisiones de diseño](#decisiones-de-diseño)
- [Estructura del repositorio](#estructura-del-repositorio)

## Requisitos

- **Docker** con Compose v2. Es lo único necesario para ejecutar la API desde su imagen; también lo usan las pruebas (Testcontainers).
- **JDK 21 o superior**, solo para desarrollar o ejecutar las pruebas.
- Maven no hace falta: el proyecto trae el Maven Wrapper (`./mvnw`), que descarga la versión correcta la primera vez.

| Componente | Versión |
| :--- | :--- |
| Java | 21 (también corre en 25) |
| Spring Boot | 4.2.0 (Spring MVC, Data JPA, JDBC, Validation, Flyway) |
| Seguridad | Spring Security 7 como servidor de recursos OAuth 2.0 (JWT HS256 con Nimbus), BCrypt |
| Base de datos | PostgreSQL 16 (`postgres:16-alpine`) en Docker Compose |
| Migraciones | Flyway (con `flyway-database-postgresql`) |
| OpenAPI / Swagger UI | springdoc-openapi 3.2.1 |
| Diagnóstico | Spring Boot Actuator (solo `health`), log estructurado en Elastic Common Schema |
| Imagen | `eclipse-temurin:21-jre-alpine`, publicada por GitHub Actions |
| Pruebas | JUnit, Mockito, AssertJ, MockMvc, spring-security-test, Testcontainers 2 |

## Ejecución

### Desde la imagen publicada

```bash
cp .env.example .env          # una sola vez; luego cambie los valores change_me
docker compose up -d --wait   # descarga doueduar2020/academic-api:1.0.0 y espera a que esté lista
curl http://localhost:8080/actuator/health
```

`JWT_SECRET` debe tener al menos 32 bytes (`openssl rand -base64 48`). Si el puerto 8080 está ocupado, cambie `APP_PORT` en `.env`.

### Desde el código

```bash
docker compose up -d postgres # solo PostgreSQL 16, en 127.0.0.1:5434 y con volumen persistente
./mvnw spring-boot:run        # Flyway aplica las migraciones al arrancar
```

En ambos casos la API queda en `http://localhost:8080`, así que no pueden correr a la vez en el mismo puerto. En Windows: `mvnw.cmd spring-boot:run`.

Sin Docker Compose ni `.env`, `./mvnw spring-boot:test-run` arranca la API con un PostgreSQL desechable en Testcontainers (los datos se pierden al detenerla). En ese modo la clave JWT y las cuentas son las ficticias de [src/test/resources/config/application.properties](src/test/resources/config/application.properties) (`coordinador.prueba` y `asistente.prueba`), que solo sirven para pruebas.

### Base de datos y credenciales

- [docker-compose.yml](docker-compose.yml) levanta la API y `postgres:16-alpine`, y guarda los datos en el volumen `academic-data`: sobreviven a `docker compose down` y a reinicios. `docker compose down -v` borra el volumen y la siguiente ejecución empieza vacía, con los id desde 1.
- Las credenciales **no están en Git**: ni la de la base de datos, ni la clave de firma de los JWT, ni las contraseñas del personal. [.env.example](.env.example) es la plantilla versionada, con los nombres de las variables y valores de ejemplo que no sirven; la copia `.env` está en `.gitignore`. Compose lee `.env` para la base de datos y la API, y falla de inmediato si falta una variable obligatoria. Fuera de Compose, la aplicación lo importa con `spring.config.import=optional:file:.env[.properties]`; las variables de entorno reales tienen prioridad.
- Los puertos se publican solo en `127.0.0.1`. El de PostgreSQL es el **5434** del host, para no chocar con un PostgreSQL ya instalado (5432).

| Variable | Valor por defecto | Uso |
| :--- | :--- | :--- |
| `APP_PORT` | `8080` | Puerto del host para la API en Compose |
| `APP_PROFILES` | `docker` | Perfil de la API en Compose: `docker` escribe el log en JSON; `default`, en texto |
| `DB_HOST` | `localhost` | Host de PostgreSQL. Dentro de Compose la API usa el servicio `postgres` |
| `DB_PORT` | `5434` | Puerto de PostgreSQL publicado por Compose |
| `DB_NAME` | `academic_db` | Base de datos |
| `DB_USER` | `academic_user` | Usuario |
| `DB_PASSWORD` | (sin valor) | Contraseña; obligatoria en `.env` |
| `JWT_SECRET` | (sin valor) | Clave HMAC con la que la API firma y valida sus JWT. Obligatoria y de **al menos 32 bytes**; si falta o es más corta, la API no arranca. Genere una con `openssl rand -base64 48` |
| `JWT_TTL` | `30m` | Vigencia de cada token (`30m`, `1h`, …) |
| `APP_COORDINATOR_USERNAME` / `APP_COORDINATOR_PASSWORD` | (sin valor) | Cuenta del coordinador (todos los permisos). Obligatorias |
| `APP_ASSISTANT_USERNAME` / `APP_ASSISTANT_PASSWORD` | (sin valor) | Cuenta del asistente (sin `courses:write`). Obligatorias |

Las dos cuentas del personal se crean al arrancar si no existen, con la contraseña en BCrypt. Una cuenta que ya existe nunca se modifica: cambiar la contraseña en `.env` después del primer arranque no la cambia en la base (para eso, `docker compose down -v`). El log solo registra los roles creados, nunca usuarios ni contraseñas.

| Recurso | URL |
| :--- | :--- |
| API | `http://localhost:8080/api/...` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Contrato escrito | `http://localhost:8080/openapi.yaml` (copia de [docs/openapi.yaml](docs/openapi.yaml)) |
| Contrato generado | `http://localhost:8080/v3/api-docs` |
| Salud | `http://localhost:8080/actuator/health` |

Para generar un JAR ejecutable: `./mvnw package` y luego `java -jar target/academic-api-1.0.0.jar`.

## Imagen, health check y log JSON

### La imagen

| | |
| :--- | :--- |
| Imagen | [`doueduar2020/academic-api`](https://hub.docker.com/r/doueduar2020/academic-api) |
| Etiqueta | `1.0.0`, la `<version>` del `pom.xml` |
| Usuario | `app`, sin privilegios |
| Perfil por defecto | `docker` (log en JSON) |

```bash
docker pull doueduar2020/academic-api:1.0.0          # descargarla
docker compose up -d --wait                          # ejecutarla con su base (ver «Ejecución»)
docker build -t doueduar2020/academic-api:1.0.0 .    # construirla desde el código
```

El [Dockerfile](Dockerfile) tiene dos etapas. La primera compila con el JDK y Maven; a la final solo pasan el JRE y el JAR. Ningún secreto entra en la imagen: [.dockerignore](.dockerignore) deja fuera `.env`, y las credenciales llegan por variables de entorno al ejecutarla.

**Publicación.** [ci.yml](.github/workflows/ci.yml) corre las pruebas, construye la imagen, la sube a Docker Hub y comprueba que el sistema arranca con la recién publicada. Publican un push a `main` (`1.0.0` y `latest`) y un tag `v*` (solo `1.0.0`):

```bash
git tag v1.0.0 && git push origin v1.0.0
```

Necesita dos secretos en *Settings → Secrets and variables → Actions*: `DOCKERHUB_USERNAME` y `DOCKERHUB_TOKEN`, un token personal con permiso *Read & Write*. Para publicar otra versión se cambia la `<version>` del `pom.xml` y la etiqueta en `docker-compose.yml`; si no coinciden, el workflow falla antes de subir nada.

### El health check

```bash
curl http://localhost:8080/actuator/health
```

```json
{"groups":["liveness","readiness"],"status":"UP"}
```

| Ruta | Pregunta que responde | Con PostgreSQL caído |
| :--- | :--- | :--- |
| `/actuator/health/liveness` | ¿El proceso sigue vivo? | `200` `{"status":"UP"}`: reiniciar la API no arregla la base |
| `/actuator/health/readiness` | ¿Puede atender peticiones? Incluye la base de datos | `503` `{"status":"DOWN"}` en 3 s |
| `/actuator/health` | Resumen de todo | `503` `{"status":"DOWN"}` |

Las tres son públicas y no muestran componentes ni detalles. El `HEALTHCHECK` de la imagen consulta la readiness, así que `docker compose ps` marca la API `healthy` solo si también responde la base. PostgreSQL tiene su propio health check (`pg_isready`), y la API espera a que pase antes de arrancar.

`health` es lo único de Actuator que se expone: `/actuator`, `/actuator/env`, `/actuator/metrics` y los demás responden 401 sin token y 404 con uno.

### El log JSON

El perfil `docker` escribe un objeto JSON por línea, en formato Elastic Common Schema. La imagen lo trae activo; sin él, el log sale en texto.

```bash
docker compose logs --no-log-prefix app                            # JSON
APP_PROFILES=default docker compose up -d                          # texto, en Compose
./mvnw spring-boot:run -Dspring-boot.run.profiles=docker           # JSON, desde el código
```

Una petición sin token, tal como quedó en el log:

```json
{"@timestamp":"2026-12-30T03:27:07.790408785Z","log":{"level":"INFO","logger":"gt.edu.cunoc.academic.shared.web.RequestTracingFilter"},"process":{"pid":1,"thread":{"name":"http-nio-8080-exec-5"}},"service":{"name":"academic-api","version":"1.0.0"},"message":"GET /api/students/1/courses -> 401 (1 ms)","traceId":"soporte-2026-002","ecs":{"version":"8.11"}}
```

**Correlación.** [RequestTracingFilter](src/main/java/gt/edu/cunoc/academic/shared/web/RequestTracingFilter.java) da un `traceId` a cada petición. Está en todas sus líneas de log, en la cabecera `X-Trace-Id` de la respuesta y en el cuerpo de los errores. Con el valor que reporta un cliente se encuentra lo que pasó:

```bash
docker compose logs --no-log-prefix app | jq -c 'select(.traceId == "soporte-2026-002")'
```

El cliente puede enviar su propio `X-Trace-Id` (letras, dígitos y guiones, hasta 64). Cualquier otro valor se descarta y la API genera uno, para que nadie pueda escribir texto suyo en el log.

**Sin datos sensibles.** Por cada petición se registra el método, la ruta, el estado y la duración; nunca la consulta (`?…`), las cabeceras ni el cuerpo, donde viajan tokens, contraseñas y datos de estudiantes. Además, cuando PostgreSQL rechaza una fila repetida, el log dice qué restricción falló pero no los valores, que incluirían el carné.

Las respuestas completas, con la base caída y la búsqueda de datos sensibles, están en [docs/evidencia/distribucion.md](docs/evidencia/distribucion.md).

## Pruebas

```bash
./mvnw test                                              # toda la suite (necesita Docker)
./mvnw test -Dtest=AssignCourseUseCaseTest               # una clase
./mvnw test -Dtest='ApiContractTest$ListCourseStudents'  # un grupo anidado
```

Las pruebas de integración no usan la base de Compose: cada contexto de Spring levanta su propio PostgreSQL 16 en Testcontainers ([TestcontainersConfiguration](src/test/java/gt/edu/cunoc/academic/TestcontainersConfiguration.java), misma imagen que Compose), y Flyway aplica las mismas migraciones que en ejecución normal. Tampoco dependen de `.env`: [src/test/resources/config/application.properties](src/test/resources/config/application.properties) trae una clave JWT y unas cuentas ficticias. Las peticiones de `ApiContractTest` llegan autenticadas con [TestTokens](src/test/java/gt/edu/cunoc/academic/TestTokens.java), un `jwt()` de spring-security-test con el rol y los permisos que salen de `Role.permissions()`. `SecurityIntegrationTest` usa el inicio de sesión real y tokens firmados de verdad.

| Tipo | Clases | Qué comprueba |
| :--- | :--- | :--- |
| Unitarias, sin Spring | `AssignCourseUseCaseTest`, `RegisterStudentUseCaseTest`, `RegisterCourseUseCaseTest`, `ListStudentCoursesUseCaseTest`, `ListCourseStudentsUseCaseTest`, `CourseTest`; desde E4 `LoginUseCaseTest`, `SeedStaffUseCaseTest`, `RoleTest`, `JwtPropertiesTest`, `StaffAccountsPropertiesTest` | Reglas de negocio y su orden, con los puertos reemplazados por dobles de Mockito. Por ejemplo, si el curso está repetido no se reserva cupo, y el rango `from`–`to` se convierte a `[from 00:00, to + 1 día 00:00)` en hora de Guatemala. En E4: un usuario inexistente también compara la contraseña y recibe el mismo error; el arranque no sobrescribe cuentas existentes ni guarda la contraseña sin hash; el asistente no tiene `courses:write`; una clave JWT de menos de 32 bytes o una variable ausente impiden el arranque. |
| Contrato HTTP | `ApiContractTest` (MockMvc + PostgreSQL) | Códigos 200, 201, 400, 404, 409, 415, 406 y 422; cuerpos de éxito; Problem Details con `errors` y mensajes en español; `Content-Type: application/problem+json`. Para «Estudiantes asignados»: bordes del rango incluidos, comparación en hora de Guatemala, rango invertido, fecha ausente o mal formada e intentos de inyección SQL. |
| Transacción | `AssignCourseTransactionTest` | Asignar descuenta un lugar y guarda la fecha; sin cupo no se escribe nada; si el `INSERT` de la asignación falla después de descontar el lugar, la transacción lo devuelve |
| Restricciones de la base | `DatabaseConstraintsTest` | Con SQL directo, sin pasar por los casos de uso: carné único, código único, curso no repetido por estudiante, lugares disponibles nunca negativos ni mayores que el cupo, cupo mayor que cero |
| Seguridad | `SecurityIntegrationTest` (MockMvc + PostgreSQL) | Inicio de sesión real: 200 con un token cuyos claims son el emisor, el rol y sus permisos; 401 con el mismo mensaje para contraseña incorrecta y usuario inexistente; 400 con campos vacíos. Acceso válido con el token del inicio de sesión. **401** sin token (`WWW-Authenticate: Bearer`) y con un token mal formado, firmado con otra clave, vencido o de otro emisor (`error="invalid_token"`). **403** para el asistente que registra un curso; 403 para un token con el rol pero sin permisos (la escritura se decide por permiso) y para uno sin rol en una consulta. La documentación es pública |
| Diagnóstico | Desde E5: `DiagnosticsIntegrationTest` (MockMvc + PostgreSQL); `RequestTracingFilterTest` y `JsonLogTest`, sin Spring | La salud es pública y sin detalles, y nada más de Actuator se expone, ni con token. El `traceId` es el mismo en la cabecera, el cuerpo y el log; un id inseguro del cliente se reemplaza. Con el perfil `docker` cada línea es un objeto JSON. El log no contiene la contraseña, el usuario, el token ni el carné de una fila rechazada |
| Concurrencia | `AssignCourseConcurrencyTest` | Diez estudiantes piden a la vez un curso con cupo 3: se aceptan exactamente 3, quedan 3 filas y el cupo disponible termina en 0 |

## Endpoints y reglas de negocio

| Operación | Acceso | Éxito | Reglas | Errores |
| :--- | :--- | :--- | :--- | :--- |
| `POST /api/auth/login` · iniciar sesión | Pública | **200** | Usuario y contraseña correctos; devuelve el JWT | 400 · 401 |
| `POST /api/students` · registrar estudiante | Permiso `students:write` | **201** | El carné es único | 400 · 401 · 403 · 409 |
| `POST /api/courses` · registrar curso | Permiso **`courses:write`** (solo el coordinador) | **201** | El código es único; el cupo es mayor que cero | 400 · 401 · 403 · 409 |
| `POST /api/students/{id}/courses` · asignar curso | Permiso `enrollments:write` | **201** | El estudiante y el curso existen; el curso no está repetido; hay cupo. Registra la asignación con su fecha y descuenta un lugar del cupo disponible **en una sola transacción**; si no hay cupo, no cambia nada | 400 · 401 · 403 · 404 · 409 · 422 |
| `GET /api/students/{id}/courses` · cursos del estudiante | Rol `COORDINATOR` o `ASSISTANT` | **200** | El estudiante existe | 400 · 401 · 403 · 404 |
| `GET /api/courses/{code}/students?from=…&to=…` · estudiantes asignados | Rol `COORDINATOR` o `ASSISTANT` | **200** | El rango no está invertido; el curso existe. Filtra por fecha de asignación, ambos días incluidos, en hora de Guatemala | 400 · 401 · 403 · 404 |

Además, cualquier operación puede responder **406** si el cliente no acepta JSON y **500** ante una falla inesperada. Los `POST` responden **415** si el cuerpo no es JSON. La seguridad se revisa antes que todo lo demás: sin un token válido la respuesta es 401 aunque el cuerpo también sea inválido.

### Qué valida cada petición

| Campo | Restricción (Bean Validation en el Request) |
| :--- | :--- |
| `carne` | Obligatorio; exactamente 9 dígitos |
| `name` (estudiante y curso) | Obligatorio; hasta 120 caracteres |
| `email` | Obligatorio; formato de correo; hasta 254 caracteres. Se guarda en minúsculas |
| `code` | Obligatorio; letras, dígitos y guiones, hasta 20. Se guarda en mayúsculas |
| `capacity` | Obligatorio; mayor que cero |
| `courseId` | Obligatorio; entero positivo |
| `{id}` de la ruta | Entero positivo |
| `{code}` de la ruta | Letras, dígitos y guiones, hasta 20. Se busca sin distinguir mayúsculas |
| `from`, `to` (consulta) | Obligatorios; fecha ISO `AAAA-MM-DD`; `from` no puede ser posterior a `to` |

### Orden de validación y elección del código

Cada petición se evalúa en este orden y responde con el primer código que aplique. Es la convención vista en clase:

0. **¿Trae un token válido con el permiso o el rol que pide la operación?** Si no, **401** o **403**. Lo resuelve la cadena de seguridad antes de llegar al endpoint.
1. **¿La forma es válida?** Si no, **400**: JSON roto, campo o parámetro ausente, formato o rango incorrecto. Lo resuelve Bean Validation antes de llegar al caso de uso; el rango de fechas invertido lo revisa el caso de uso antes de buscar el curso.
2. **¿Existe el recurso?** Si no, **404**: estudiante o curso inexistente.
3. **¿Choca con el estado actual?** Si sí, **409**: carné, código o asignación repetidos.
4. **¿Viola otra regla?** Si sí, **422**: el curso no tiene cupo, que es un límite.

«El cupo es mayor que cero» aparece en el enunciado como regla, pero es un **rango sobre la propia entrada**, así que se valida en la forma (`@Positive`) y responde **400**. El dominio (`Course`) y la base de datos (`CHECK capacity > 0`) lo vuelven a garantizar.

## Seguridad

La configuración está en [SecurityConfiguration](src/main/java/gt/edu/cunoc/academic/configuration/SecurityConfiguration.java).

**Cadena sin estado.** La API es un servidor de recursos OAuth 2.0 que valida sus propios JWT. No usa sesiones (`STATELESS`), cookies, formulario de inicio de sesión ni HTTP Basic, así que CSRF no aplica y está desactivado. Cada petición trae su token en `Authorization: Bearer <token>` y la API lo valida sola, sin consultar la base de datos.

**Rutas públicas (mínimas y explícitas):** `POST /api/auth/login`, la documentación (`/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**`, `/openapi.yaml`), la salud (`/actuator/health/**`) y `/error`. Todo lo demás exige token (`anyRequest().authenticated()`).

**Roles y permisos.** Cada cuenta tiene un rol, y cada rol concede un conjunto fijo de permisos. La relación está en un solo lugar, [Role](src/main/java/gt/edu/cunoc/academic/identity/domain/Role.java):

| Rol | Permisos | Quién es |
| :--- | :--- | :--- |
| `COORDINATOR` | `courses:write`, `students:write`, `enrollments:write` | Coordinación académica |
| `ASSISTANT` | `students:write`, `enrollments:write` | Asistente de control académico: no crea cursos |

| Regla en la cadena | Rutas |
| :--- | :--- |
| `hasAuthority("courses:write")` | `POST /api/courses` |
| `hasAuthority("students:write")` | `POST /api/students` |
| `hasAuthority("enrollments:write")` | `POST /api/students/{id}/courses` |
| `hasAnyRole("COORDINATOR", "ASSISTANT")` | `GET /api/students/{id}/courses`, `GET /api/courses/{code}/students` |

Las escrituras se autorizan **por permiso, no por rol**: la cadena no sabe qué roles conceden `courses:write`. Para dar ese permiso a otro rol basta con cambiar `Role`, sin tocar la cadena. `SecurityIntegrationTest` lo comprueba con un token que trae el rol `ASSISTANT` pero ningún permiso: no puede registrar estudiantes.

**El token.** `POST /api/auth/login` emite un JWT HS256 firmado con `JWT_SECRET` ([JwtTokenIssuer](src/main/java/gt/edu/cunoc/academic/identity/infrastructure/security/JwtTokenIssuer.java)):

```json
{
  "iss": "academic-api",
  "sub": "asistente",
  "iat": 1797887320,
  "exp": 1797889120,
  "roles": ["ASSISTANT"],
  "permissions": ["enrollments:write", "students:write"]
}
```

Al recibirlo, la API valida la **firma** (HS256 con la misma clave), la **vigencia** (`exp` y `nbf`) y el **emisor** (`iss` debe ser `academic-api`). Un `JwtAuthenticationConverter` convierte `roles` en las autoridades `ROLE_<rol>` que comprueba `hasRole`, y `permissions` en autoridades sin prefijo (`courses:write`), las que comprueba `hasAuthority`.

**Contraseñas.** Se guarda solo su hash BCrypt (tabla `app_user`, migración `V6__create_app_user.sql`). Un usuario inexistente se compara contra un hash ficticio, así que tarda lo mismo y recibe el mismo mensaje que una contraseña incorrecta: «Usuario o contraseña incorrectos». Ni el `toString` del Request ni el del Command muestran la contraseña.

**401 y 403.** Ocurren en los filtros, antes de llegar a un controlador. El punto de entrada y el manejador de acceso denegado los entregan al `HandlerExceptionResolver` de Spring MVC. Así los arma el mismo `GlobalExceptionHandler` que el resto de errores, con `title`, `status`, `detail`, `instance` y `traceId`, y `Content-Type: application/problem+json`:

| Caso | Código | `WWW-Authenticate` | `detail` |
| :--- | :--- | :--- | :--- |
| Sin cabecera `Authorization` | 401 | `Bearer` | Se requiere un token de acceso (Authorization: Bearer) |
| Token mal formado, alterado, vencido o de otro emisor | 401 | `Bearer error="invalid_token"` | El token de acceso no es válido o ya venció |
| Usuario o contraseña incorrectos en el inicio de sesión | 401 | `Bearer` | Usuario o contraseña incorrectos |
| Token válido sin el permiso o el rol | 403 | — | No tiene permiso para realizar esta operación |

```json
{
  "title": "Acceso denegado",
  "status": 403,
  "detail": "No tiene permiso para realizar esta operación",
  "instance": "/api/courses",
  "traceId": "7f3a0c1d9b2e4f60a1c5d8e2b4967f13"
}
```

La respuesta nunca dice por qué un token es inválido (firma, vigencia o emisor): eso solo ayudaría a quien intenta falsificarlo.

## Cómo obtener un token

1. Defina en `.env` las variables `JWT_SECRET`, `APP_COORDINATOR_*` y `APP_ASSISTANT_*` (vea [Base de datos y credenciales](#base-de-datos-y-credenciales)) y arranque la API. Al arrancar se crean las dos cuentas.
2. Inicie sesión. Para no escribir la contraseña en la terminal, cargue `.env` en el shell:

   ```bash
   set -a; . ./.env; set +a
   curl -s -X POST http://localhost:8080/api/auth/login \
     -H 'Content-Type: application/json' \
     -d "{\"username\":\"$APP_COORDINATOR_USERNAME\",\"password\":\"$APP_COORDINATOR_PASSWORD\"}"
   ```

   ```json
   { "accessToken": "eyJraWQiOiJGaEVxNmRXc2NS…", "tokenType": "Bearer", "expiresIn": 1800 }
   ```

3. Guarde el token y envíelo en `Authorization: Bearer` en cada petición:

   ```bash
   TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' \
     -d "{\"username\":\"$APP_COORDINATOR_USERNAME\",\"password\":\"$APP_COORDINATOR_PASSWORD\"}" | jq -r .accessToken)

   curl -i http://localhost:8080/api/students/1/courses -H "Authorization: Bearer $TOKEN"
   ```

El token vence a los 30 minutos (`JWT_TTL`); después responde 401 y hay que iniciar sesión otra vez. No hay tokens de renovación. Para el asistente, use `APP_ASSISTANT_USERNAME` y `APP_ASSISTANT_PASSWORD`. En Swagger UI, el botón **Authorize** del «Contrato escrito» acepta el token.

### Evidencia: acceso válido, 401 y 403

- [docs/evidencia/seguridad.md](docs/evidencia/seguridad.md) tiene los comandos `curl` y las respuestas **observadas** (código, cabeceras y cuerpo) del inicio de sesión, de un acceso válido (201), de los dos 401 (sin token y con un token alterado) y del 403 (el asistente intenta registrar un curso).
- La colección [http/academic-api.http](http/academic-api.http) repite los mismos casos en las peticiones 32–39.

## Ejemplos con curl

Todas las peticiones llevan el token del coordinador en `$TOKEN` (vea [Cómo obtener un token](#cómo-obtener-un-token)).

```bash
# Registrar estudiante → 201
curl -i -X POST http://localhost:8080/api/students \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"carne":"202612345","name":"Ana López","email":"ana.lopez@ejemplo.com"}'

# Registrar curso con cupo 1 → 201
curl -i -X POST http://localhost:8080/api/courses \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"code":"IS-101","name":"Introducción a la programación","capacity":1}'

# Asignar el curso 1 al estudiante 1 → 201
curl -i -X POST http://localhost:8080/api/students/1/courses \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"courseId":1}'

# Cursos del estudiante 1 → 200
curl -i http://localhost:8080/api/students/1/courses -H "Authorization: Bearer $TOKEN"

# Estudiantes asignados a IS-101 en diciembre de 2026 → 200
curl -i 'http://localhost:8080/api/courses/IS-101/students?from=2026-12-01&to=2026-12-31' \
  -H "Authorization: Bearer $TOKEN"
```

Respuesta de la asignación:

```http
HTTP/1.1 201
Content-Type: application/json

{
  "studentId": 1,
  "courseId": 1,
  "courseCode": "IS-101",
  "courseName": "Introducción a la programación",
  "assignedAt": "2026-12-11T09:05:00-06:00"
}
```

Respuesta de «Estudiantes asignados»:

```json
[
  {
    "studentId": 1,
    "carne": "202612345",
    "name": "Ana López",
    "email": "ana.lopez@ejemplo.com",
    "assignedAt": "2026-12-11T09:05:00-06:00"
  }
]
```

La colección [http/academic-api.http](http/academic-api.http) tiene 45 peticiones en orden. Las dos primeras inician sesión como coordinador y como asistente. Siguen el flujo feliz, todos los casos negativos (400, 404, 409, 422, 406 y 415), los de seguridad (401, 403 y el acceso que sí concede el rol del asistente) y, desde E5, la salud y el `X-Trace-Id`. Se ejecuta sobre una base vacía (`docker compose down -v && docker compose up -d --wait`) desde VS Code con **REST Client**. Usa su sintaxis: las credenciales salen de `.env` con `{{$dotenv APP_…}}` y el token, de la respuesta con nombre `loginCoordinador`. Por eso no corre tal cual en el cliente HTTP de IntelliJ. El 2026-12-29 se envió completa a la API en su contenedor, con una base vacía, y las 45 respondieron el código que indica su título.

## Formato uniforme de errores

Todos los errores, tanto los de las reglas de negocio como los que produce Spring MVC (JSON roto, ruta inexistente, 405, 406, 415) y la cadena de seguridad (401, 403), salen de un único `@RestControllerAdvice`: [GlobalExceptionHandler](src/main/java/gt/edu/cunoc/academic/shared/errors/GlobalExceptionHandler.java). Usan Problem Details (RFC 9457) con `Content-Type: application/problem+json`.

| Miembro | Contenido |
| :--- | :--- |
| `title` | Resumen del tipo de error, en español (por ejemplo «Conflicto con el estado actual») |
| `status` | Código HTTP |
| `detail` | Explicación de esta ocurrencia («El curso no tiene cupo disponible») |
| `instance` | Ruta que falló |
| `traceId` | Identificador de la petición, el mismo de la cabecera `X-Trace-Id` y del log |
| `errors` | Solo en errores de forma: un `{field, message}` por campo inválido |

Error de forma:

```json
{
  "title": "Solicitud inválida",
  "status": 400,
  "detail": "La solicitud tiene campos inválidos",
  "instance": "/api/students",
  "errors": [
    { "field": "carne", "message": "El carné debe tener exactamente 9 dígitos" },
    { "field": "email", "message": "El correo no tiene un formato válido" },
    { "field": "name", "message": "El nombre es obligatorio" }
  ],
  "traceId": "b81e5f0c2a7d4936a4f1d09c6e3b7852"
}
```

Violación de una regla de negocio:

```json
{
  "title": "Regla de negocio incumplida",
  "status": 422,
  "detail": "El curso no tiene cupo disponible",
  "instance": "/api/students/2/courses",
  "traceId": "0d6c9a3f7b1e4852bb2f5a8e4c1d7096"
}
```

Los casos de uso no conocen HTTP: lanzan excepciones de aplicación (`shared/errors`), y el advice traduce cada tipo a su código. Para agregar un error nuevo basta con heredar de la clase que corresponde.

| Excepción base | Código | Excepciones concretas |
| :--- | :--- | :--- |
| `InvalidInputException` | 400 | `InvalidDateRangeException` (`from` posterior a `to`); cupo ≤ 0 en el dominio, como respaldo de la validación |
| `UnauthorizedException` | 401 | `InvalidCredentialsException` (usuario o contraseña incorrectos), con `WWW-Authenticate: Bearer` |
| `AuthenticationException` de Spring Security | 401 | Falta el token o no es válido (llega desde la cadena de seguridad) |
| `AccessDeniedException` de Spring Security | 403 | Token válido sin el permiso o el rol |
| `NotFoundException` | 404 | `StudentNotFoundException`, `CourseNotFoundException` |
| `ConflictException` | 409 | `DuplicateCarneException`, `DuplicateCourseCodeException`, `CourseAlreadyAssignedException` |
| `BusinessRuleException` | 422 | `CourseFullException` |
| Cualquier otra | 500 | `detail` genérico («Ocurrió un error inesperado»); la traza solo queda en el log |

Las respuestas de error nunca incluyen trazas de pila, mensajes de Java o SQL ni nombres de tablas.

## Contrato OpenAPI

- **[docs/openapi.yaml](docs/openapi.yaml)** es el contrato escrito a mano y la **fuente de verdad**, como se decidió en el curso. Usa OpenAPI 3.1 y va en la versión **2.1.0**. La 2.0.0 (E4) rompió la compatibilidad, porque las operaciones que antes eran públicas ahora exigen token; la 2.1.0 (E5) solo agrega `X-Trace-Id` y `traceId`. Documenta los seis endpoints (los cinco de E1–E3 y el inicio de sesión) con todas sus respuestas de éxito y de error, cada una con ejemplos y con su tipo de medio (`application/json` o `application/problem+json`). Define los esquemas `Problem` y `ValidationProblem` (`Problem` más `errors`), el esquema de seguridad `bearerAuth` (JWT), aplicado a todas las operaciones salvo el inicio de sesión (`security: []`), y las respuestas `Unauthorized` (con la cabecera `WWW-Authenticate`) y `Forbidden`. Cada operación dice qué permiso o rol exige. Pasa `redocly lint` sin errores; quedan dos avisos de estilo que ya tenía la 1.1.0 (sin `license` y un servidor `localhost`).
- Al compilar, el archivo se copia al classpath y se sirve en `/openapi.yaml`.
- **Swagger UI** (`/swagger-ui.html`) tiene un selector con dos definiciones: «Contrato escrito» y «Generado por springdoc» (`/v3/api-docs`). La segunda sirve para explorar y detectar diferencias. Por ejemplo, el contrato generado documenta un único `200` por operación: ni el `201` de los `POST` ni ninguna respuesta de error.

## Arquitectura

Es un monolito modular con **Vertical Slice Architecture + REPR** y **puertos y adaptadores** dentro de cada módulo, con las convenciones de la API bancaria del laboratorio.

```text
gt.edu.cunoc.academic
├── students/                          módulo de estudiantes
│   ├── features/register/
│   │   ├── web/                       RegisterStudentRequest, …Endpoint, …Response, …WebMapper
│   │   └── application/               RegisterStudentCommand, …UseCase, …Result
│   ├── domain/                        Student (Java puro)
│   ├── application/                   IStudentLookup (contrato para otros módulos), readmodel/StudentSummary, port/out/, exception/
│   └── infrastructure/persistence/    StudentJpaEntity, …JpaRepository, …JpaMapper, …PersistenceAdapter
├── courses/                           módulo de cursos (mismo patrón)
│   └── application/                   ICourseCatalog: findSummaryById, findSummaryByCode, findSummariesByIds, reserveSeat
├── identity/                          módulo de cuentas e inicio de sesión (E4)
│   ├── features/login/                «Iniciar sesión»: LoginRequest, LoginEndpoint, …WebMapper · LoginCommand, LoginUseCase
│   ├── features/seedstaff/            crea las cuentas del personal al arrancar (ApplicationRunner + SeedStaffUseCase)
│   ├── domain/                        AppUser, Role (y sus permisos), Permission
│   ├── application/                   port/out/ (IUserRepository, IPasswordHasher, ITokenIssuer), exception/
│   └── infrastructure/                persistence/ (JPA de app_user) · security/ (BCryptPasswordHasher, JwtTokenIssuer)
├── enrollments/                       módulo de asignaciones
│   ├── features/assign/               ← slice REPR obligatorio: «Asignar curso»
│   │   ├── web/                       AssignCourseRequest, AssignCourseEndpoint, AssignCourseResponse, AssignCourseWebMapper
│   │   └── application/               AssignCourseCommand, AssignCourseUseCase, AssignCourseResult
│   ├── features/liststudentcourses/   «Cursos del estudiante» (Query + UseCase)
│   ├── features/listcoursestudents/   «Estudiantes asignados» (Query + UseCase, rango de fechas)
│   ├── domain/                        Enrollment (guarda studentId y courseId, no los objetos)
│   ├── application/                   port/out/IEnrollmentRepository, exception/
│   └── infrastructure/persistence/    JPA para escribir; JdbcClient con parámetros para el rango de fechas
├── configuration/                     AcademicConfiguration (reloj de America/Guatemala), SecurityConfiguration
│                                      (cadena de filtros, codificador y validador de JWT), JwtProperties
└── shared/                            errors/ (excepciones de aplicación + GlobalExceptionHandler, también 401 y 403)
                                       web/ (RequestTracingFilter: X-Trace-Id y una línea de log por petición)
```

- **web/** es el adaptador primario: solo traduce HTTP (ruta, cuerpo, código de estado). Nunca aplica reglas ni toca repositorios.
- **application/** y **domain/** forman el núcleo del caso de uso. No tienen tipos HTTP ni JPA. El dominio está separado de la entidad JPA.
- **infrastructure/** contiene los adaptadores secundarios, que implementan los puertos.
- Las interfaces llevan el prefijo **`I`**.

### El slice «Asignar curso»

```text
POST /api/students/{id}/courses   {"courseId": 1}
        │
        ▼
AssignCourseEndpoint          valida la forma: @Positive id, @Valid AssignCourseRequest → 400
        │  AssignCourseWebMapper.toCommand(id, request)
        ▼
AssignCourseUseCase.handle(AssignCourseCommand)      @Transactional, sin tipos HTTP
        │  1. IStudentLookup.existsById                → StudentNotFoundException       404
        │  2. ICourseCatalog.findSummaryById           → CourseNotFoundException        404
        │  3. IEnrollmentRepository.existsBy…          → CourseAlreadyAssignedException 409
        │  4. ICourseCatalog.reserveSeat               → CourseFullException            422
        │       UPDATE course SET available_seats = available_seats - 1
        │        WHERE id = ? AND available_seats > 0            (0 filas = sin cupo, nada escrito)
        │  5. IEnrollmentRepository.save(Enrollment)   INSERT con assigned_at = ahora (Guatemala)
        ▼   COMMIT: las dos escrituras juntas · cualquier excepción: ROLLBACK de las dos
AssignCourseResult  →  AssignCourseWebMapper.toResponse  →  201 AssignCourseResponse
```

Si no hay cupo, el `UPDATE` no toca ninguna fila y el caso de uso falla antes del `INSERT`, así que no queda ningún cambio. Si algo falla después de descontar el lugar (por ejemplo, la restricción única cuando dos peticiones iguales llegan a la vez), la excepción revierte la transacción y el lugar vuelve al curso. PostgreSQL bloquea la fila del curso durante la transacción, así que las asignaciones simultáneas al mismo curso se aplican una tras otra y el cupo disponible nunca queda negativo; el `CHECK (available_seats >= 0)` lo garantiza aunque se salte el código.

### La consulta «Estudiantes asignados»

```text
GET /api/courses/{code}/students?from=2026-12-01&to=2026-12-10
        │
        ▼
ListCourseStudentsEndpoint    @Pattern en {code}; from y to obligatorios, @DateTimeFormat(ISO.DATE) → 400
        ▼
ListCourseStudentsUseCase     1. from > to                       → InvalidDateRangeException  400
                              2. ICourseCatalog.findSummaryByCode → CourseNotFoundException    404
                              3. [from 00:00, to + 1 día 00:00) en America/Guatemala
                              4. IEnrollmentRepository.findByCourseIdAssignedBetween
                              5. IStudentLookup.findSummariesByIds (datos del estudiante)
        ▼
200 [{studentId, carne, name, email, assignedAt}] en orden de asignación
```

La consulta por rango se escribe en SQL con `JdbcClient` y **parámetros con nombre**; el driver envía los valores aparte del texto, así que ninguno puede cambiar la consulta:

```sql
select id, student_id, course_id, assigned_at
  from enrollment
 where course_id = :courseId and assigned_at >= :from and assigned_at < :to
 order by assigned_at, id
```

Además, `from` y `to` llegan como `LocalDate`: un valor que no sea una fecha ISO se rechaza con 400 antes de llegar al caso de uso.

### Comunicación entre módulos

`enrollments` depende solo de los **contratos** que exponen los otros módulos: `IStudentLookup` (¿existe el estudiante?, datos públicos de varios estudiantes) e `ICourseCatalog` (datos del curso por id o por código, y descuento de cupo). Guarda únicamente los **id** del estudiante y del curso. Nunca usa entidades JPA, objetos de dominio ni repositorios de otro módulo. `students` y `courses` no dependen de nadie, así que no hay ciclos.

Cada módulo crea sus propias tablas con su migración de Flyway, y el esquema evoluciona con migraciones nuevas (nunca se edita una ya aplicada). Hibernate solo valida el esquema (`ddl-auto=validate`).

| Migración | Cambio | Restricciones |
| :--- | :--- | :--- |
| `V1__create_student.sql` | Tabla `student` | `UNIQUE (carne)` |
| `V2__create_course.sql` | Tabla `course` | `UNIQUE (code)`, `CHECK (capacity > 0)` |
| `V3__create_enrollment.sql` | Tabla `enrollment` con `assigned_at` | `UNIQUE (student_id, course_id)`, llaves foráneas |
| `V4__course_available_seats.sql` | El curso guarda sus lugares disponibles (`available_seats`) en lugar del contador de ocupados | `CHECK (available_seats >= 0)`, `CHECK (available_seats <= capacity)` |
| `V5__index_enrollment_course_assigned_at.sql` | Índice `(course_id, assigned_at)` para la consulta por rango | — |
| `V6__create_app_user.sql` | Tabla `app_user` (E4): usuario, hash BCrypt y rol. Los permisos no se guardan: salen del rol | `UNIQUE (username)`, `CHECK (role IN ('COORDINATOR', 'ASSISTANT'))` |

## Decisiones de diseño

| Decisión | Por qué | Lo que se acepta a cambio |
| :--- | :--- | :--- |
| **PostgreSQL en Docker Compose** (E3; antes, H2 en memoria) | Es la base de datos real del curso: los datos persisten en un volumen y las restricciones se comportan igual que en producción. Compose la levanta con un comando y las credenciales quedan en `.env`, fuera de Git. | Hace falta Docker para ejecutar la API y las pruebas. |
| **Pruebas con Testcontainers**, no H2 | Las pruebas corren sobre el mismo motor que la aplicación, así que comprueban de verdad los bloqueos, los `CHECK` y la traducción de errores de PostgreSQL. | Cada contexto de Spring tarda unos segundos más en levantar su contenedor. |
| **Lugares disponibles en el curso** (`available_seats`, migración V4) con un `UPDATE` condicional (`available_seats - 1 WHERE available_seats > 0`) | El enunciado de E3 pide «descontar un lugar del cupo disponible» y que nunca sea negativo: el valor guardado es justo ese, y el `CHECK (available_seats >= 0)` lo respalda en la base. El `UPDATE` bloquea la fila, así que las asignaciones simultáneas se serializan. | El valor es redundante con el número de asignaciones; se mantiene correcto porque ambos se escriben en la misma transacción. |
| **SQL con `JdbcClient` para el rango de fechas** | La consulta queda explícita y los límites viajan como parámetros con nombre. | Convive con JPA en el mismo módulo; el mapeo de filas es manual. |
| **Rango de días cerrado en la API, semiabierto en SQL** (`[from 00:00, to + 1 día 00:00)`) | `to=2026-12-10` incluye todo ese día, hasta el último microsegundo, sin depender de la precisión de `23:59:59`. Las fechas se interpretan en hora de Guatemala con el reloj inyectado. | — |
| **Sin `JOIN` entre módulos** en «Estudiantes asignados» | `enrollments` solo conoce los id; los datos del estudiante los da el contrato `IStudentLookup.findSummariesByIds`, igual que `ICourseCatalog` para los cursos. | Dos consultas en lugar de una (asignaciones y luego estudiantes, en un solo lote). |
| **Restricciones únicas en la base de datos** (carné, código, estudiante+curso) | Si dos peticiones iguales pasan a la vez la verificación del caso de uso, la restricción rechaza una. El adaptador la traduce a 409 y la transacción devuelve el lugar descontado. | Ninguno relevante: la regla queda verificada en dos lugares. |
| **409 para duplicados y 422 para «sin cupo»** | Es la convención de la clase: un duplicado choca con el estado actual; un límite es otra regla de negocio. | Hay que documentarla, porque otras APIs usan 409 para ambos casos. |
| **201 sin cabecera `Location`** | El enunciado no define un `GET` del estudiante, del curso ni de la asignación individual, así que `Location` apuntaría a una URL inexistente. Es la misma decisión que «abrir cuenta» en el laboratorio. | Si después se agrega `GET /api/students/{id}`, conviene devolver `Location`. |
| **`@Service` y `@Transactional` en los casos de uso** | Es la decisión pragmática del laboratorio: menos configuración. Los casos de uso reciben sus dependencias por constructor, así que las pruebas unitarias los crean sin Spring. | El núcleo depende de anotaciones de Spring. |
| **Todos los slices siguen REPR**, no solo «Asignar curso» | Una sola forma de leer el código en toda la API. | Más archivos por caso de uso que con un controlador por capas. |
| **Reloj inyectado** (`Clock`, America/Guatemala) | Las fechas de registro y asignación usan la hora de Guatemala, y las pruebas pueden fijarla. | Ninguno relevante. |
| **JWT propios firmados con HS256** (una clave compartida) | La misma API emite y valida el token, así que una clave simétrica basta y no hace falta un servidor de autorización. La clave vive en `.env`, y una de menos de 256 bits impide el arranque. | Quien tenga la clave puede emitir tokens. Si otro servicio tuviera que validarlos, convendría una firma asimétrica (RS256) para no repartir la clave. |
| **Permisos derivados del rol**, definidos en el dominio (`Role`) | Las escrituras se autorizan por permiso (`hasAuthority("courses:write")`), así que la cadena no sabe qué rol concede qué. Mover un permiso de rol no toca la seguridad ni requiere migración. Es RBAC estándar con dos roles. | Dos cuentas del mismo rol siempre tienen los mismos permisos; dar permisos por cuenta pediría una tabla más. |
| **Rol y permisos dentro del token** | Validar una petición no consulta la base de datos: la API solo verifica la firma. | Un cambio de rol se nota recién en el siguiente token; por eso dura poco (30 minutos). |
| **Sin revocación ni tokens de renovación** | El ejercicio pide una cadena sin estado; una lista de tokens revocados sería estado. | Un token robado sirve hasta que vence. Se acota con la vigencia corta. |
| **Cuentas del personal desde variables de entorno**, creadas al arrancar | Las credenciales no quedan en Git (ni siquiera un hash en una migración de demostración), y la base no necesita datos precargados. | Cambiar la contraseña en `.env` no la cambia en una base que ya tiene la cuenta. |
| **Mismo 401 para usuario inexistente y contraseña incorrecta**, con la misma comparación BCrypt | Ni el mensaje ni el tiempo de respuesta revelan qué usuarios existen. | El usuario no sabe cuál de los dos datos escribió mal. |
| **401 y 403 armados por `GlobalExceptionHandler`** | Un único traductor de errores: los 401 y 403 de los filtros tienen el mismo formato Problem Details que los demás. | Los manejadores de la cadena dependen del `HandlerExceptionResolver` de Spring MVC. |
| **Perfil `docker` para el log JSON** (Elastic Common Schema de Spring Boot) | El formato depende del ambiente: texto para leerlo al desarrollar, JSON para que un recolector lo procese. Spring Boot lo trae, sin bibliotecas ni un `logback.xml`. | Leer el JSON a simple vista cuesta; para eso está `jq` o `APP_PROFILES=default`. |
| **Se acepta el `X-Trace-Id` del cliente**, si es seguro | Permite seguir una operación desde quien la inició. El formato restringido impide inyectar líneas en el log. | Dos peticiones pueden traer el mismo id. |
| **La readiness incluye la base; la liveness, no** | Sin PostgreSQL la API no puede atender, y conviene que se note. Pero reiniciarla no lo arregla. | Si la base falla, el contenedor queda `unhealthy` aunque el proceso esté bien. |
| **3 s de espera por una conexión** (Hikari trae 30 s) | Con la base caída, la readiness respondía 503 a los 30 s, más de lo que espera el health check. Ahora responde en 3 s, y las demás peticiones tampoco quedan colgadas. | Con el pool agotado más de 3 s, una petición falla en lugar de seguir esperando. |
| **La etiqueta de la imagen es la versión del `pom.xml`** | Una etiqueta fija dice qué código corre, y el log la repite en `service.version`. Compose no usa `latest`, que cambia sin avisar. | Hay que subir la versión en dos archivos; el workflow comprueba que coincidan. |
| **Listas sin paginación** (cursos del estudiante, estudiantes asignados) | Un estudiante tiene pocos cursos, y los estudiantes asignados a un curso nunca superan su cupo. | Si las listas crecieran, habría que pasar al formato `{content, page}`. |

## Estructura del repositorio

```text
.
├── README.md
├── pom.xml · mvnw · mvnw.cmd · .mvn/       Maven Wrapper
├── Dockerfile · .dockerignore              imagen de la API: dos etapas, usuario sin privilegios, HEALTHCHECK
├── docker-compose.yml                      la API desde su imagen publicada y PostgreSQL 16 con volumen persistente
├── .github/workflows/ci.yml                pruebas, publicación en Docker Hub y arranque desde lo publicado
├── .env.example                            plantilla de credenciales, clave JWT y cuentas (la copia .env no se versiona)
├── docs/openapi.yaml                       contrato OpenAPI escrito (fuente de verdad)
├── docs/evidencia/seguridad.md             respuestas observadas: acceso válido, 401 y 403
├── docs/evidencia/distribucion.md          respuestas observadas: imagen, health check y log JSON
├── http/academic-api.http                  colección de peticiones (inicio de sesión, flujo feliz, negativos, seguridad, salud)
└── src/
    ├── main/java/gt/edu/cunoc/academic/    código (ver «Arquitectura»)
    ├── main/resources/
    │   ├── application.properties · application-docker.properties (log JSON)
    │   └── db/migration/                   V1 estudiantes · V2 cursos · V3 asignaciones · V4 lugares disponibles · V5 índice · V6 cuentas
    ├── test/java/gt/edu/cunoc/academic/    pruebas unitarias, de contrato HTTP, de seguridad, de diagnóstico, de transacción, de restricciones y de concurrencia
    └── test/resources/config/              clave JWT y cuentas ficticias, solo para pruebas
```
