# QA Sign Off

Fecha: 2026-12-11. Alcance: sprints 1, 2, 3 y 4 sobre el gateway `http://localhost:8080`.

## Métricas

1. Casos de prueba ejecutados: 41 casos de la planilla (SMK-01 a SMK-17 y REG-01 a REG-24). Los de transferencia, destinatarios, comprobante PDF, 400 y 410 se ejecutaron el 2026-12-11. Los anteriores conservan su resultado.
2. Casos de prueba pasados: 41. Ninguno quedó vacío ni fallido en la planilla.
3. Defectos reportados: 5. Defectos resueltos: 5. Defectos abiertos: 0. Los cinco están en EXP-01 (H1 a H5): contraseña en texto plano, JWT vencido, credenciales en `/internal/users`, mensaje de login que distinguía el error, y secretos escritos en los YAML.
4. Casos de prueba automatizados: 123. Son 89 tests de unidad en `users-service`, `auth-service` y `account-service`, más 34 de `smoke-tests` (17 de la suite base, 11 del sprint 3 y 6 del sprint 4). El comprobante PDF pasó en `SprintFourSmokeTest`.

## Evidencia

- Planilla: [suites.md](suites.md)
- Casos: [manual.md](manual.md)
- Exploratorio del sprint 4: EXP-05 en [exploratorio.md](exploratorio.md)
