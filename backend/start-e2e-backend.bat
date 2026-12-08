@echo off
set SPRING_PROFILES_ACTIVE=local
set SERVER_PORT=8081
set DB_HOST=localhost
set DB_PORT=5433
set DB_NAME=mecapro_e2e
set DB_USER=mecapro
set DB_PASSWORD=mecapro_local
set MECAPRO_DEMO_SEED_ENABLED=true
set MECAPRO_DEMO_SEED_PASSWORD=DemoTestSecret123!
cd /d "%~dp0"
call mvnw.cmd spring-boot:run
