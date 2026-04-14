@echo off
set JAR=target\universal-ebook-conversion-suite-1.0.0.jar

if not exist "%JAR%" (
    echo [ERROR] JAR not found. Run build.bat first.
    exit /b 1
)

echo Starting Universal eBook Conversion Suite...
java ^
  -Xmx4g ^
  -Xms256m ^
  -XX:+UseG1GC ^
  -Dawt.useSystemAAFontSettings=on ^
  -Dswing.aatext=true ^
  -jar "%JAR%"
