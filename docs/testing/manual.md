# Testing manual

Casos para ejecutar contra el gateway `http://localhost:8080`, con Eureka y los servicios en marcha. Las variables `DB_PASSWORD`, `JWT_SECRET` e `INTERNAL_API_KEY` tienen que estar definidas, con el mismo valor en users, auth y account.

Los ids de smoke y regresión se agrupan en [suites.md](suites.md).

## Smoke

### SMK-01 Registro

1. `POST /users/register` con nombre, apellido, email nuevo, DNI de 8 dígitos, teléfono de 10 dígitos y contraseña de 8 a 72 caracteres.
2. Esperado: 201, sin campo `password`. `account.cvu` tiene 22 dígitos. `account.alias` son tres palabras de `palabras.txt` separadas por un punto. `account.balance` es 0.

### SMK-02 Login

1. `POST /auth/login` con el email y la contraseña del usuario de SMK-01.
2. Esperado: 200 y un `token` no vacío.

### SMK-03 Logout

1. `POST /user/logout` con `Authorization: Bearer <token de SMK-02>`.
2. Esperado: 200 y `{ "message": "Sesión cerrada" }`.

### SMK-04 Swagger

1. Abrir `/swagger-ui/index.html` en los puertos 8081, 8082 y 8083.
2. Esperado: 200. Users muestra el registro y el perfil. Auth muestra login y logout. Account muestra saldo, movimientos, alias y tarjetas.

## Regresión

### REG-01 Credenciales incorrectas

1. `POST /auth/login` con un email que no existe y una contraseña de al menos 8 caracteres.
2. Repetir con un email registrado y una contraseña distinta.
3. Esperado en ambos: 401 y mensaje `Email o contraseña incorrectos`. El texto no dice cuál de los dos falló.

### REG-02 Email de login inválido

1. `POST /auth/login` con `email` en `no-es-email` y contraseña de 8 caracteres.
2. Esperado: 400. El mensaje nombra el campo `email`.

### REG-03 Datos de registro inválidos

1. `POST /users/register` con nombre vacío, DNI de 2 dígitos, teléfono vacío y contraseña vacía.
2. Esperado: 400.
3. Repetir con todos los campos válidos salvo la contraseña `corta`.
4. Esperado: 400 y el mensaje indica que `password` no cumple la longitud.

### REG-04 Token vencido

1. Emitir un JWT con el mismo `JWT_SECRET` y expiración en el pasado, o esperar a que venza uno de prueba con `JWT_EXPIRATION_MS` corto.
2. `POST /user/logout` con ese token.
3. Esperado: 401 y mensaje `El token está vencido`. Un segundo logout del mismo token sigue en 401. No queda aceptado como sesión cerrada.

### REG-05 Token ausente o alterado

1. `POST /user/logout` sin header `Authorization`.
2. Esperado: 400, `El token es obligatorio`.
3. Repetir con `Authorization: Bearer` seguido de un token válido al que se le agrega un carácter.
4. Esperado: 401, `El token no es válido`.

### REG-06 Endpoint interno

1. `GET http://localhost:8081/internal/users?email=alguien@example.com`.
2. Esperado: no devuelve credenciales. Sin la ruta pública, la respuesta es 401 si falta la clave interna, o 404 si la ruta ya no existe.
3. `POST http://localhost:8081/internal/credentials/verify` sin `X-Internal-Token`.
4. Esperado: 401 `No autorizado`, aunque el email y la contraseña sean correctos.
5. `POST http://localhost:8080/internal/credentials/verify`.
6. Esperado: el gateway no enruta esa ruta.

### REG-07 Formato de CVU y alias

1. Registrar tres usuarios distintos.
2. Esperado: cada CVU coincide con `^[0-9]{22}$`. Cada alias coincide con `^[a-z]+(\.[a-z]+){2}$`. No se repite CVU ni alias entre las tres respuestas.

### REG-08 Error 500

1. Con users detenido, o con `DB_PASSWORD` incorrecta de forma que el servicio no esté disponible, `POST http://localhost:8080/users/register` con un cuerpo válido.
2. Esperado: el gateway responde 500 (o 503 si no hay instancia en Eureka). El cuerpo no incluye la clave de MySQL ni el hash de la contraseña.
3. Cuando users está sano, el mismo request de un email nuevo responde 201. Este caso documenta la falla de infraestructura, no un error de validación.

### REG-09 Contraseña almacenada

1. Después de SMK-01, consultar la columna `password` del usuario en `digital_wallet_users`.
2. Esperado: el valor empieza con `$2a$` y no contiene la contraseña enviada.

## Sprint 2

El token sale de SMK-02. Los id salen de la respuesta del registro: `id` del usuario y `account.id` de la cuenta.

### SMK-05 Saldo

1. `GET /accounts/{accountId}` con `Authorization: Bearer <token>`.
2. Esperado: 200. `balance` es el dinero disponible. `cvu` tiene 22 dígitos y `alias` tiene tres palabras.

### SMK-06 Movimientos

1. `GET /accounts/{accountId}/transactions`.
2. Esperado: 200 y un arreglo. Con datos, el primero es el más reciente. `?limit=5` devuelve como máximo cinco.

### SMK-07 Perfil

1. `GET /users/{userId}` con el token del dueño.
2. Esperado: 200, con nombre, apellido, DNI, email, teléfono, `cvu` y `alias`. No aparece `password`.

### SMK-08 Tarjeta

1. `POST /accounts/{accountId}/cards` con número de 16 dígitos, titular, vencimiento `MM/yy`, CVV y `type` `DEBIT` o `CREDIT`.
2. `GET /cards/accounts/{accountId}/cards` y `GET /cards/accounts/{accountId}/cards/{cardId}`.
3. `DELETE /cards/accounts/{accountId}/cards/{cardId}`.
4. Esperado: 201 al crear la tarjeta ya asociada a la cuenta, 200 en el listado y el detalle, 200 al borrar con `Tarjeta eliminada`. La respuesta no incluye el CVV. `POST /cards` ya no existe.

### REG-10 Sin token o token vencido

1. `GET /accounts/{accountId}` sin `Authorization`, y otra vez con un JWT vencido.
2. Esperado: 403 en ambos.

### REG-11 Cuenta de otro usuario

1. Con el token de un usuario, `GET /accounts/{id}` de una cuenta que no es suya.
2. Esperado: 403.

### REG-12 Id inválido

1. `GET /accounts/abc` y `GET /users/abc` con un token vigente.
2. Esperado: 400.

### REG-13 Edición de perfil y alias

1. `PATCH /users/{userId}` con nombre, apellido y teléfono. Se puede mandar solo uno de esos campos, o también DNI, email o contraseña.
2. `PATCH /accounts/{accountId}` con `{ "alias": "rio.mar.sol" }`.
3. Esperado: 201 en el usuario y 200 en el alias. Un JSON mal formado responde 400 con mensaje. Un alias de más de 255 caracteres responde 400. Un alias ya usado responde 409.

### REG-14 Tarjeta en otra cuenta

1. Crear una tarjeta en la cuenta A con `POST /accounts/{cuentaA}/cards`.
2. Con el dueño de la cuenta B, repetir el mismo número en `POST /accounts/{cuentaB}/cards`.
3. Esperado: 409.
4. `GET /cards/accounts/{cuentaA}/cards/999999` responde 200 con `{}`.
5. Borrar una tarjeta que no está en la cuenta responde 404.
6. Repetir el mismo número en la misma cuenta responde 409.
7. Una tarjeta con vencimiento anterior al mes actual responde 400. El CVV se valida y no se guarda.

### REG-15 Error 500 en cuenta

1. Con `account-service` detenido, `GET /accounts/{accountId}` con un token vigente.
2. Esperado: 500 o 503, sin la clave de MySQL ni el secreto JWT en el cuerpo.

### REG-16 Datos inválidos de tarjeta

1. `POST /accounts/{accountId}/cards` con CVV de dos dígitos, número corto y vencimiento `13/30`.
2. Esperado: 400 con un mensaje, en cada caso.

### REG-17 Recursos inexistentes

1. Con un token vigente, `GET /accounts/999999`, `GET /accounts/999999/transactions` y `GET /users/999999`.
2. Esperado: 404 en los tres.

### REG-18 Token después del logout

1. `POST /user/logout` con un token vigente.
2. Con ese mismo token, `GET /accounts/{accountId}`, `GET /users/{userId}` y `PATCH /accounts/{accountId}`.
3. Esperado: 403 en las tres lecturas y en el cambio de alias.

### SMK-09 Actividad

1. `GET /accounts/{accountId}/activity` con el token del dueño, después de al menos un ingreso.
2. Esperado: 200 y un arreglo. El primer elemento es el movimiento más reciente.

### SMK-10 Detalle de una transferencia

1. `GET /accounts/{accountId}/activity/transferences/{id}` con un id devuelto por la actividad.
2. Esperado: 200, con monto, fecha, descripción, tipo e id de tarjeta.

### SMK-11 Ingreso desde una tarjeta

1. `GET /cards` para tomar una tarjeta ya asociada a la cuenta.
2. `POST /accounts/{accountId}/transferences` con `amount`, `cardId` y un detalle.
3. Esperado: 201, tipo `INGRESO`, y el saldo de la cuenta suma ese monto.

### REG-19 Ingreso inválido

1. Repetir el ingreso con monto 0 o negativo.
2. Repetirlo con una tarjeta que no está asociada a la cuenta.
3. Esperado: 400 con mensaje, y el saldo no cambia.

### REG-20 Transferencia inexistente

1. `GET /accounts/{accountId}/activity/transferences/999999` con un token vigente.
2. Esperado: 404 "La transferencia no existe".
3. `GET /accounts/abc/activity` responde 400. Sin token, la actividad responde 403.

### SMK-12 Verificación de correo

1. `POST /users/register`.
2. Sin verificar, `POST /auth/login`.
3. `POST /auth/verify-email` con el email y el código de 6 dígitos.
4. Esperado: el login previo responde 403 "Tenés que verificar tu correo antes de iniciar sesión". La verificación responde 200 y el login siguiente responde 200.

### SMK-13 Recuperación de contraseña

1. `POST /auth/forgot-password` con el email registrado.
2. `POST /auth/reset-password` con el token, `newPassword` y el mismo `confirmPassword`.
3. Esperado: 200 en los dos. El login con la contraseña nueva responde 200.

### SMK-14 Filtros de actividad

1. `GET /accounts/{accountId}/activity?period=today&type=INGRESO&amountRange=0_1000`.
2. El mismo filtro en `GET /accounts/{accountId}/transactions`.
3. Esperado: 200 y solo movimientos de hoy, de tipo ingreso, entre $0 y $1000 inclusive.

### REG-21 Código o token inválido

1. `POST /auth/verify-email` con un código distinto.
2. `POST /auth/reset-password` con `newPassword` y `confirmPassword` distintos, y otra vez con un token vencido.
3. `POST /auth/forgot-password` con un email que no existe.
4. Esperado: 400 "El código es incorrecto o está vencido", 400 "Las contraseñas no coinciden" o "El token no es válido o está vencido", y 404 "El email no está registrado".

### REG-22 Filtro mal formado

1. `GET /accounts/{accountId}/activity?period=semana`.
2. `GET /accounts/{accountId}/transactions?amountRange=1_2`.
3. `GET /accounts/{accountId}/activity?from=2026-12-08&period=today`.
4. Esperado: 400 en los tres.

### SMK-15 Transferencia a un alias

1. Con saldo en la cuenta origen, `POST /accounts/{accountId}/transferences/{alias}` con `amount`.
2. El ingreso desde tarjeta sigue en `POST /accounts/{accountId}/transferences` y responde 201.
3. Esperado: la transferencia responde 200, tipo `SALIENTE`, y el alias de destino coincide.

### SMK-16 Últimos destinatarios

1. `GET /accounts/{accountId}/transferences` con el token del dueño, después de una transferencia.
2. Esperado: 200 y hasta cinco destinatarios distintos. El más reciente aparece primero.

### REG-23 Destino inexistente

1. `POST /accounts/{accountId}/transferences/no.existe.aca` con un monto válido.
2. Esperado: 400. El saldo no cambia.

### REG-24 Fondos insuficientes

1. `POST /accounts/{accountId}/transferences/{alias}` con un monto mayor al saldo.
2. Esperado: 410 y mensaje `Fondos insuficientes`. El saldo no cambia.

### SMK-17 Comprobante PDF

1. `GET /accounts/{accountId}/activity/transferences/{id}` y anotar id, monto, detalle, tipo y destino.
2. `GET /accounts/{accountId}/activity/transferences/{id}/receipt`.
3. Esperado: 200, `Content-Type: application/pdf`, el archivo empieza con `%PDF` y repite esos mismos datos.
