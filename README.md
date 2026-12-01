# API de Incidencias del Centro con JWT

Aplicación web para registrar y gestionar las incidencias de un centro educativo (averías en aulas, fallos de equipos informáticos, etc.), con autenticación basada en JWT y control de permisos por rol.

## Funcionalidades

- Registro público de usuarios con rol inicial `ROLE_USER` y contraseña cifrada con BCrypt.
- Inicio de sesión con generación de un JWT firmado que incluye identificador de usuario, roles, fecha de caducidad y el nombre completo del usuario.
- Creación de incidencias asignando automáticamente el autor a partir del token autenticado.
- Estados de incidencia: `ABIERTA`, `EN_PROCESO` y `RESUELTA`.
- Control de acceso por rol:
  - `ROLE_USER`: crea incidencias y consulta únicamente las suyas (tanto en el listado como por ID).
  - `ROLE_TECNICO`: consulta todas las incidencias y puede cambiar su estado.
  - `ROLE_ADMIN`: tiene acceso total, incluyendo eliminar incidencias, listar usuarios y cambiar sus roles.
- Frontend básico en HTML, CSS y JavaScript puro para probar todas las operaciones desde el navegador.

## Requisitos y configuración

- Java 17 o superior.
- MySQL en ejecución en `localhost:3306` (la aplicación crea la base de datos `incidencias_jwt` automáticamente si no existe).
- Maven Wrapper incluido en el proyecto (`mvnw.cmd` en Windows, `./mvnw` en Linux/macOS).

En `src/main/resources/application.properties` se configuran los datos de conexión a MySQL y los parámetros del JWT:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/incidencias_jwt?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=Europe/Madrid&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=

app.jwt.secret=Y2xhdmUtc2VjcmV0YS1wYXJhLWZpcm1hci1qd3QtZGVsLWNlbnRyby1lZHVjYXRpdm8tMjAyNg==
app.jwt.expiration-ms=3600000
```

## Ejecución

1. Arrancar MySQL y verificar las credenciales en `application.properties`.
2. Ejecutar el backend desde la raíz del proyecto:
   ```bash
   ./mvnw spring-boot:run
   ```
   En Windows:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
3. Abrir el frontend directamente en el navegador en `http://localhost:8080`.
4. Para preparar el primer administrador, registra un usuario desde el frontend o con `/api/auth/registro` y actualiza su rol directamente en MySQL:
   ```sql
   UPDATE usuarios SET rol = 'ROLE_ADMIN' WHERE username = 'admin';
   ```
   Después inicia sesión de nuevo con ese usuario para obtener un JWT con el rol actualizado y ya podrás asignar `ROLE_TECNICO` a otros usuarios desde la interfaz.

Para ejecutar los tests de integración (usan H2 en memoria, sin necesidad de tener MySQL arrancado):
```powershell
.\mvnw.cmd test
```

## Endpoints principales

| Método | Ruta | Permisos | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/registro` | Público | Registra un usuario nuevo con rol `ROLE_USER`. |
| `POST` | `/api/auth/login` | Público | Autentica al usuario y devuelve el token JWT. |
| `POST` | `/api/incidencias` | Autenticado | Crea una incidencia asignando como autor al usuario del token. |
| `GET` | `/api/incidencias` | Autenticado | `USER` ve solo sus incidencias; `TECNICO` y `ADMIN` ven todas. |
| `GET` | `/api/incidencias/{id}` | Autenticado | `USER` solo accede si es el autor (si no, `403`); `TECNICO` y `ADMIN` acceden a cualquiera. |
| `PATCH` | `/api/incidencias/{id}/estado` | `TECNICO`, `ADMIN` | Cambia el estado (`ABIERTA`, `EN_PROCESO`, `RESUELTA`). |
| `DELETE` | `/api/incidencias/{id}` | `ADMIN` | Elimina una incidencia por su ID. |
| `GET` | `/api/usuarios` | `ADMIN` | Lista todos los usuarios registrados. |
| `PATCH` | `/api/usuarios/{id}/rol` | `ADMIN` | Cambia el rol de un usuario (`ROLE_USER`, `ROLE_TECNICO`, `ROLE_ADMIN`). |

## Uso de inteligencia artificial

- **Herramienta utilizada**: Asistente de código integrado en el IDE (Antigravity).
- **Tipo de herramienta**: Herramienta orientada al desarrollo integrada en el entorno de trabajo, con capacidad para leer y editar archivos del proyecto y ejecutar comandos de compilación y pruebas.

### Principales prompts utilizados

1. *"Configura pom.xml con las dependencias de JJWT para firmar tokens JWT y H2 para los tests, manteniendo MySQL en application.properties."*
2. *"Crea las entidades Usuario e Incidencia con sus repositorios JPA y los DTOs necesarios para registro, login, incidencias y cambio de rol."*
3. *"Implementa JwtService, JwtAuthFilter y SecurityConfig para autenticar por Bearer token, devolver 401 si falta el token o es inválido y 403 si faltan permisos."*
4. *"Implementa IncidenciaService e IncidenciaController comprobando que un ROLE_USER solo pueda consultar sus propias incidencias incluso si cambia el id de la URL."*
5. *"Genera un frontend básico en HTML, CSS y JavaScript puro en static/ que guarde el JWT en localStorage y muestre las acciones según el rol."*

## Decisiones técnicas y problemas resueltos

- **Comprobación de autoría en el servicio**: Para evitar que un usuario básico consulte incidencias ajenas cambiando el ID en `GET /api/incidencias/{id}`, se comprueba en `IncidenciaService` que `incidencia.getAutor().getId()` coincida con el `id` del `UsuarioPrincipal` autenticado. Si no coincide y el rol es `ROLE_USER`, se lanza `AccessDeniedException`, que `GlobalExceptionHandler` convierte en `403 Forbidden`.
- **Diferenciación clara entre 401 y 403**: En `SecurityConfig` se definieron tanto `authenticationEntryPoint` (para peticiones sin token o con token inválido/caducado, devolviendo `401`) como `accessDeniedHandler` (para usuarios autenticados sin el rol necesario, devolviendo `403`).
- **Tests con H2 y MockMvc**: En Spring Boot 4.2.0 el paquete de `@AutoConfigureMockMvc` cambió respecto a versiones anteriores, así que en los tests de integración se optó por inicializar `MockMvc` con `MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()` y usar H2 en modo MySQL para no depender de una base de datos externa al lanzar `./mvnw test`.
- **Frontend servido desde `static/`**: Se colocaron `index.html`, `styles.css` y `app.js` dentro de `src/main/resources/static/` para evitar tener que levantar un servidor aparte y evitar problemas de origen cruzado al probar en local, manteniendo además la configuración CORS en `SecurityConfig` por si se consume desde otro puerto.

## Reflexión: cambio de rol con un JWT activo

Si un administrador cambia el rol de un usuario en base de datos mientras este conserva un JWT válido, el usuario seguirá manteniendo **los permisos antiguos** hasta que el token caduque o vuelva a iniciar sesión. Esto ocurre porque en un esquema stateless el `JwtAuthFilter` lee los roles directamente de los claims firmados dentro del token sin consultar la base de datos en cada petición.

Para aplicar el cambio de forma inmediata sin obligar al usuario a iniciar sesión de nuevo existen varias opciones:

1. **Consultar el usuario en base de datos en cada petición**: El filtro lee el `username` del token y carga los permisos actuales desde `UsuarioDetailsService`.
   - *Ventaja*: Los cambios de rol o bloqueos de cuenta se aplican al instante.
   - *Inconveniente*: Se pierde parte de la ventaja stateless del JWT al añadir una consulta a base de datos en cada petición.
2. **Lista de revocación o versión de token en caché/BD (por ejemplo, Redis)**: Guardar una versión de permisos por usuario (`tokenVersion`) o invalidar tokens emitidos antes de la fecha del cambio de rol.
   - *Ventaja*: Muy rápido si se apoya en caché en memoria (Redis) y permite invalidar sesiones concretas.
   - *Inconveniente*: Añade infraestructura y complejidad al proyecto.
3. **Tokens de corta duración con Refresh Token**: Emitir JWT de acceso muy cortos (5-15 minutos) junto con un refresh token que consulte el rol actualizado al renovar.
   - *Ventaja*: Equilibra rendimiento y seguridad sin consultar la BD en cada petición.
   - *Inconveniente*: Existe una pequeña ventana de tiempo hasta que caduca el access token, y requiere implementar el endpoint de refresco.

Para una aplicación de centro educativo con un volumen moderado de peticiones, la opción más práctica sería **consultar los permisos actuales en base de datos dentro del filtro** (o apoyarse en una caché sencilla en memoria), ya que simplifica la lógica y garantiza que un cambio de rol o baja de usuario surta efecto inmediato.
