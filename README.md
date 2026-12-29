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

Piden sesión: `POST /api/bookings`, `GET /api/bookings/me` y `POST /api/bookings/{id}/cancel`. El precio se calcula en el servidor y queda congelado, con un 8 % de cargo por servicio. Se puede cancelar hasta 7 días antes de la llegada.

## Pagos

Una reserva nace como **pendiente de pago** y aparta la habitación 15 minutos. Pasa sola a **confirmada** cuando entra el pago, o a **vencida** si no llega a tiempo.

| Endpoint | Qué hace |
|---|---|
| `POST /api/bookings/{id}/payment` | Devuelve el link de pago |
| `POST /api/bookings/{id}/payment/check` | Consulta cómo quedó el pago, sin esperar el aviso |
| `POST /api/payments/webhook` | Aviso de Mercado Pago (público, firmado) |

### Sin cuenta de Mercado Pago

`docker compose` usa pagos **simulados**: una pantalla de la propia app para aprobar o rechazar. No se cobra nada. Fuera de Docker se activa con `PAYMENTS_SIMULATED=true`. No va en un entorno público: cualquiera confirmaría reservas sin pagar.

### Con Mercado Pago en modo de prueba

1. Creá una aplicación en [Tus integraciones](https://www.mercadopago.com.ar/developers/panel/app) y copiá el Access Token de las **credenciales de prueba** (no el de producción).
2. Copiá `.env.example` como `.env` y completá `MP_ACCESS_TOKEN`. Con token, los pagos simulados se desactivan.
3. Levantá con `docker compose up -d --build`, reservá y pagá en una ventana privada con una [tarjeta de prueba](https://www.mercadopago.com.ar/developers/es/docs/checkout-pro-preferences/integration-test/test-purchases) y el nombre `APRO` (aprobado) u `OTHE` (rechazado).

En local, Mercado Pago no puede avisarle a la app ni redirigir de vuelta: la API consulta el pago cada 15 segundos, así que alcanza con volver a **Mis viajes**. Para recibir avisos hace falta una URL `https` que apunte a http://localhost:4300 (un túnel): ponela en `APP_PUBLIC_URL` y copiá en `MP_WEBHOOK_SECRET` la firma secreta de la sección Webhooks.

Los precios están en dólares y Mercado Pago cobra en pesos, al valor fijo de `PAYMENT_ARS_PER_USD` (1500 por defecto, de ejemplo). El importe en pesos queda congelado al reservar.

### Límites conocidos

- Los reintegros son manuales, desde el panel de Mercado Pago. **Mis viajes** marca los pagos que hay que devolver (reserva cancelada o vencida que se cobró igual).
- Un reintegro o contracargo hecho después no cambia el estado de la reserva.

## Reseñas, favoritos y mapa

| Endpoint | Qué hace |
|---|---|
| `POST /api/bookings/{id}/review` | Reseña de 1 a 5 con comentario |
| `GET /api/favorites` | Alojamientos guardados que siguen publicados |
| `PUT` · `DELETE /api/favorites/{id}` | Guarda o quita un favorito |

Solo puede reseñar quien se alojó, una vez por estadía y desde el día de salida. Se publica con el nombre de pila; el detalle muestra el promedio y las 10 más recientes.

El mapa usa Leaflet con OpenStreetMap, así que necesita internet. El anfitrión marca la ubicación en el editor y es opcional. En público las coordenadas se redondean a un kilómetro, más o menos: la dirección exacta se ve recién en la reserva.

## Panel del anfitrión

`GET /api/host/bookings` devuelve las reservas de los alojamientos propios y cuatro números:

- **Ingresos del mes:** estadías pagadas y vigentes que empiezan este mes, sin el cargo por servicio. Lo cancelado o reintegrado no suma.
- **Ocupación:** noches confirmadas de los próximos 30 días sobre las habitaciones publicadas.
- **Reservas nuevas:** las de los últimos 7 días, sin las canceladas.
- **Calificación:** promedio de todas sus reseñas.

Del huésped se ve el nombre y, solo mientras se lo espera o está alojado, el teléfono. El panel es de consulta: el anfitrión no puede cancelar reservas.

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

Fuera de Docker los pagos arrancan apagados: para reservar, definí antes `PAYMENTS_SIMULATED=true`.

Si el stack completo está levantado, antes hay que frenarlo con `docker compose down` para liberar los puertos.

Tests: `./mvnw verify` en `backend` (necesita Docker, usa Testcontainers) y `npm test` en `frontend`.

## Hoja de ruta

- [x] 0 · Base: proyecto, Docker Compose, Flyway, CI
- [x] 1 · Cuentas: registro, login, JWT y roles
- [x] 2 · Publicaciones: alojamientos, habitaciones y fotos
- [x] 3 · Búsqueda y detalle
- [x] 4 · Reservas sin solapamientos
- [x] 5 · Pagos: reserva con vencimiento y pago simulado. Mercado Pago queda preparado y apagado; falta probarlo con credenciales
- [x] 6 · Reseñas, favoritos, panel del anfitrión y mapa
- [ ] 7 · Publicación

## Decisiones

- **Monolito modular:** un solo backend ordenado por dominio; microservicios sumarían complejidad sin beneficio a esta escala.
- **El esquema lo maneja Flyway:** Hibernate solo lo valida.
- **Sesión:** access token de 15 minutos que vive solo en memoria, y refresh token en una cookie `httpOnly` y `SameSite=Strict`, de un solo uso y guardado como hash.
- **Los guards de Angular solo ordenan la navegación:** los permisos se controlan en la API.
- **Sin doble reserva:** una restricción de exclusión de PostgreSQL impide que dos reservas vigentes de una misma habitación se crucen, y el bloqueo del tipo de habitación hace que los pedidos simultáneos se atiendan de a uno. El día de salida queda libre para otro huésped.
- **Pagos:** el aviso no se da por cierto: se verifica la firma y se consulta el pago a Mercado Pago. Cada pago se guarda una sola vez, y la reserva se bloquea mientras se aplica.
- **Cada habitación es una fila:** bajar la cantidad las desactiva en vez de borrarlas, para no perder reservas futuras.
- **Fotos:** el tipo se valida por el contenido del archivo, y el almacenamiento está detrás de una interfaz (disco o Cloudinary).
- **Tests contra PostgreSQL real:** la regla de no solapar reservas usa funciones propias de PostgreSQL.
