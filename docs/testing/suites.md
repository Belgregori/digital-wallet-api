# Suites

Clasificación de los casos de [manual.md](manual.md). Cada caso manual tiene fecha, resultado y evidencia en la tabla de abajo. El detalle está en [planilla-pasada-2026-12-01.log](planilla-pasada-2026-12-01.log).

## Resultado de los casos manuales

Misma lista que [manual.md](manual.md): SMK-01 a SMK-17 y REG-01 a REG-24. Los casos de los sprints 1, 2 y 3 se mantienen con su resultado anterior. Fecha, resultado y evidencia van en cada fila.

| Id | Suite | Caso | Fecha | Resultado | Evidencia |
|---|---|---|---|---|---|
| SMK-01 | Smoke | Registro 201, sin contraseña, con CVU y alias | 2026-12-01 | Aprobado | Log: 201, sin `password`, CVU de 22 dígitos, alias de tres palabras, balance 0 |
| SMK-02 | Smoke | Login 200 con token | 2026-12-01 | Aprobado | Log: 200 y token |
| SMK-03 | Smoke | Logout 200 | 2026-12-01 | Aprobado | Log: 200 `Sesión cerrada` |
| SMK-04 | Smoke | Swagger en 8081, 8082 y 8083 | 2026-12-01 | Aprobado | Log: HTML 200 en los tres puertos. Users publica registro y perfil, auth login y logout, account saldo, movimientos, alias y tarjetas |
| SMK-05 | Smoke | Saldo de la cuenta con token | 2026-12-01 | Aprobado | Log: 200, balance 0, CVU de 22 y alias de tres palabras |
| SMK-06 | Smoke | Movimientos con límite 5 | 2026-12-01 | Aprobado | Log: 200 y arreglo vacío |
| SMK-07 | Smoke | Perfil con CVU y alias, sin contraseña | 2026-12-01 | Aprobado | Log: 200 con datos personales, `cvu` y `alias`. Sin `password` |
| SMK-08 | Smoke | Alta, asociación, listado, detalle y baja de tarjeta | 2026-12-01 | Aprobado | Log: 201, 201, 200, 200 y 200 `Tarjeta eliminada`. Sin CVV |
| REG-01 | Regresión | 401 genérico en login | 2026-12-01 | Aprobado | Log: usuario inexistente y contraseña distinta, ambos 401 `Email o contraseña incorrectos` |
| REG-02 | Regresión | Email de login inválido | 2026-12-01 | Aprobado | Log: 400, el mensaje nombra `email` |
| REG-03 | Regresión | Registro inválido y contraseña corta | 2026-12-01 | Aprobado | Log: 400 en el cuerpo incompleto y 400 en `password` `corta` |
| REG-04 | Regresión | Token vencido no cierra sesión | 2026-12-01 | Aprobado | Log: dos logout seguidos, ambos 401 `El token está vencido` |
| REG-05 | Regresión | Token ausente o alterado | 2026-12-01 | Aprobado | Log: 400 `El token es obligatorio` y 401 `El token no es válido` |
| REG-06 | Regresión | El interno no devuelve credenciales | 2026-12-01 | Aprobado | Log: sin clave 401. Con clave, `GET /internal/users` 404 y sin credenciales. El gateway no enruta `/internal` |
| REG-07 | Regresión | Tres CVU y alias distintos | 2026-12-01 | Aprobado | Log: tres altas 201, tres CVU y tres alias distintos |
| REG-08 | Regresión | Error 500 sin filtrar secretos | 2026-12-01 | Aprobado | Log: con users detenido, 500. El cuerpo no trae la clave de MySQL ni el secreto JWT. Al volver, 201 |
| REG-09 | Regresión | La columna `password` es BCrypt | 2026-12-01 | Aprobado | Log: prefijo bcrypt, 60 caracteres, no contiene la contraseña enviada |
| REG-10 | Regresión | Cuenta sin token o con token vencido | 2026-12-01 | Aprobado | Log: 403 en ambos |
| REG-11 | Regresión | Cuenta de otro usuario | 2026-12-01 | Aprobado | Log: 403 `No tenés permiso para ver esta cuenta` |
| REG-12 | Regresión | Id no numérico | 2026-12-01 | Aprobado | Log: `GET /accounts/abc` y `GET /users/abc` 400 |
| REG-13 | Regresión | Edición de perfil y alias | 2026-12-01 | Aprobado | Log: PATCH parcial 201, JSON mal formado 400, alias 200, alias repetido 409, alias de más de 255 400 |
| REG-14 | Regresión | Tarjeta en otra cuenta, repetida, vencida o inexistente | 2026-12-01 | Aprobado | Log: 409 en otra cuenta, 200 `{}` si no existe, 404 al borrar una que no está, 409 al repetirla, 400 si está vencida |
| REG-15 | Regresión | Error 500 con account-service caído | 2026-12-01 | Aprobado | Log: 500 `Error interno del servidor`, sin secretos |
| REG-16 | Regresión | Tarjeta con datos inválidos | 2026-12-01 | Aprobado | Log: CVV corto, número corto y `13/30` responden 400 con mensaje |
| REG-17 | Regresión | Cuenta, movimientos o usuario inexistentes | 2026-12-01 | Aprobado | Log: 404 en los tres |
| REG-18 | Regresión | Token usado después del logout | 2026-12-01 | Aprobado | Log: 403 en la cuenta, el usuario y el cambio de alias |
| SMK-09 | Smoke | Actividad de la más reciente a la más antigua | 2026-12-01 | Aprobado | `SprintThreeSmokeTest.activityListsTheDepositFirst` y EXP-04-01 |
| SMK-10 | Smoke | Detalle de una transferencia | 2026-12-01 | Aprobado | `SprintThreeSmokeTest.transferenceDetailMatchesTheDeposit` |
| SMK-11 | Smoke | Ingreso desde una tarjeta asociada | 2026-12-01 | Aprobado | `SprintThreeSmokeTest.depositFromTheCard` y `balanceIncludesTheDeposit`. El saldo sumó el monto |
| REG-19 | Regresión | Ingreso con monto inválido o tarjeta no asociada | 2026-12-01 | Aprobado | EXP-04-02, EXP-04-03 y EXP-04-04: 400 y el saldo no se mueve |
| REG-20 | Regresión | Transferencia inexistente, id inválido o sin token | 2026-12-01 | Aprobado | `SprintThreeSmokeTest`: 404, 400 y 403 |
| SMK-12 | Smoke | Verificación de correo antes del primer login | 2026-12-08 | Aprobado | `UserServiceTest.verifyCredentialsBlocksAnUnverifiedEmail` y `verifyEmailMarksTheAccountAndRejectsAWrongCode`. `AuthControllerTest.loginReturns403WhenTheEmailIsNotVerified` |
| SMK-13 | Smoke | Recuperación y restablecimiento de contraseña | 2026-12-08 | Aprobado | `UserServiceTest.forgotPasswordSendsTheFrontendLinkAndUnknownEmailIs404` y `resetPasswordStoresBcryptAndInvalidatesTheToken` |
| SMK-14 | Smoke | Filtros de actividad por período, tipo y monto | 2026-12-08 | Aprobado | `AccountServiceTest.listActivityFiltersByTypePeriodAndAmount` y `ActivityCriteriaTest.amountBracketsDoNotOverlap` |
| REG-21 | Regresión | Código, token o email de recuperación inválidos | 2026-12-08 | Aprobado | `AuthControllerTest.forgotPasswordReturns404WhenTheEmailDoesNotExist` y `resetPasswordReturns400WhenTheTokenIsInvalid` |
| REG-22 | Regresión | Filtro de actividad mal formado | 2026-12-08 | Aprobado | `AccountServiceTest.listActivityRejectsAnUnknownPeriod` y `ActivityCriteriaTest.rejectsPeriodTogetherWithDatesAndAnUnknownRange` |
| SMK-15 | Smoke | Transferencia a un alias | 2026-12-16 | Aprobado | `SprintFourSmokeTest.transferToAnAliasReturns201`. El ingreso y la transferencia responden 201 |
| SMK-16 | Smoke | Últimos destinatarios | 2026-12-11 | Aprobado | `SprintFourSmokeTest.lastRecipientsIncludeTheDestination` |
| REG-23 | Regresión | Destino inexistente | 2026-12-11 | Aprobado | `SprintFourSmokeTest.unknownDestinationIsBadRequest` y `AccountServiceTest.transferRejectsAnUnknownDestination` |
| REG-24 | Regresión | Fondos insuficientes | 2026-12-11 | Aprobado | `SprintFourSmokeTest.insufficientFundsAreGone`: 410 `Fondos insuficientes` |
| SMK-17 | Smoke | Comprobante PDF con los datos del detalle | 2026-12-11 | Aprobado | `SprintFourSmokeTest.receiptPdfMatchesTheTransferDetail` y `ReceiptPdfTest.writesAPdfWithTheSameFieldsAsTheDetail` |

## Evidencia automática

Corrida del 2026-11-19 con `mvn test`. Resultado: 0 fallos.

`users-service`: 16 tests.

- `UserServiceTest`: 4
- `AccountIdentifierGeneratorTest`: 3
- `UserControllerTest`: 6
- `InternalCredentialControllerTest`: 3

`auth-service`: 17 tests.

- `AuthServiceTest`: 8
- `JwtServiceTest`: 2
- `AuthControllerTest`: 6
- `FeignUserDirectoryTest`: 1

`account-service` tiene `AccountServiceTest`, `AccountControllerTest`, `CardServiceTest` y `AccountIdentifierGeneratorTest`. `eureka-server` y `api-gateway` no tienen tests de negocio.

El 2026-12-01 la suite de smoke pasó contra el gateway (17 pruebas, 0 fallos) y los 26 casos manuales quedaron aprobados en la tabla de arriba. Ninguna fila está vacía.
