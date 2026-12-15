# API de inscripción de estudiantes y asignación de cursos

Ejercicio individual E1+E2+E3 · Software Avanzado · Ingeniería en Ciencias y Sistemas · CUNOC · USAC.

API REST de una unidad académica ficticia. Permite registrar estudiantes y cursos, asignar cursos a un estudiante respetando el cupo, y consultar los cursos de cada estudiante. «Asignar curso» está construido como un slice **REPR** con un **Command** como entrada del caso de uso. Las entradas se validan con **Jakarta Bean Validation**, todos los errores usan **Problem Details (RFC 9457)** y el contrato **OpenAPI** describe las respuestas de éxito y de error.

Desde E3 la API usa **PostgreSQL** (Docker Compose, volumen persistente, credenciales fuera de Git) y **Flyway** lleva las restricciones que dependen de los datos a la base de datos. Asignar un curso **registra la fecha de asignación y descuenta un lugar del cupo disponible en una sola transacción**: si no hay cupo, no cambia nada. Un endpoint nuevo consulta los estudiantes asignados a un curso en un rango de fechas, con una consulta parametrizada.

## Contenido

- [Requisitos](#requisitos)
- [Ejecución](#ejecución)
- [Pruebas](#pruebas)
- [Endpoints y reglas de negocio](#endpoints-y-reglas-de-negocio)
- [Ejemplos con curl](#ejemplos-con-curl)
- [Formato uniforme de errores](#formato-uniforme-de-errores)
- [Contrato OpenAPI](#contrato-openapi)
- [Arquitectura](#arquitectura)
- [Decisiones de diseño](#decisiones-de-diseño)
- [Estructura del repositorio](#estructura-del-repositorio)

## Requisitos

- **JDK 21 o superior.**
- **Docker** con Compose v2: levanta PostgreSQL para ejecutar la API y lo usan las pruebas (Testcontainers).
- Maven no hace falta: el proyecto trae el Maven Wrapper (`./mvnw`), que descarga la versión correcta la primera vez.

| Componente | Versión |
| :--- | :--- |
| Java | 21 (también corre en 25) |
| Spring Boot | 4.2.0 (Spring MVC, Data JPA, JDBC, Validation, Flyway) |
| Base de datos | PostgreSQL 16 (`postgres:16-alpine`) en Docker Compose |
| Migraciones | Flyway (con `flyway-database-postgresql`) |
| OpenAPI / Swagger UI | springdoc-openapi 3.2.1 |
| Pruebas | JUnit, Mockito, AssertJ, MockMvc, Testcontainers 2 |

## Ejecución

```bash
cp .env.example .env          # una sola vez; luego cambie DB_PASSWORD en .env
docker compose up -d          # PostgreSQL 16 en 127.0.0.1:5434, con volumen persistente
./mvnw spring-boot:run        # Flyway aplica las migraciones al arrancar
```

La API queda en `http://localhost:8080`. En Windows: `mvnw.cmd spring-boot:run`.

Sin Docker Compose ni `.env`, `./mvnw spring-boot:test-run` arranca la API con un PostgreSQL desechable en Testcontainers (los datos se pierden al detenerla).

### Base de datos y credenciales

- [docker-compose.yml](docker-compose.yml) levanta `postgres:16-alpine` y guarda los datos en el volumen `academic-data`: sobreviven a `docker compose down` y a reinicios. `docker compose down -v` borra el volumen y la siguiente ejecución empieza vacía, con los id desde 1.
- Las credenciales **no están en Git**. [.env.example](.env.example) es la plantilla versionada; la copia `.env` está en `.gitignore`. Compose lee `.env` para crear la base de datos y falla de inmediato si falta `DB_PASSWORD`. La aplicación lo importa con `spring.config.import=optional:file:.env[.properties]`; las variables de entorno reales tienen prioridad.
- El puerto se publica solo en `127.0.0.1` y es el **5434** del host, para no chocar con un PostgreSQL ya instalado (5432).

| Variable | Valor por defecto | Uso |
| :--- | :--- | :--- |
| `DB_HOST` | `localhost` | Host de PostgreSQL |
| `DB_PORT` | `5434` | Puerto publicado por Compose |
| `DB_NAME` | `academic_db` | Base de datos |
| `DB_USER` | `academic_user` | Usuario |
| `DB_PASSWORD` | (sin valor) | Contraseña; obligatoria en `.env` |

| Recurso | URL |
| :--- | :--- |
| API | `http://localhost:8080/api/...` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Contrato escrito | `http://localhost:8080/openapi.yaml` (copia de [docs/openapi.yaml](docs/openapi.yaml)) |
| Contrato generado | `http://localhost:8080/v3/api-docs` |

Para generar un JAR ejecutable: `./mvnw package` y luego `java -jar target/academic-api-0.0.1-SNAPSHOT.jar`.

## Pruebas

```bash
./mvnw test                                              # toda la suite (necesita Docker)
./mvnw test -Dtest=AssignCourseUseCaseTest               # una clase
./mvnw test -Dtest='ApiContractTest$ListCourseStudents'  # un grupo anidado
```

Las pruebas de integración no usan la base de Compose: cada contexto de Spring levanta su propio PostgreSQL 16 en Testcontainers ([TestcontainersConfiguration](src/test/java/gt/edu/cunoc/academic/TestcontainersConfiguration.java), misma imagen que Compose), y Flyway aplica las mismas migraciones que en ejecución normal.

| Tipo | Clases | Qué comprueba |
| :--- | :--- | :--- |
| Unitarias, sin Spring | `AssignCourseUseCaseTest`, `RegisterStudentUseCaseTest`, `RegisterCourseUseCaseTest`, `ListStudentCoursesUseCaseTest`, `ListCourseStudentsUseCaseTest`, `CourseTest` | Reglas de negocio y su orden, con los puertos reemplazados por dobles de Mockito. Por ejemplo, si el curso está repetido no se reserva cupo, y el rango `from`–`to` se convierte a `[from 00:00, to + 1 día 00:00)` en hora de Guatemala. |
| Contrato HTTP | `ApiContractTest` (MockMvc + PostgreSQL) | Códigos 200, 201, 400, 404, 409, 415, 406 y 422; cuerpos de éxito; Problem Details con `errors` y mensajes en español; `Content-Type: application/problem+json`. Para «Estudiantes asignados»: bordes del rango incluidos, comparación en hora de Guatemala, rango invertido, fecha ausente o mal formada e intentos de inyección SQL. |
| Transacción | `AssignCourseTransactionTest` | Asignar descuenta un lugar y guarda la fecha; sin cupo no se escribe nada; si el `INSERT` de la asignación falla después de descontar el lugar, la transacción lo devuelve |
| Restricciones de la base | `DatabaseConstraintsTest` | Con SQL directo, sin pasar por los casos de uso: carné único, código único, curso no repetido por estudiante, lugares disponibles nunca negativos ni mayores que el cupo, cupo mayor que cero |
| Concurrencia | `AssignCourseConcurrencyTest` | Diez estudiantes piden a la vez un curso con cupo 3: se aceptan exactamente 3, quedan 3 filas y el cupo disponible termina en 0 |

## Endpoints y reglas de negocio

| Operación | Éxito | Reglas | Errores |
| :--- | :--- | :--- | :--- |
| `POST /api/students` · registrar estudiante | **201** | El carné es único | 400 · 409 |
| `POST /api/courses` · registrar curso | **201** | El código es único; el cupo es mayor que cero | 400 · 409 |
| `POST /api/students/{id}/courses` · asignar curso | **201** | El estudiante y el curso existen; el curso no está repetido; hay cupo. Registra la asignación con su fecha y descuenta un lugar del cupo disponible **en una sola transacción**; si no hay cupo, no cambia nada | 400 · 404 · 409 · 422 |
| `GET /api/students/{id}/courses` · cursos del estudiante | **200** | El estudiante existe | 400 · 404 |
| `GET /api/courses/{code}/students?from=…&to=…` · estudiantes asignados | **200** | El rango no está invertido; el curso existe. Filtra por fecha de asignación, ambos días incluidos, en hora de Guatemala | 400 · 404 |

Además, cualquier operación puede responder **406** si el cliente no acepta JSON y **500** ante una falla inesperada. Los `POST` responden **415** si el cuerpo no es JSON.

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

1. **¿La forma es válida?** Si no, **400**: JSON roto, campo o parámetro ausente, formato o rango incorrecto. Lo resuelve Bean Validation antes de llegar al caso de uso; el rango de fechas invertido lo revisa el caso de uso antes de buscar el curso.
2. **¿Existe el recurso?** Si no, **404**: estudiante o curso inexistente.
3. **¿Choca con el estado actual?** Si sí, **409**: carné, código o asignación repetidos.
4. **¿Viola otra regla?** Si sí, **422**: el curso no tiene cupo, que es un límite.

«El cupo es mayor que cero» aparece en el enunciado como regla, pero es un **rango sobre la propia entrada**, así que se valida en la forma (`@Positive`) y responde **400**. El dominio (`Course`) y la base de datos (`CHECK capacity > 0`) lo vuelven a garantizar.

## Ejemplos con curl

```bash
# Registrar estudiante → 201
curl -i -X POST http://localhost:8080/api/students \
  -H 'Content-Type: application/json' \
  -d '{"carne":"202612345","name":"Ana López","email":"ana.lopez@ejemplo.com"}'

# Registrar curso con cupo 1 → 201
curl -i -X POST http://localhost:8080/api/courses \
  -H 'Content-Type: application/json' \
  -d '{"code":"IS-101","name":"Introducción a la programación","capacity":1}'

# Asignar el curso 1 al estudiante 1 → 201
curl -i -X POST http://localhost:8080/api/students/1/courses \
  -H 'Content-Type: application/json' \
  -d '{"courseId":1}'

# Cursos del estudiante 1 → 200
curl -i http://localhost:8080/api/students/1/courses

# Estudiantes asignados a IS-101 en diciembre de 2026 → 200
curl -i 'http://localhost:8080/api/courses/IS-101/students?from=2026-12-01&to=2026-12-31'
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

La colección [http/academic-api.http](http/academic-api.http) tiene 31 peticiones en orden: el flujo feliz y todos los casos negativos (400, 404, 409, 422, 406 y 415). Se ejecuta sobre una base vacía (`docker compose down -v && docker compose up -d`) desde IntelliJ, desde VS Code con REST Client o desde Yaak.

## Formato uniforme de errores

Todos los errores, tanto los de las reglas de negocio como los que produce Spring MVC (JSON roto, ruta inexistente, 405, 406, 415), salen de un único `@RestControllerAdvice`: [GlobalExceptionHandler](src/main/java/gt/edu/cunoc/academic/shared/errors/GlobalExceptionHandler.java). Usan Problem Details (RFC 9457) con `Content-Type: application/problem+json`.

| Miembro | Contenido |
| :--- | :--- |
| `title` | Resumen del tipo de error, en español (por ejemplo «Conflicto con el estado actual») |
| `status` | Código HTTP |
| `detail` | Explicación de esta ocurrencia («El curso no tiene cupo disponible») |
| `instance` | Ruta que falló |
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
  ]
}
```

Violación de una regla de negocio:

```json
{
  "title": "Regla de negocio incumplida",
  "status": 422,
  "detail": "El curso no tiene cupo disponible",
  "instance": "/api/students/2/courses"
}
```

Los casos de uso no conocen HTTP: lanzan excepciones de aplicación (`shared/errors`), y el advice traduce cada tipo a su código. Para agregar un error nuevo basta con heredar de la clase que corresponde.

| Excepción base | Código | Excepciones concretas |
| :--- | :--- | :--- |
| `InvalidInputException` | 400 | `InvalidDateRangeException` (`from` posterior a `to`); cupo ≤ 0 en el dominio, como respaldo de la validación |
| `NotFoundException` | 404 | `StudentNotFoundException`, `CourseNotFoundException` |
| `ConflictException` | 409 | `DuplicateCarneException`, `DuplicateCourseCodeException`, `CourseAlreadyAssignedException` |
| `BusinessRuleException` | 422 | `CourseFullException` |
| Cualquier otra | 500 | `detail` genérico («Ocurrió un error inesperado»); la traza solo queda en el log |

Las respuestas de error nunca incluyen trazas de pila, mensajes de Java o SQL ni nombres de tablas.

## Contrato OpenAPI

- **[docs/openapi.yaml](docs/openapi.yaml)** es el contrato escrito a mano y la **fuente de verdad**, como se decidió en el curso. Usa OpenAPI 3.1, va en la versión **1.1.0** (E3 agrega un endpoint sin romper los existentes) y documenta los cinco endpoints con todas sus respuestas de éxito y de error, cada una con ejemplos y con su tipo de medio (`application/json` o `application/problem+json`). Define los esquemas `Problem` y `ValidationProblem` (`Problem` más `errors`). Pasa `redocly lint` sin errores.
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
├── enrollments/                       módulo de asignaciones
│   ├── features/assign/               ← slice REPR obligatorio: «Asignar curso»
│   │   ├── web/                       AssignCourseRequest, AssignCourseEndpoint, AssignCourseResponse, AssignCourseWebMapper
│   │   └── application/               AssignCourseCommand, AssignCourseUseCase, AssignCourseResult
│   ├── features/liststudentcourses/   «Cursos del estudiante» (Query + UseCase)
│   ├── features/listcoursestudents/   «Estudiantes asignados» (Query + UseCase, rango de fechas)
│   ├── domain/                        Enrollment (guarda studentId y courseId, no los objetos)
│   ├── application/                   port/out/IEnrollmentRepository, exception/
│   └── infrastructure/persistence/    JPA para escribir; JdbcClient con parámetros para el rango de fechas
├── configuration/                     AcademicConfiguration (reloj de America/Guatemala)
└── shared/errors/                     excepciones de aplicación + GlobalExceptionHandler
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
| **Listas sin paginación** (cursos del estudiante, estudiantes asignados) | Un estudiante tiene pocos cursos, y los estudiantes asignados a un curso nunca superan su cupo. | Si las listas crecieran, habría que pasar al formato `{content, page}`. |

## Estructura del repositorio

```text
.
├── README.md
├── pom.xml · mvnw · mvnw.cmd · .mvn/       Maven Wrapper
├── docker-compose.yml                      PostgreSQL 16 con volumen persistente
├── .env.example                            plantilla de credenciales (la copia .env no se versiona)
├── docs/openapi.yaml                       contrato OpenAPI escrito (fuente de verdad)
├── http/academic-api.http                  colección de peticiones (flujo feliz + casos negativos)
└── src/
    ├── main/java/gt/edu/cunoc/academic/    código (ver «Arquitectura»)
    ├── main/resources/
    │   ├── application.properties
    │   └── db/migration/                   V1 estudiantes · V2 cursos · V3 asignaciones · V4 lugares disponibles · V5 índice
    └── test/java/gt/edu/cunoc/academic/    pruebas unitarias, de contrato HTTP, de transacción, de restricciones y de concurrencia
```
