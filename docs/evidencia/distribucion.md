# Evidencia de la imagen, el health check y el log JSON (E5)

Respuestas observadas el 2026-12-29 21:27 CST con `docker compose up -d` sobre una base vacía y un `.env` desechable. La imagen es `doueduar2020/academic-api:1.0.0`, construida con el [Dockerfile](../../Dockerfile) de este repositorio antes de publicarla. La captura usó el puerto 18080; con la configuración por defecto es el 8080. Se omite la cabecera `Date`.

Sobre ese mismo contenedor, las 45 peticiones de la colección [http/academic-api.http](../../http/academic-api.http) respondieron el código que indica su título.

## 1. El sistema arranca desde la imagen, sin construir nada

```bash
docker compose up -d --no-build --wait
docker compose ps --format 'table {{.Service}}\t{{.Image}}\t{{.Status}}'
```

```text
SERVICE    IMAGE                             STATUS
app        doueduar2020/academic-api:1.0.0   Up 6 seconds (healthy)
postgres   postgres:16-alpine                Up 12 seconds (healthy)
```

La API no corre como root, y la imagen final no trae JDK ni Maven:

```bash
docker compose exec app id
docker compose exec app sh -c 'which javac mvn || echo "sin JDK ni Maven"'
```

```text
uid=100(app) gid=101(app) groups=101(app)
sin JDK ni Maven
```

## 2. Health check

```bash
curl -i http://localhost:8080/actuator/health
```

```http
HTTP/1.1 200 
X-Trace-Id: 9fe6bea6d1b245eb99e92edbb5a2aba6
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/vnd.spring-boot.actuator.v3+json
Transfer-Encoding: chunked

{"groups":["liveness","readiness"],"status":"UP"}
```

No aparecen la base de datos, el disco ni ningún otro componente.

### Con PostgreSQL detenido

```bash
docker compose stop postgres
curl -i http://localhost:8080/actuator/health/readiness
curl -i http://localhost:8080/actuator/health/liveness
```

| Consulta | Respuesta | Tiempo |
| :--- | :--- | :--- |
| `/actuator/health/readiness` | `503` `{"status":"DOWN"}` | 3.0 s |
| `/actuator/health/liveness` | `200` `{"status":"UP"}` | 0.004 s |

El proceso sigue vivo, pero no puede atender. Tras seis consultas fallidas, poco más de un minuto, Docker marca el contenedor `unhealthy`. Al volver PostgreSQL, la readiness responde 200 sin reiniciar la API.

### Los demás endpoints de Actuator no se exponen

```bash
curl -i http://localhost:8080/actuator/env
```

```http
HTTP/1.1 401 
X-Trace-Id: 081722b13c2e4717a9d0a727eed1d1c8
WWW-Authenticate: Bearer
Content-Type: application/problem+json

{"detail":"Se requiere un token de acceso (Authorization: Bearer)","instance":"/actuator/env","status":401,"title":"No autenticado","traceId":"081722b13c2e4717a9d0a727eed1d1c8"}
```

Con un token válido la respuesta es 404 (petición 42 de la colección): el endpoint no existe por HTTP.

## 3. Log JSON

```bash
docker compose logs --no-log-prefix app
```

Dos líneas del arranque y una petición. Cada línea es un objeto; aquí la última se muestra con sangría:

```json
{"@timestamp":"2026-12-30T03:27:05.064659688Z","log":{"level":"INFO","logger":"gt.edu.cunoc.academic.AcademicApiApplication"},"process":{"pid":1,"thread":{"name":"main"}},"service":{"name":"academic-api","version":"1.0.0"},"message":"Started AcademicApiApplication in 3.483 seconds (process running for 3.751)","tags":["COMMONS-LOGGING"],"ecs":{"version":"8.11"}}
{"@timestamp":"2026-12-30T03:27:05.280238287Z","log":{"level":"INFO","logger":"gt.edu.cunoc.academic.identity.features.seedstaff.startup.SeedStaffAtStartup"},"process":{"pid":1,"thread":{"name":"main"}},"service":{"name":"academic-api","version":"1.0.0"},"message":"Cuentas del personal creadas: [COORDINATOR, ASSISTANT]","ecs":{"version":"8.11"}}
```

```json
{
  "@timestamp": "2026-12-30T03:27:07.790408785Z",
  "log": { "level": "INFO", "logger": "gt.edu.cunoc.academic.shared.web.RequestTracingFilter" },
  "process": { "pid": 1, "thread": { "name": "http-nio-8080-exec-5" } },
  "service": { "name": "academic-api", "version": "1.0.0" },
  "message": "GET /api/students/1/courses -> 401 (1 ms)",
  "traceId": "soporte-2026-002",
  "ecs": { "version": "8.11" }
}
```

### De una respuesta a su línea de log

Esa petición se envió con un identificador propio. El mismo valor está en la cabecera, en el cuerpo del error y en el log:

```bash
curl -i -H 'X-Trace-Id: soporte-2026-002' http://localhost:8080/api/students/1/courses
docker compose logs --no-log-prefix app | jq -c 'select(.traceId == "soporte-2026-002")'
```

```http
HTTP/1.1 401 
X-Trace-Id: soporte-2026-002
WWW-Authenticate: Bearer
Content-Type: application/problem+json

{"detail":"Se requiere un token de acceso (Authorization: Bearer)","instance":"/api/students/1/courses","status":401,"title":"No autenticado","traceId":"soporte-2026-002"}
```

### Sin datos sensibles

Después de la colección completa (inicios de sesión correctos y fallidos, registros, duplicados y consultas), el log tenía 84 líneas, todas JSON válido. Se buscó en ellas:

| Dato | Líneas que lo contienen |
| :--- | :---: |
| Los valores de `DB_PASSWORD`, `JWT_SECRET`, `APP_COORDINATOR_PASSWORD` y `APP_ASSISTANT_PASSWORD` | 0 |
| Un JWT (`eyJ…`) | 0 |
| Los usuarios del personal | 0 |
| Los carnés y correos registrados | 0 |

También se enviaron 40 registros simultáneos con carnés repetidos: 6 respondieron 201 y 34, 409. En siete casos fue PostgreSQL quien rechazó la fila, y tanto el log de la API como el de la base registraron solo el nombre de la restricción (`uk_student_carne`), sin el carné.
