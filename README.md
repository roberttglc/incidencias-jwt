# API de Incidencias del Centro

Aplicación web con Spring Boot y JWT para registrar y gestionar incidencias de un centro educativo (averías en aulas, equipos informáticos, etc.) según el rol del usuario.

## Funcionalidades

- Registro público con rol `ROLE_USER` y contraseñas cifradas con BCrypt.
- Login con JWT firmado (`id`, `roles`, `nombre` y fecha de caducidad).
- Gestión de incidencias con estados `ABIERTA`, `EN_PROCESO` y `RESUELTA`:
  - `ROLE_USER`: crea incidencias y consulta solo las suyas (listado y por ID).
  - `ROLE_TECNICO`: consulta todas las incidencias y cambia su estado.
  - `ROLE_ADMIN`: además puede eliminar incidencias, listar usuarios y cambiar sus roles.
- Frontend sencillo en HTML, CSS y JavaScript puro servido desde `static/`.

## Requisitos y ejecución

- Java 17+ y MySQL en `localhost:3306` (la base de datos `incidencias_jwt` se crea automáticamente).
- Configurar usuario, contraseña de MySQL y clave JWT en `src/main/resources/application.properties`.

Arrancar la aplicación:
```powershell
.\mvnw.cmd spring-boot:run
```
El frontend queda disponible en `http://localhost:8080`.

Para crear el primer administrador, registra un usuario desde la web y actualiza su rol en MySQL:
```sql
UPDATE usuarios SET rol = 'ROLE_ADMIN' WHERE username = 'admin';
```
Vuelve a iniciar sesión con ese usuario para obtener el token actualizado.

Para ejecutar los tests (usan H2 en memoria):
```powershell
.\mvnw.cmd test
```

## Endpoints principales

| Método | Ruta | Permisos |
| :--- | :--- | :--- |
| `POST` | `/api/auth/registro` | Público |
| `POST` | `/api/auth/login` | Público |
| `POST` | `/api/incidencias` | Autenticado |
| `GET` | `/api/incidencias` | Autenticado (`USER` solo ve las suyas) |
| `GET` | `/api/incidencias/{id}` | Autenticado (`USER` solo si es el autor) |
| `PATCH` | `/api/incidencias/{id}/estado` | `ROLE_TECNICO`, `ROLE_ADMIN` |
| `DELETE` | `/api/incidencias/{id}` | `ROLE_ADMIN` |
| `GET` | `/api/usuarios` | `ROLE_ADMIN` |
| `PATCH` | `/api/usuarios/{id}/rol` | `ROLE_ADMIN` |

## Uso de inteligencia artificial

- **Herramienta**: Asistente integrado en el IDE (herramienta orientada al desarrollo).
- **Prompts principales utilizados**:
  - *"Ayúdame a crear un frontend básico en HTML y JS puro para probar el login con JWT, listar incidencias y cambiar estados según el rol."*
  - *"En Spring Boot 4.2 me falla `@AutoConfigureMockMvc` en los tests de integración, ¿cómo configuro `MockMvc` con Spring Security?"*
  - *"El servicio MySQL84 de Windows se detiene al iniciarlo y en el `.err` sale `ibdata1 must be writable`, ¿cómo lo soluciono?"*

## Problemas encontrados y decisiones técnicas

- **Autoría en incidencias**: En `IncidenciaService` se obtiene el autor desde el usuario autenticado (`@AuthenticationPrincipal`) y al consultar por ID se comprueba que coincida con el autor si su rol es `ROLE_USER`, lanzando `AccessDeniedException` (403) en caso contrario.
- **Respuestas 401 y 403**: Se configuraron `authenticationEntryPoint` (401 cuando falta el token o es inválido) y `accessDeniedHandler` (403 cuando faltan permisos) en `SecurityConfig`.
- **Tests de integración**: Al usar Spring Boot 4.2.0 se inicializó `MockMvc` con `MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()` sobre H2 en memoria para no depender de MySQL en los tests.
- **Conexión a MySQL en local**: Hubo que iniciar el servicio de MySQL y ajustar la contraseña de `root` en `application.properties`.
