# Arquitectura

Digital Money House es un conjunto de servicios Spring Boot. Cada carpeta es un proyecto Maven propio. El cliente entra por el API Gateway. Eureka resuelve el nombre de cada servicio.

## Diagrama de arquitectura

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
    users -->|abre la cuenta| account
    users -->|datos personales| dbUsers
    auth -->|POST /internal/credentials/verify| users
    users -. registro .-> eureka
    auth -. registro .-> eureka
    account -. registro .-> eureka
    gateway -. consulta .-> eureka
    account --> dbAccounts
```

`/internal/**` no tiene ruta en el gateway. Auth llama a users por el nombre de Eureka y envía el header `X-Internal-Token`. Users responde 401 si el header no coincide y nunca devuelve el hash de la contraseña.

## Esquema de red

Todo corre en la máquina local. MySQL escucha en `localhost:3306`. El resto de los puertos son HTTP.

```mermaid
flowchart TB
    subgraph host [localhost]
        cliente[Cliente HTTP]
        gw[8080 api-gateway]
        eu[8761 eureka-server]
        us[8081 users-service]
        au[8082 auth-service]
        ac[8083 account-service]
        my[(3306 MySQL)]
    end

    cliente -->|HTTP público| gw
    gw -->|lb://users-service| us
    gw -->|lb://auth-service| au
    gw -->|lb://account-service /accounts y /cards| ac
    au -->|HTTP interno con X-Internal-Token| us
    us -->|abre la cuenta| ac
    gw -->|consulta tokens revocados| au
    us -->|consulta tokens revocados| au
    ac -->|consulta tokens revocados| au
    us -->|JDBC digital_wallet_users| my
    ac -->|JDBC digital_wallet_accounts| my
    gw --- eu
    us --- eu
    au --- eu
    ac --- eu
```

| Origen | Destino | Puerto | Qué circula |
|---|---|---|---|
| Cliente | api-gateway | 8080 | Registro, login y logout |
| api-gateway | users-service | 8081 | `/users/**` |
| api-gateway | auth-service | 8082 | `/auth/**`, `/user/logout` y consulta de tokens revocados |
| api-gateway | account-service | 8083 | `/accounts/**` y `/cards/**` |
| auth-service | users-service | 8081 | Verificación de credenciales, solo con clave interna |
| users-service | account-service | 8083 | Alta de la cuenta y lectura de CVU y alias |
| users-service | auth-service | 8082 | Consulta de tokens revocados |
| account-service | auth-service | 8082 | Consulta de tokens revocados |
| users-service | MySQL | 3306 | Base `digital_wallet_users` |
| account-service | MySQL | 3306 | Base `digital_wallet_accounts` |
| Cada servicio | eureka-server | 8761 | Registro y descubrimiento |

## Dueño de la cuenta

`users-service` guarda los datos personales. Al registrarse llama a `account-service`, que crea la cuenta con CVU, alias y saldo inicial en cero. El id que vuelve en el alta es el de esa cuenta.

`account-service` es el dueño del saldo, de los movimientos, del alias y de las tarjetas. El perfil lee el CVU y el alias desde ahí. Si el usuario cambia su email, `users-service` actualiza el mismo email en la cuenta. El ingreso y la transferencia bloquean la fila de la cuenta antes de modificar el saldo. La tarjeta se crea ya asociada a la cuenta con `POST /accounts/{id}/cards`.

## JWT en el gateway

El gateway valida el JWT antes de enrutar `/accounts/**`, `/cards/**` y `/users/**`, salvo `POST /users/register`. Login y logout siguen públicos. Un token vencido o ausente responde 403. Cada servicio además comprueba que la cuenta o el usuario pertenezcan al email del token.

## Logs

`auth-service` registra cada acceso de usuario que inicia sesión. `account-service` registra cada ingreso desde tarjeta y cada transferencia, con la cuenta, el destino y el monto. No se escriben contraseñas, CVV ni el secreto del JWT.

## Identidad

Hoy la identidad es JWT, emitido por `auth-service` y validado en el gateway y en cada servicio. Keycloak no está integrado. El punto de reemplazo es el filtro de autorización del gateway y los filtros de cada servicio: ahí se puede validar un token de Keycloak sin cambiar las rutas públicas ni el contrato de los endpoints.
