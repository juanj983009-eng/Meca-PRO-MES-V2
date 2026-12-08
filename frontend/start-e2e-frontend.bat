@echo off
set CI=true
cd /d "%~dp0"
call npx.cmd vite --port 5173 --strictPort --host 127.0.0.1
