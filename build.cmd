@echo off
setlocal
echo === Building all plugins ===
where java >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Java was not found on PATH. Install JDK 25 and try again.
  exit /b 1
)
where mvn >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Apache Maven was not found on PATH. Install Maven 3.9+ and try again.
  exit /b 1
)
call mvn -B clean package
if errorlevel 1 (
  echo.
  echo [FAILED] Build failed. See the Maven output above.
  exit /b 1
)
echo.
echo [OK] Built these plugin jars (copy the ones you want into your server's plugins folder):
dir /b /s createcraft\target\CreateCraft-*.jar simplehomes\target\SimpleHomes-*.jar schematicannon\target\Schematicannon-*.jar nuke\target\Nuke-*.jar
endlocal
