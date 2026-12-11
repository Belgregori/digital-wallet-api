# Digital Money House

Digital Money House es una billetera digital con arquitectura de microservicios. Permite registrar una cuenta, verificar el correo, consultar el saldo, asociar una tarjeta, ingresar dinero, transferir a un CBU, CVU o alias y descargar el comprobante de la operación.

El cliente entra por el API Gateway. Cada carpeta es un proyecto Maven independiente. No hay un POM padre.

## Tecnologías

- Java 17
- Spring Boot 3.5
- Spring Cloud (Eureka, Gateway, OpenFeign)
- MySQL, JPA/Hibernate
- Docker y Docker Compose
- JWT. Keycloak no está integrado; el punto de cambio está en los filtros del gateway y de cada servicio
- Swagger/OpenAPI (springdoc)
- JUnit y RestAssured
- Git y GitHub

## Arquitectura

```mermaid
flowchart LR
    cliente[Cliente]
    gateway[api-gateway :8080]
    eureka[eureka-server :8761]
    users[users-service :8081]
    auth[auth-service :8082]
    account[account-service :8083]
    dbUsers[(digital_wallet_users)]
    dbAccounts[(digital_wallet_accounts)]

    cliente --> gateway
    gateway -->|/users/**| users
    gateway -->|/auth/** y /user/logout| auth
    gateway -->|/accounts/** y /cards/**| account
    users -->|abre la cuenta y actualiza el email| account
    users --> dbUsers
    account --> dbAccounts
    auth -->|credenciales internas| users
    users -. registro .-> eureka
    auth -. registro .-> eureka
    account -. registro .-> eureka
    gateway -. consulta .-> eureka
```

Los movimientos viven en `account-service`. No hay un microservicio separado de transacciones. El detalle de red, los logs y la nota de Keycloak están en [docs/arquitectura.md](docs/arquitectura.md).

| Servicio | Puerto | Responsabilidad |
|---|---|---|
| `eureka-server` | 8761 | Registro de servicios |
| `api-gateway` | 8080 | Entrada pública. No publica `/internal/**` |
| `users-service` | 8081 | Registro, perfil y correo. Base `digital_wallet_users` |
| `auth-service` | 8082 | Login, verificación, reseteo y logout. Emite el JWT |
| `account-service` | 8083 | Saldo, alias, tarjetas, ingresos y transferencias. Base `digital_wallet_accounts` |

## Instalación y ejecución

Requisitos: JDK 17 o superior, Maven 3.9 y MySQL 8 en `localhost:3306`. Para la opción con contenedores, Docker.

1. Clonar el repositorio.
2. Copiar `.env.example` a `.env` y completar `DB_PASSWORD`, `JWT_SECRET` (mínimo 32 caracteres) e `INTERNAL_API_KEY`. El mismo valor de cada secreto tiene que usarse en gateway, auth, users y account.
3. Crear las bases no hace falta: la URL de cada servicio usa `createDatabaseIfNotExist`.

Variables:

| Variable | Uso |
|---|---|
| `DB_USERNAME` | Usuario de MySQL. Si no se define, `root`. |
| `DB_PASSWORD` | Clave de MySQL. Obligatoria en users y account. |
| `JWT_SECRET` | Secreto HMAC. Obligatoria en gateway, auth, users y account. |
| `JWT_EXPIRATION_MS` | Vida del token. Por defecto `86400000`. |
| `INTERNAL_API_KEY` | Clave de los endpoints `/internal/**`. |
| `FRONTEND_URL` | Origen del enlace de reseteo. Por defecto `http://localhost:3000`. |
| `MAIL_FROM` | Remitente. Por defecto `no-reply@digitalmoneyhouse.local`. |
| `SMTP_HOST` | Si queda vacío, el código y el enlace salen en el log y en los headers `X-Verification-Code` y `X-Password-Reset-Link`. |
| `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | Datos SMTP. El puerto por defecto es `587`. |

### Con Maven y MySQL local

En PowerShell, antes de cada servicio:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<clave de MySQL>"
$env:JWT_SECRET = "<secreto de al menos 32 caracteres>"
$env:INTERNAL_API_KEY = "<clave interna compartida>"
```

Levantá en este orden, cada comando en su carpeta: `eureka-server`, `users-service`, `auth-service`, `account-service` y `api-gateway`.

```powershell
mvn spring-boot:run
```

### Con Docker Compose

En la raíz, con el `.env` completo:

```powershell
docker compose up --build
```

MySQL, Eureka y los cuatro servicios quedan en la red `digital-money`. Los puertos publicados son los de la tabla.

La aplicación se usa por `http://localhost:8080`. Swagger de cada servicio: `http://localhost:<puerto>/swagger-ui/index.html`.

## Endpoints principales

Todas las rutas de abajo, salvo registro, login, verificación y reseteo, piden `Authorization: Bearer <token>`. Un token ausente, vencido o revocado responde 403. El cuerpo de error es `{ "status", "error", "message" }`.

### Users

`POST /users/register` crea el usuario, abre la cuenta y envía el código de verificación. Responde 201.

```json
{
  "firstName": "Ana",
  "lastName": "Perez",
  "email": "ana@mail.com",
  "dni": "30111222",
  "phoneNumber": "1199887766",
  "password": "segura123"
}
```

```json
{
  "id": 1,
  "firstName": "Ana",
  "lastName": "Perez",
  "dni": "30111222",
  "email": "ana@mail.com",
  "phoneNumber": "1199887766",
  "account": {
    "id": 8,
    "cvu": "1234567890123456789012",
    "alias": "sol.luna.rio",
    "balance": 0.00
  }
}
```

`GET /users/{id}` devuelve el perfil con CVU y alias. `PATCH /users/{id}` actualiza en forma parcial nombre, apellido, DNI, email, teléfono o contraseña y responde 201. Si cambia el email, la cuenta pasa a ese email. Un JSON vacío o mal formado responde 400.

### Auth

`POST /auth/verify-email` con `{ "email", "code" }` responde 200. Sin verificar, el login responde 403.

`POST /auth/login` con `{ "email", "password" }` responde 200 `{ "token": "..." }`. Credenciales incorrectas: 401.

`POST /auth/forgot-password` con `{ "email" }` responde 200 si el correo existe y 404 si no. `POST /auth/reset-password` recibe el token y la nueva contraseña.

`POST /user/logout` invalida el token en todos los servicios y responde 200 `{ "message": "Sesión cerrada" }`.

### Cuentas, tarjetas y dinero

`GET /accounts/{id}` responde 200 con `id`, `userId`, `cvu`, `alias` y `balance`. Cuenta ajena: 403. Cuenta inexistente: 404.

`PATCH /accounts/{id}` cambia el alias. Ejemplo: `{ "alias": "rio.mar.sol" }`. Responde 200. Alias repetido: 409. Alias inválido: 400.

`POST /accounts/{id}/cards` crea la tarjeta ya asociada a la cuenta. Responde 201 y no devuelve el CVV. `POST /cards` no existe y responde 405. Número repetido: 409. Tarjeta vencida: 400.

```json
{
  "number": "4111111111111111",
  "holderName": "Ana Perez",
  "expirationDate": "12/28",
  "cvv": "123",
  "type": "DEBIT"
}
```

`GET /cards` lista las tarjetas del usuario. `GET /cards/accounts/{accountId}/cards/{cardId}` responde 200 con `{}` si esa tarjeta no está en la cuenta. `DELETE /cards/accounts/{accountId}/cards/{cardId}` responde 200 `{ "message": "Tarjeta eliminada" }`.

`POST /accounts/{id}/transferences` ingresa dinero desde una tarjeta asociada. Responde 201, tipo `INGRESO`. Tarjeta vencida, de otra cuenta o monto inválido: 400. Sin token: 403.

```json
{ "amount": 100.00, "cardId": 5, "description": "Sueldo" }
```

`POST /accounts/{id}/transferences/{destino}` transfiere saldo. El destino es un CBU o CVU de 22 dígitos, o un alias de tres palabras. Responde 200, tipo `SALIENTE`. Destino inexistente o mal formado: 400. Fondos insuficientes: 410 `{ "message": "Fondos insuficientes" }`. Un error no previsto: 500, sin secretos en el cuerpo.

```json
{ "amount": 30.00, "description": "Alquiler" }
```

`GET /accounts/{id}/transferences` devuelve hasta cinco destinatarios distintos, del más reciente al más antiguo: `holder`, `cvu` y `alias`.

`GET /accounts/{id}/activity` lista la actividad. `GET /accounts/{id}/activity/transferences/{id}` devuelve el detalle. `GET /accounts/{id}/activity/transferences/{id}/receipt` descarga el PDF con esos mismos datos (`Content-Type: application/pdf`).

`GET /accounts/{id}/transactions` lista los movimientos. Actividad y movimientos aceptan `period` (`today`, `yesterday`, `last_week`, `last_15_days`, `last_month`, `last_3_months`) o `from` y `to` (`yyyy-MM-dd`), `type` (`INGRESO` o `EGRESO`) y monto (`amountRange` o `minAmount`/`maxAmount`). Un filtro mal formado responde 400.

## Testing

La colección de Postman del sprint 4 está en [docs/postman/sprint-4.postman_collection.json](docs/postman/sprint-4.postman_collection.json). También está en `docs/testing/`. Cargá `token`, `accountId` y `destination`. Los requests traen `pm.test` para 200, 201, 400, 403, 410 y el PDF.

Tests de unidad, en cada servicio:

```powershell
mvn test
```

Con Eureka, el gateway y los tres servicios arriba, la suite de smoke contra `http://localhost:8080` está en `smoke-tests`:

```powershell
cd smoke-tests
mvn test
```

Si el gateway no está arriba, esa suite falla. Cubre registro, login, alias, tarjetas, actividad, ingreso, transferencia, destinatarios, comprobante y fondos insuficientes.

La prueba manual, las sesiones exploratorias y el QA sign-off están en `docs/testing/`.

## Decisiones y problemas resueltos

La identidad es JWT propio. Keycloak queda para un sprint posterior: se reemplaza la validación del token en el gateway y en los filtros de cada servicio, sin cambiar las rutas públicas.

El saldo se lee y se escribe con bloqueo de la fila. En una transferencia se bloquean las dos cuentas en orden de id, así dos operaciones simultáneas no se pisan y no se produce un deadlock.

La cuenta se reconoce por el email del token. Por eso, al cambiar el email del usuario, ese cambio también se guarda en la cuenta. Si no, el login nuevo respondía 403 al consultar el saldo.

La tarjeta no se crea suelta. Se da de alta ya asociada a la cuenta, y el vencimiento se vuelve a controlar en cada ingreso.

Las contraseñas se guardan con BCrypt. El CVV se valida y no se persiste. Los secretos viven en variables de entorno, no en los YAML.

## Organización

```text
├── README.md
├── docker-compose.yml
├── docs/
│   ├── arquitectura.md
│   ├── postman/
│   └── testing/
├── eureka-server/
├── api-gateway/
├── users-service/
├── auth-service/
├── account-service/
└── smoke-tests/
```
