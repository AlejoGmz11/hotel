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
- [ ] 1 · Cuentas: registro, login, JWT y roles
- [ ] 2 · Publicaciones: alojamientos, habitaciones y fotos
- [ ] 3 · Búsqueda y detalle
- [ ] 4 · Reservas sin solapamientos
- [ ] 5 · Pagos con Mercado Pago (modo de prueba)
- [ ] 6 · Reseñas, favoritos, panel del anfitrión y mapa
- [ ] 7 · Publicación

## Decisiones

- **Monolito modular:** un solo backend ordenado por dominio; microservicios sumarían complejidad sin beneficio a esta escala.
- **El esquema lo maneja Flyway:** Hibernate solo lo valida.
- **Tests contra PostgreSQL real:** la regla de no solapar reservas usa funciones propias de PostgreSQL.
