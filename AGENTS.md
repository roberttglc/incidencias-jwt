# Guía del proyecto: incidencias-jwt

## Tecnologías utilizadas
- Java 17 y Spring Boot 4.2.0 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`).
- Base de datos MySQL en desarrollo (`mysql-connector-j`) y H2 en memoria para los tests de integración.
- Autenticación stateless con JWT usando la librería `io.jsonwebtoken` (`jjwt` 0.12.6) y contraseñas cifradas con `BCryptPasswordEncoder`.
- Frontend sencillo en HTML, CSS y JavaScript puro servido desde `src/main/resources/static`.

## Convenciones y estructura
- Los paquetes siguen la estructura estándar por capas: `model`, `repository`, `dto`, `service`, `controller`, `security` y `exception`.
- Los DTOs se definen como `record` de Java con anotaciones de `jakarta.validation` cuando reciben datos del cliente.
- Las entidades JPA no se exponen directamente en los controladores; siempre se devuelven DTOs (`IncidenciaResponse`, `UsuarioResponse`, `AuthResponse`).
- Los errores de negocio y seguridad se centralizan en `GlobalExceptionHandler` y en los manejadores de `SecurityConfig` (`authenticationEntryPoint` para 401 y `accessDeniedHandler` para 403).

## Restricciones de clase
- Utilizar únicamente patrones vistos en clase: Spring Security con `SecurityFilterChain`, `OncePerRequestFilter`, `UserDetailsService`, `@PreAuthorize`, JPA/Hibernate con repositorios `JpaRepository` y validación estándar.
- No introducir frameworks de frontend (React, Angular, Vue) ni librerías externas de CSS; el frontend debe mantenerse en HTML y JavaScript vanilla.
- No aceptar el autor de una incidencia ni el rol inicial de un registro desde el cuerpo de la petición del cliente; obtener siempre el autor desde el usuario autenticado y asignar `ROLE_USER` por defecto en el registro.
- Mantener la clave de firma JWT y los datos de conexión configurados en `application.properties`.
