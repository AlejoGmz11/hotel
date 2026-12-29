# posada

Reservas de alojamientos (hoteles, hosterías, cabañas y departamentos) en Argentina. Proyecto de portfolio en desarrollo.

**Stack:** Java 21 · Spring Boot 4 · PostgreSQL 17 · Flyway · Angular 22 · Tailwind CSS · Docker

## Levantar todo

Requiere Docker.

```bash
docker compose up -d --build --wait
```

| Qué | Dónde |
|---|---|
| Web | http://localhost:4300 |
| API | http://localhost:8081/actuator/health |
| Documentación de la API | http://localhost:8081/swagger-ui.html |

Para apagarlo: `docker compose down`. Si un puerto está ocupado, se cambia con `DB_PORT`, `API_PORT` o `WEB_PORT`.

## Cuentas

Desde la web se crea una cuenta de huésped o de anfitrión; el rol de administrador no se puede pedir.

| Endpoint | Qué hace |
|---|---|
| `POST /api/auth/register` | Crea la cuenta e inicia sesión |
| `POST /api/auth/login` | Inicia sesión |
| `POST /api/auth/refresh` | Renueva la sesión |
| `POST /api/auth/logout` | Cierra la sesión |

Fuera de tu máquina hay que definir `JWT_SECRET` (32 bytes o más) y servir todo por HTTPS.

## Publicaciones

Un anfitrión carga un alojamiento como borrador, le suma habitaciones y fotos (JPG, PNG o WebP, hasta 5 MB y 10 por alojamiento) y lo publica. Todo vive bajo `/api/host/properties` y cada anfitrión solo accede a lo suyo.

Por defecto las fotos se guardan en disco. Para usar Cloudinary, copiá `.env.example` como `.env` y completá `CLOUDINARY_URL`; `docker compose` lo lee solo.

## Búsqueda

`GET /api/properties` es público y devuelve de a 12. Filtra por `city` (ciudad o provincia, sin importar tildes ni mayúsculas), `checkIn`, `checkOut`, `guests`, `type`, `minPrice`, `maxPrice`, `amenity` (repetible) y `page`. `GET /api/properties/{id}` da el detalle y, si se pasan las fechas, cuántas habitaciones quedan y cuánto sale.

`docker compose` carga alojamientos de muestra la primera vez (se desactiva con `SEED_DEMO=false`).

## Reservas

Piden sesión: `POST /api/bookings`, `GET /api/bookings/me` y `POST /api/bookings/{id}/cancel`. El precio se calcula en el servidor y queda congelado, con un 8 % de cargo por servicio. Se puede cancelar hasta 7 días antes de la llegada. Por ahora se confirman sin cobrar; el pago llega con la fase 5.

## Desarrollar

Requiere JDK 21, Node 24 y Docker.

Primero la base de datos:

```bash
docker compose up -d db
```

En una terminal, la API (desde `backend`):

```bash
./mvnw spring-boot:run
```

En otra, la web (desde `frontend`), en http://localhost:4300:

```bash
npm install
npm start
```

Si el stack completo está levantado, antes hay que frenarlo con `docker compose down` para liberar los puertos.

Tests: `./mvnw verify` en `backend` (necesita Docker, usa Testcontainers) y `npm test` en `frontend`.

## Hoja de ruta

- [x] 0 · Base: proyecto, Docker Compose, Flyway, CI
- [x] 1 · Cuentas: registro, login, JWT y roles
- [x] 2 · Publicaciones: alojamientos, habitaciones y fotos
- [x] 3 · Búsqueda y detalle
- [x] 4 · Reservas sin solapamientos
- [ ] 5 · Pagos con Mercado Pago (modo de prueba)
- [ ] 6 · Reseñas, favoritos, panel del anfitrión y mapa
- [ ] 7 · Publicación

## Decisiones

- **Monolito modular:** un solo backend ordenado por dominio; microservicios sumarían complejidad sin beneficio a esta escala.
- **El esquema lo maneja Flyway:** Hibernate solo lo valida.
- **Sesión:** access token de 15 minutos que vive solo en memoria, y refresh token en una cookie `httpOnly` y `SameSite=Strict`, de un solo uso y guardado como hash.
- **Los guards de Angular solo ordenan la navegación:** los permisos se controlan en la API.
- **Sin doble reserva:** una restricción de exclusión de PostgreSQL impide que dos reservas vigentes de una misma habitación se crucen, y el bloqueo del tipo de habitación hace que los pedidos simultáneos se atiendan de a uno. El día de salida queda libre para otro huésped.
- **Cada habitación es una fila:** bajar la cantidad las desactiva en vez de borrarlas, para no perder reservas futuras.
- **Fotos:** el tipo se valida por el contenido del archivo, y el almacenamiento está detrás de una interfaz (disco o Cloudinary).
- **Tests contra PostgreSQL real:** la regla de no solapar reservas usa funciones propias de PostgreSQL.
