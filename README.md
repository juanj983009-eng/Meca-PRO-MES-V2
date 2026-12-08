# Meca-PRO MES V2

Aplicación de ejecución de manufactura para el seguimiento de recursos, órdenes de trabajo y operaciones de planta. Integra organización, planificación, ejecución, calidad, inventario, seguridad y mantenimiento en una interfaz web.

## Tecnologías

- **Frontend:** React, TypeScript, Vite y Recharts.
- **Backend:** Java 21, Spring Boot, Spring Security y Spring Data JPA.
- **Datos:** PostgreSQL y migraciones versionadas con Flyway.
- **Pruebas:** Vitest, Playwright, JUnit y Testcontainers.

## Estructura

```text
backend/      API, dominio, migraciones y pruebas Java
frontend/     Interfaz web, pruebas y configuración de Vite
assets/       Imágenes de ejemplo para equipos de protección
docs/         Documentación técnica
```

## Ejecución local

Requisitos: Java 21, Node.js 24, npm y Docker con Compose. Los siguientes ejemplos usan PowerShell. La configuración propuesta es únicamente para desarrollo local.

1. Copia `.env.example` a `.env`, revisa los valores locales y arranca PostgreSQL:

   ```powershell
   Copy-Item .env.example .env
   docker compose up -d postgres
   docker compose ps
   ```

2. En otra terminal, inicia la API:

   ```powershell
   cd backend
   $env:SPRING_PROFILES_ACTIVE = 'local'
   $env:SERVER_PORT = '8081'
   .\mvnw.cmd spring-boot:run
   ```

   El perfil local usa los valores predeterminados de `application-local.yml`; configura `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD` si son distintos. Para generar datos de ejemplo en una base de desarrollo vacía, establece además `MECAPRO_DEMO_SEED_ENABLED=true` y una contraseña propia en `MECAPRO_DEMO_SEED_PASSWORD` antes de iniciar la API. No utilices datos ni contraseñas de prueba en producción.

3. En una tercera terminal, inicia la interfaz:

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

Abre la URL local que muestra Vite. El proxy de desarrollo dirige `/api` y `/actuator` a `http://localhost:8081` por defecto. La generación de datos de ejemplo es opcional y requiere configurar su contraseña explícitamente.

## Comprobaciones

```powershell
cd frontend
npm run build
npm test -- --run
```

```powershell
cd backend
.\mvnw.cmd verify
```

Las pruebas de integración del backend utilizan Testcontainers y requieren Docker operativo. Los flujos de extremo a extremo requieren servicios y datos de prueba configurados; consulta `frontend/playwright.config.ts` y los archivos de `frontend/e2e/`.

Consulta [la arquitectura](docs/arquitectura.md) para más detalles. Este repositorio contiene el código de la aplicación completa; la base de datos y las credenciales locales no forman parte del repositorio.
