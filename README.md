# Digital Money House

Billetera virtual del Sprint 1. Cinco proyectos Maven independientes (Java 17, Spring Boot 3.5). No hay un POM padre.

## Requisitos

- JDK 17 o superior
- Maven 3.9
- MySQL en `localhost:3306`
- Los servicios se descubren entre sí con Eureka

## Variables de entorno

La clave de MySQL, el secreto JWT y la clave del endpoint interno no están en los archivos de configuración. Definilas en la terminal antes de arrancar `users-service`, `auth-service` y `account-service`.

| Variable | Uso |
|---|---|
| `DB_USERNAME` | Usuario de MySQL. Si no se define, usa `root`. |
| `DB_PASSWORD` | Clave de MySQL. Obligatoria en users y account. |
| `JWT_SECRET` | Secreto HMAC del token. Mínimo 32 caracteres. Obligatoria en api-gateway, auth-service, users-service y account-service. Sin esta variable el gateway no arranca. |
| `JWT_EXPIRATION_MS` | Vida del token en milisegundos. Por defecto `86400000` (24 horas). |
| `INTERNAL_API_KEY` | Secreto interno. El mismo valor en auth-service, users-service y account-service. Auth lo exige para verificar credenciales. Users y account lo usan para consultar la blacklist de tokens en auth. |
| `FRONTEND_URL` | Origen del front para el enlace de reseteo. Si no se define, `http://localhost:3000`. |
| `MAIL_FROM` | Remitente del correo. Si no se define, `no-reply@digitalmoneyhouse.local`. |
| `SMTP_HOST` | Host SMTP. Si queda vacío, el código y el enlace se escriben en el log de `users-service` y en los headers `X-Verification-Code` y `X-Password-Reset-Link`. |
| `SMTP_PORT` | Puerto SMTP. Por defecto `587`. |
| `SMTP_USERNAME` | Usuario SMTP. Vacío si el servidor no pide autenticación. |
| `SMTP_PASSWORD` | Clave SMTP. |

Ejemplo en PowerShell, con valores propios:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<clave de MySQL>"
$env:JWT_SECRET = "<secreto de al menos 32 caracteres>"
$env:INTERNAL_API_KEY = "<clave interna compartida>"
```

Hay una plantilla vacía en `.env.example`. El archivo `.env` local no se versiona.

Las contraseñas de los usuarios se guardan con BCrypt. Un usuario cargado antes de este cambio, con la clave en texto plano, tiene que registrarse de nuevo.

## Cómo ejecutarlo

En este orden, cada comando en su carpeta:

```powershell
cd eureka-server
mvn spring-boot:run
```

```powershell
cd api-gateway
mvn spring-boot:run
```

```powershell
cd users-service
mvn spring-boot:run
```

```powershell
cd auth-service
mvn spring-boot:run
```

```powershell
cd account-service
mvn spring-boot:run
```

Tests:

```powershell
cd users-service
mvn test
cd ..\auth-service
mvn test
cd ..\account-service
mvn test
```

Con los cinco servicios levantados, la suite de smoke contra el gateway está en `smoke-tests`:

```powershell
cd smoke-tests
mvn test
```

## Servicios

| Servicio | Puerto | Qué hace |
|---|---|---|
| `eureka-server` | 8761 | Registro. No se registra a sí mismo. |
| `api-gateway` | 8080 | Enruta `/users/**` a users, `/auth/**` y `/user/logout` a auth. No publica `/internal/**`. |
| `users-service` | 8081 | `POST /users/register`, `GET /users/{id}` y `PUT /users/{id}`. Base `digital_wallet_users`. |
| `auth-service` | 8082 | `POST /auth/login`, `POST /auth/forgot-password`, `POST /auth/reset-password`, `POST /auth/verify-email` y `POST /user/logout`. JWT y blacklist en memoria. |
| `account-service` | 8083 | Cuentas, saldo, alias, movimientos y tarjetas. Base `digital_wallet_accounts`. |

Swagger UI, en users, auth y account: `http://localhost:<puerto>/swagger-ui/index.html`.

El tráfico de la aplicación entra por el gateway (`http://localhost:8080`).

## Cuentas

Al registrarse, `users-service` pide a `account-service` la cuenta (CVU, alias y saldo inicial) y envía un código de 6 dígitos. El login responde 403 hasta `POST /auth/verify-email`. `POST /auth/forgot-password` manda el enlace `${FRONTEND_URL}/reset-password?token=...` y `POST /auth/reset-password` guarda la nueva contraseña con BCrypt. El saldo, los movimientos, el alias y las tarjetas se consultan en `account-service`. La actividad está en `GET /accounts/{id}/activity` y el detalle en `GET /accounts/{id}/activity/transferences/{transferenceId}`. El mismo listado, y `GET /accounts/{id}/transactions`, aceptan `period` (`today`, `yesterday`, `last_week`, `last_15_days`, `last_month`, `last_3_months`) o `from`/`to` (`yyyy-MM-dd`), `type` (`INGRESO` o `EGRESO`) y monto (`amountRange` en `0_1000`, `1000_5000`, `5000_20000`, `20000_100000`, `over_100000`, o `minAmount`/`maxAmount`). Un filtro mal formado responde 400. El ingreso desde una tarjeta asociada sigue siendo `POST /accounts/{id}/transferences` y responde 201. La transferencia a un CBU, CVU o alias es `POST /accounts/{id}/transferences/{destino}` y responde 200; sin saldo responde 410 y si el destino no existe responde 400. `GET /accounts/{id}/transferences` devuelve hasta cinco destinatarios distintos. `GET /accounts/{id}/activity/transferences/{id}/receipt` descarga el comprobante PDF con los mismos datos del detalle. La tarjeta se crea ya asociada con `POST /accounts/{id}/cards`. `POST /cards` no existe. Un ingreso con tarjeta vencida responde 400. El saldo del ingreso y de la transferencia se actualiza con bloqueo de las cuentas. Si el usuario cambia el email, la cuenta pasa a ese mismo email. `GET /cards` lista las tarjetas del usuario. El perfil (`GET /users/{id}`) junta los datos personales con el CVU y el alias. El detalle está en [docs/arquitectura.md](docs/arquitectura.md).

## Documentación

- [Arquitectura y red](docs/arquitectura.md)
- [Testing kickoff](docs/testing/kickoff.md)
- [Testing exploratorio](docs/testing/exploratorio.md)
- [Testing manual](docs/testing/manual.md)
- [Suites smoke y regresión](docs/testing/suites.md)
