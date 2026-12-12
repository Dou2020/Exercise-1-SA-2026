# API de inscripción de estudiantes y asignación de cursos

Ejercicio individual E1+E2 · Software Avanzado · Ingeniería en Ciencias y Sistemas · CUNOC · USAC.

API REST de una unidad académica ficticia. Permite registrar estudiantes y cursos, asignar cursos a un estudiante respetando el cupo, y consultar los cursos de cada estudiante. «Asignar curso» está construido como un slice **REPR** con un **Command** como entrada del caso de uso. Las entradas se validan con **Jakarta Bean Validation**, todos los errores usan **Problem Details (RFC 9457)** y el contrato **OpenAPI** describe las respuestas de éxito y de error.

## Contenido

- [Requisitos](#requisitos)
- [Ejecución con un solo comando](#ejecución-con-un-solo-comando)
- [Pruebas](#pruebas)
- [Endpoints y reglas de negocio](#endpoints-y-reglas-de-negocio)
- [Ejemplos con curl](#ejemplos-con-curl)
- [Formato uniforme de errores](#formato-uniforme-de-errores)
- [Contrato OpenAPI](#contrato-openapi)
- [Arquitectura](#arquitectura)
- [Decisiones de diseño](#decisiones-de-diseño)
- [Estructura del repositorio](#estructura-del-repositorio)

## Requisitos

- **JDK 21 o superior.** Es lo único que hay que tener instalado.
- Maven no hace falta: el proyecto trae el Maven Wrapper (`./mvnw`), que descarga la versión correcta la primera vez.
- Tampoco hace falta una base de datos: se usa **H2 en memoria** y **Flyway** crea el esquema al arrancar.

| Componente | Versión |
| :--- | :--- |
| Java | 21 (también corre en 25) |
| Spring Boot | 4.2.0 (Spring MVC, Data JPA, Validation, Flyway) |
| Base de datos | H2 en memoria |
| OpenAPI / Swagger UI | springdoc-openapi 3.2.1 |
| Pruebas | JUnit 5, Mockito, AssertJ, MockMvc |

## Ejecución con un solo comando

```bash
./mvnw spring-boot:run
```

La API queda en `http://localhost:8080`. En Windows: `mvnw.cmd spring-boot:run`.

Los datos viven en memoria: se pierden al detener la aplicación y cada arranque empieza vacío, con los id desde 1.

| Recurso | URL |
| :--- | :--- |
| API | `http://localhost:8080/api/...` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Contrato escrito | `http://localhost:8080/openapi.yaml` (copia de [docs/openapi.yaml](docs/openapi.yaml)) |
| Contrato generado | `http://localhost:8080/v3/api-docs` |

Para generar un JAR ejecutable: `./mvnw package` y luego `java -jar target/academic-api-0.0.1-SNAPSHOT.jar`.

## Pruebas

```bash
./mvnw test                                          # toda la suite
./mvnw test -Dtest=AssignCourseUseCaseTest           # una clase
./mvnw test -Dtest='ApiContractTest$AssignCourse'    # un grupo anidado
```

| Tipo | Clases | Qué comprueba |
| :--- | :--- | :--- |
| Unitarias, sin Spring | `AssignCourseUseCaseTest`, `RegisterStudentUseCaseTest`, `RegisterCourseUseCaseTest`, `ListStudentCoursesUseCaseTest`, `CourseTest` | Reglas de negocio y su orden, con los puertos reemplazados por dobles de Mockito. Por ejemplo, si el curso está repetido no se reserva cupo. |
| Contrato HTTP | `ApiContractTest` (MockMvc + H2) | Códigos 200, 201, 400, 404, 409, 415, 406 y 422; cuerpos de éxito; Problem Details con `errors` y mensajes en español; `Content-Type: application/problem+json` |
| Concurrencia | `AssignCourseConcurrencyTest` | Diez estudiantes piden a la vez un curso con cupo 3: se aceptan exactamente 3 |

## Endpoints y reglas de negocio

| Operación | Éxito | Reglas | Errores |
| :--- | :--- | :--- | :--- |
| `POST /api/students` · registrar estudiante | **201** | El carné es único | 400 · 409 |
| `POST /api/courses` · registrar curso | **201** | El código es único; el cupo es mayor que cero | 400 · 409 |
| `POST /api/students/{id}/courses` · asignar curso | **201** | El estudiante y el curso existen; el curso no está repetido; hay cupo | 400 · 404 · 409 · 422 |
| `GET /api/students/{id}/courses` · cursos del estudiante | **200** | El estudiante existe | 400 · 404 |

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

### Orden de validación y elección del código

Cada petición se evalúa en este orden y responde con el primer código que aplique. Es la convención vista en clase:

1. **¿La forma es válida?** Si no, **400**: JSON roto, campo ausente, formato o rango incorrecto. Lo resuelve Bean Validation antes de llegar al caso de uso.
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

La colección [http/academic-api.http](http/academic-api.http) tiene 23 peticiones en orden: el flujo feliz y todos los casos negativos (400, 404, 409, 422, 406 y 415). Se puede ejecutar desde IntelliJ, desde VS Code con REST Client o desde Yaak.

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
| `InvalidInputException` | 400 | Cupo ≤ 0 en el dominio, como respaldo de la validación |
| `NotFoundException` | 404 | `StudentNotFoundException`, `CourseNotFoundException` |
| `ConflictException` | 409 | `DuplicateCarneException`, `DuplicateCourseCodeException`, `CourseAlreadyAssignedException` |
| `BusinessRuleException` | 422 | `CourseFullException` |
| Cualquier otra | 500 | `detail` genérico («Ocurrió un error inesperado»); la traza solo queda en el log |

Las respuestas de error nunca incluyen trazas de pila, mensajes de Java o SQL ni nombres de tablas.

## Contrato OpenAPI

- **[docs/openapi.yaml](docs/openapi.yaml)** es el contrato escrito a mano y la **fuente de verdad**, como se decidió en el curso. Usa OpenAPI 3.1 y documenta los cuatro endpoints con todas sus respuestas de éxito y de error, cada una con ejemplos y con su tipo de medio (`application/json` o `application/problem+json`). Define los esquemas `Problem` y `ValidationProblem` (`Problem` más `errors`). Pasa `redocly lint` sin errores.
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
│   ├── application/                   IStudentLookup (contrato para otros módulos), port/out/, exception/
│   └── infrastructure/persistence/    StudentJpaEntity, …JpaRepository, …JpaMapper, …PersistenceAdapter
├── courses/                           módulo de cursos (mismo patrón)
│   └── application/                   ICourseCatalog: findSummaryById, findSummariesByIds, reserveSeat
├── enrollments/                       módulo de asignaciones
│   ├── features/assign/               ← slice REPR obligatorio: «Asignar curso»
│   │   ├── web/                       AssignCourseRequest, AssignCourseEndpoint, AssignCourseResponse, AssignCourseWebMapper
│   │   └── application/               AssignCourseCommand, AssignCourseUseCase, AssignCourseResult
│   ├── features/liststudentcourses/   «Cursos del estudiante» (Query + UseCase)
│   ├── domain/                        Enrollment (guarda studentId y courseId, no los objetos)
│   ├── application/                   port/out/IEnrollmentRepository, exception/
│   └── infrastructure/persistence/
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
        │  4. ICourseCatalog.reserveSeat (UPDATE atómico) → CourseFullException         422
        │  5. IEnrollmentRepository.save(Enrollment)
        ▼
AssignCourseResult  →  AssignCourseWebMapper.toResponse  →  201 AssignCourseResponse
```

### Comunicación entre módulos

`enrollments` depende solo de los **contratos** que exponen los otros módulos: `IStudentLookup` (¿existe el estudiante?) e `ICourseCatalog` (datos del curso y reserva de cupo). Guarda únicamente los **id** del estudiante y del curso. Nunca usa entidades JPA, objetos de dominio ni repositorios de otro módulo. `students` y `courses` no dependen de nadie, así que no hay ciclos.

Cada módulo crea sus propias tablas con su migración de Flyway: `V1__create_student.sql`, `V2__create_course.sql` y `V3__create_enrollment.sql`. Hibernate solo valida el esquema (`ddl-auto=validate`).

## Decisiones de diseño

| Decisión | Por qué | Lo que se acepta a cambio |
| :--- | :--- | :--- |
| **H2 en memoria + Flyway** | El proyecto compila y arranca con un solo comando, sin Docker ni instalar una base de datos. Las restricciones (unicidad, `CHECK`, llaves foráneas) viven en migraciones versionadas. | Los datos se pierden al detener la aplicación. Para usar PostgreSQL basta con cambiar el driver y la URL. |
| **Cupo con un `UPDATE` atómico** (`enrolled_count = enrolled_count + 1 WHERE enrolled_count < capacity`) | La base de datos serializa las reservas sobre la fila del curso, así que nunca se supera el cupo aunque lleguen peticiones simultáneas. Lo comprueba `AssignCourseConcurrencyTest`. | El curso guarda un contador de cupos ocupados que debe mantenerse en sincronía con las asignaciones. Ambos se escriben en la misma transacción. |
| **Restricciones únicas en la base de datos** (carné, código, estudiante+curso) | Si dos peticiones iguales pasan a la vez la verificación del caso de uso, la restricción rechaza una. El adaptador la traduce a 409 y la transacción revierte la reserva de cupo. | Ninguno relevante: la regla queda verificada en dos lugares. |
| **409 para duplicados y 422 para «sin cupo»** | Es la convención de la clase: un duplicado choca con el estado actual; un límite es otra regla de negocio. | Hay que documentarla, porque otras APIs usan 409 para ambos casos. |
| **201 sin cabecera `Location`** | El enunciado no define un `GET` del estudiante, del curso ni de la asignación individual, así que `Location` apuntaría a una URL inexistente. Es la misma decisión que «abrir cuenta» en el laboratorio. | Si después se agrega `GET /api/students/{id}`, conviene devolver `Location`. |
| **`@Service` y `@Transactional` en los casos de uso** | Es la decisión pragmática del laboratorio: menos configuración. Los casos de uso reciben sus dependencias por constructor, así que las pruebas unitarias los crean sin Spring. | El núcleo depende de anotaciones de Spring. |
| **Todos los slices siguen REPR**, no solo «Asignar curso» | Una sola forma de leer el código en toda la API. | Más archivos por caso de uso que con un controlador por capas. |
| **Reloj inyectado** (`Clock`, America/Guatemala) | Las fechas de registro y asignación usan la hora de Guatemala, y las pruebas pueden fijarla. | Ninguno relevante. |
| **`GET` de cursos sin paginación** | Un estudiante tiene pocos cursos asignados. | Si la lista creciera, habría que pasar al formato `{content, page}`. |

## Estructura del repositorio

```text
.
├── README.md
├── pom.xml · mvnw · mvnw.cmd · .mvn/       Maven Wrapper
├── docs/openapi.yaml                       contrato OpenAPI escrito (fuente de verdad)
├── http/academic-api.http                  colección de peticiones (flujo feliz + casos negativos)
└── src/
    ├── main/java/gt/edu/cunoc/academic/    código (ver «Arquitectura»)
    ├── main/resources/
    │   ├── application.properties
    │   └── db/migration/                   V1 estudiantes · V2 cursos · V3 asignaciones
    └── test/java/gt/edu/cunoc/academic/    pruebas unitarias, de contrato HTTP y de concurrencia
```
