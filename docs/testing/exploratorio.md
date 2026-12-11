# Testing exploratorio

Las sesiones exploratorias no reemplazan los casos de [manual.md](manual.md). Sirven para encontrar huecos que esos casos todavía no nombran. Cada sesión deja objetivo, escenarios y hallazgos.

## Sesión EXP-01 — Seguridad del Sprint 1

- Fecha: 2026-11-19
- Objetivo: ver si el login, el JWT y el acceso a users filtran datos o aceptan credenciales débiles.
- Charter: recorrer registro, login, logout y el puerto directo de users sin seguir un caso escrito.
- Duración prevista: 45 minutos.

Escenarios explorados:

- Registrar un usuario y leer la fila que queda en MySQL.
- Iniciar sesión con email inexistente y, por separado, con contraseña incorrecta.
- Reusar un JWT después de su vencimiento en logout y en una petición autenticada.
- Llamar a users en el puerto 8081, fuera del gateway, a las rutas internas.
- Buscar la clave de MySQL y el secreto JWT dentro de `application.yml`.

Hallazgos:

| Id | Hallazgo | Estado |
|---|---|---|
| EXP-01-H1 | La contraseña se guardaba en texto plano y el login la comparaba por igualdad. | Corregido. El alta guarda BCrypt y la verificación usa `PasswordEncoder.matches`. |
| EXP-01-H2 | Un JWT vencido se trataba como firma válida y podía cerrar sesión. | Corregido. Vencido responde 401 y no entra en la blacklist. |
| EXP-01-H3 | `GET /internal/users` devolvía email y contraseña en el puerto 8081. | Corregido. Esa ruta ya no existe. La verificación es `POST /internal/credentials/verify`, exige `X-Internal-Token` y no devuelve la clave. |
| EXP-01-H4 | Login respondía "El usuario no existe" o "La contraseña es incorrecta". | Corregido. Ambos casos responden 401 con "Email o contraseña incorrectos". |
| EXP-01-H5 | `DB_PASSWORD` y `jwt.secret` estaban escritos en los YAML. | Corregido. Salen de variables de entorno. |

## Sesión EXP-02 — Límites de datos y arranque

- Fecha: 2026-12-01. Ejecutada contra el gateway en el puerto 8080.
- Objetivo: encontrar combinaciones de datos que el alta acepta y no deberían persistirse, y ver qué pasa si falta una variable de entorno.
- Charter: 30 minutos sobre `POST /users/register` y el arranque de users y auth.

Escenarios a recorrer:

- Nombre de un carácter, teléfono con letras, contraseña de 7 y de 73 caracteres, email sin dominio.
- CVU y alias de varias altas seguidas: longitud, caracteres y repetición.
- Arrancar users sin `DB_PASSWORD` y auth sin `JWT_SECRET` o sin `INTERNAL_API_KEY`.
- Pedir `/internal/credentials/verify` por el puerto 8080 y por el 8081 sin header.

Los hallazgos de esta sesión se anotan en esta tabla y, si se confirman, pasan a un caso `REG-nn`.

| Id | Escenario | Resultado | ¿Pasa a regresión? |
|---|---|---|---|
| EXP-02-01 | Nombre de un carácter, teléfono con letras, contraseña corta, email sin dominio y DNI de un dígito | 400 con un mensaje por campo | Ya está en REG-03 |
| EXP-02-02 | Login de un email que no existe | 401 con "Email o contraseña incorrectos" | Ya está en REG-01 |
| EXP-02-03 | `/internal/users` ya no existe | 404 | Ya está en REG-06 |

El arranque sin `DB_PASSWORD`, `JWT_SECRET` o `INTERNAL_API_KEY` no se volvió a correr en esta pasada: los servicios ya estaban arriba con esas variables.

## Sesión EXP-03 — Correcciones del sprint

- Fecha: 2026-12-01.
- Objetivo: confirmar el PATCH parcial, el tope del alias, las tarjetas vencidas o repetidas y el token después del logout.
- Charter: una pasada sobre `PATCH /users/{id}`, `PATCH /accounts/{id}` y `POST /accounts/{id}/cards`.

| Id | Escenario | Resultado | ¿Pasa a regresión? |
|---|---|---|---|
| EXP-03-01 | JSON mal formado al editar el usuario | 400 con "El cuerpo de la petición es inválido" | REG-13 |
| EXP-03-02 | Alias de más de 255 caracteres | 400 antes de llegar a la base | REG-13 |
| EXP-03-03 | Tarjeta vencida y la misma tarjeta dos veces | 400 y 409 | REG-14 y REG-16 |
| EXP-03-04 | Tarjeta que no existe | 200 con `{}` | REG-14 |
| EXP-03-05 | Cuenta, movimientos y usuario que no existen | 404 | REG-17 |
| EXP-03-06 | El mismo token después del logout | 403 en cuenta, usuario y alias | REG-18 |

La evidencia está en [ejecucion-2026-12-01.log](ejecucion-2026-12-01.log).

## Sesión EXP-04 — Actividad e ingreso del sprint 3

- Fecha: 2026-12-01.
- Objetivo: ver si el historial sale de la más reciente a la más antigua y si el ingreso desde una tarjeta mueve el saldo solo cuando corresponde.
- Organización: una cuenta A con una tarjeta de crédito, una cuenta B de otro usuario, y los endpoints nuevos detrás del gateway.
- Charter: 25 minutos sobre `GET /accounts/{id}/activity`, `GET /accounts/{id}/activity/transferences/{id}` y `POST /accounts/{id}/transferences`. La historia pedía un GET para el ingreso, pero la respuesta esperada es 201 y el cuerpo trae monto y tarjeta, así que el alta quedó como POST.

| Id | Escenario | Resultado | ¿Pasa a regresión? |
|---|---|---|---|
| EXP-04-01 | Dos ingresos de 10 y 20 desde la misma tarjeta | El segundo queda primero en la actividad. El saldo pasa a 30.00 | SMK-09 y SMK-11 |
| EXP-04-02 | Ingresar con una tarjeta que todavía no está asociada | 400 "La tarjeta no está asociada a esta cuenta" y el saldo no cambia | REG-19 |
| EXP-04-03 | La cuenta B intenta usar la tarjeta de A | 400 con el mismo mensaje | REG-19 |
| EXP-04-04 | Monto negativo | 400 "El monto debe ser mayor a cero" | REG-19 |
| EXP-04-05 | El usuario B lee la actividad de A | 403 | REG-11 |
| EXP-04-06 | Detalle de una transferencia que no está en la cuenta | 404 "La transferencia no existe" | REG-20 |

## Sesión EXP-05 — Transferencias del sprint 4

- Fecha: 2026-12-11.
- Objetivo: comprobar que el saldo sale de una cuenta y entra en otra solo cuando el destino existe y alcanza el dinero.
- Organización: dos usuarios registrados por el gateway, un ingreso previo con `POST /accounts/{id}/transferences` (el alta del sprint 3, respuesta 201) y después la transferencia por alias.
- Charter: 20 minutos sobre `GET /accounts/{id}/transferences` y `POST /accounts/{id}/transferences/{destino}`.

| Id | Escenario | Resultado | ¿Pasa a regresión? |
|---|---|---|---|
| EXP-05-01 | Transferir 30 a un alias existente, con saldo de 80 | 200, tipo `SALIENTE`, el alias de destino coincide | SMK-15 |
| EXP-05-02 | Pedir los últimos destinatarios | 200, un solo destino, el alias recién usado | SMK-16 |
| EXP-05-03 | Alias que no existe | 400 y el saldo no se mueve | REG-23 |
| EXP-05-04 | Monto mayor al saldo | 410 `Fondos insuficientes` | REG-24 |
| EXP-05-05 | El ingreso desde tarjeta sigue en el POST sin destino | 201, tipo `INGRESO` | SMK-11 |
| EXP-05-06 | Descargar el comprobante de esa transferencia | PDF, y el detalle, el monto, el alias y el texto `Alquiler` coinciden | SMK-17 |
