# Arquitectura

Meca-PRO MES V2 está organizado como una interfaz React que consume una API REST Spring Boot, respaldada por PostgreSQL. El backend agrupa el dominio en módulos y utiliza migraciones Flyway para mantener la estructura de datos versionada.

## Componentes

- **Interfaz:** `frontend/src` contiene las pantallas, clientes de API y componentes de cada área funcional. Vite sirve la aplicación durante el desarrollo y actúa como proxy hacia la API.
- **API y dominio:** `backend/src/main/java/com/mecapro/mes` contiene controladores, servicios y persistencia para organización, recursos, producción, ejecución, calidad, almacén, seguridad y mantenimiento.
- **Base de datos:** `backend/src/main/resources/db/migration` contiene las migraciones. `docker-compose.yml` inicia PostgreSQL para el desarrollo local con un volumen persistente.
- **Autenticación:** Spring Security gestiona las sesiones, permisos y alcances; el cliente utiliza cookies de sesión y protección CSRF para las operaciones que modifican datos.

## Configuración

Los perfiles y las opciones de base de datos se encuentran en `backend/src/main/resources/application*.yml`. La configuración del proxy de desarrollo está en `frontend/vite.config.ts`. Las variables sensibles deben suministrarse a través del entorno y no deben incorporarse al control de versiones.

## Pruebas

El frontend incluye pruebas de componentes y clientes de API con Vitest, además de escenarios Playwright en `frontend/e2e`. El backend incluye pruebas unitarias y de integración; las pruebas que usan Testcontainers necesitan Docker.
