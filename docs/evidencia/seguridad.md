# Evidencia de seguridad (E4)

Respuestas observadas el 2026-12-21 15:08 CST con la API en `./mvnw spring-boot:run`, una base PostgreSQL 16
vacía y las credenciales de `.env`. La captura usó el puerto 8081; con la configuración por defecto es el 8080.
Los comandos leen el usuario y la contraseña de las variables de `.env` (`set -a; . ./.env; set +a`), así que
ninguna contraseña aparece aquí. Los tokens se recortan a sus primeros 24 caracteres; se omite la cabecera `Date`.

Las tres respuestas que pide el enunciado son la **2** (acceso válido), la **3** y la **4** (401) y la **5** (403).

### 1. Iniciar sesión como coordinador → 200 con el token

```bash
curl -i -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d "{\"username\":\"$APP_COORDINATOR_USERNAME\",\"password\":\"$APP_COORDINATOR_PASSWORD\"}"
```

Respuesta observada:

```http
HTTP/1.1 200 
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Content-Length: 417

{
  "accessToken": "eyJraWQiOiJGaEVxNmRXc2NS…",
  "tokenType": "Bearer",
  "expiresIn": 1800
}
```

Para guardar el token en una variable:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d "{\"username\":\"$APP_COORDINATOR_USERNAME\",\"password\":\"$APP_COORDINATOR_PASSWORD\"}" | jq -r .accessToken)
```

Contenido (payload) del token del coordinador, decodificado; la firma no se muestra:

```json
{
  "iss": "academic-api",
  "sub": "coordinador",
  "exp": 1797889120,
  "iat": 1797887320,
  "permissions": [
    "courses:write",
    "enrollments:write",
    "students:write"
  ],
  "roles": [
    "COORDINATOR"
  ]
}
```

Y el del asistente: su rol no concede `courses:write`.

```json
{
  "sub": "asistente",
  "roles": [
    "ASSISTANT"
  ],
  "permissions": [
    "enrollments:write",
    "students:write"
  ]
}
```

### 2. Acceso válido: el coordinador registra un curso (permiso courses:write) → 201

```bash
curl -i -X POST http://localhost:8080/api/courses -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"code":"IS-101","name":"Introducción a la programación","capacity":30}'
```

Respuesta observada:

```http
HTTP/1.1 201 
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Transfer-Encoding: chunked

{
  "id": 1,
  "code": "IS-101",
  "name": "Introducción a la programación",
  "capacity": 30,
  "availableSeats": 30
}
```

### 3. Sin token → 401 Problem Details

```bash
curl -i -X POST http://localhost:8080/api/courses -H 'Content-Type: application/json' \
  -d '{"code":"IS-102","name":"Sin token","capacity":30}'
```

Respuesta observada:

```http
HTTP/1.1 401 
WWW-Authenticate: Bearer
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Transfer-Encoding: chunked

{
  "detail": "Se requiere un token de acceso (Authorization: Bearer)",
  "instance": "/api/courses",
  "status": 401,
  "title": "No autenticado"
}
```

### 4. Token alterado (la firma no coincide) → 401 Problem Details

```bash
curl -i http://localhost:8080/api/courses/IS-101/students?from=2026-01-01\&to=2026-12-31 \
  -H "Authorization: Bearer ${TOKEN}x"
```

Respuesta observada:

```http
HTTP/1.1 401 
WWW-Authenticate: Bearer error="invalid_token"
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Transfer-Encoding: chunked

{
  "detail": "El token de acceso no es válido o ya venció",
  "instance": "/api/courses/IS-101/students",
  "status": 401,
  "title": "No autenticado"
}
```

### 5. Token válido sin el permiso: el asistente intenta registrar un curso → 403 Problem Details

```bash
curl -i -X POST http://localhost:8080/api/courses -H "Authorization: Bearer $TOKEN_ASISTENTE" \
  -H 'Content-Type: application/json' -d '{"code":"IS-103","name":"Sin permiso","capacity":30}'
```

Respuesta observada:

```http
HTTP/1.1 403 
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Transfer-Encoding: chunked

{
  "detail": "No tiene permiso para realizar esta operación",
  "instance": "/api/courses",
  "status": 403,
  "title": "Acceso denegado"
}
```

### 6. El mismo asistente sí registra un estudiante (permiso students:write) → 201

```bash
curl -i -X POST http://localhost:8080/api/students -H "Authorization: Bearer $TOKEN_ASISTENTE" \
  -H 'Content-Type: application/json' -d '{"carne":"202612345","name":"Ana López","email":"ana.lopez@ejemplo.com"}'
```

Respuesta observada:

```http
HTTP/1.1 201 
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Transfer-Encoding: chunked

{
  "id": 1,
  "carne": "202612345",
  "name": "Ana López",
  "email": "ana.lopez@ejemplo.com",
  "registeredAt": "2026-12-21T15:08:40-06:00"
}
```

### 7. Contraseña incorrecta → 401, mismo mensaje que un usuario inexistente

```bash
curl -i -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d "{\"username\":\"$APP_COORDINATOR_USERNAME\",\"password\":\"no-es-la-contraseña\"}"
```

Respuesta observada:

```http
HTTP/1.1 401 
WWW-Authenticate: Bearer
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Transfer-Encoding: chunked

{
  "detail": "Usuario o contraseña incorrectos",
  "instance": "/api/auth/login",
  "status": 401,
  "title": "No autenticado"
}
```

