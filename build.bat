@echo off
echo =========================================
echo  Universal eBook Conversion Suite Build
echo =========================================

:: Check Java version
java -version 2>&1 | findstr /i "22\|23\|24" >nul
if errorlevel 1 (
    echo [ERROR] Java 22+ is required
    exit /b 1
)

echo [INFO] Building project...
call mvn clean package -DskipTests

if errorlevel 1 (
    echo [ERROR] Build failed
    exit /b 1
)

echo.
echo [SUCCESS] Build complete!
echo   JAR: target\universal-ebook-conversion-suite-1.0.0.jar
echo.
echo To run:
echo   java -Xmx4g -jar target\universal-ebook-conversion-suite-1.0.0.jar
