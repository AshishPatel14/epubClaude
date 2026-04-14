#!/bin/bash
JAR="target/universal-ebook-conversion-suite-1.0.0.jar"

if [ ! -f "$JAR" ]; then
    echo "[ERROR] JAR not found. Run: mvn clean package -DskipTests"
    exit 1
fi

echo "Starting Universal eBook Conversion Suite..."
java \
  -Xmx4g \
  -Xms256m \
  -XX:+UseG1GC \
  -Dawt.useSystemAAFontSettings=on \
  -Dswing.aatext=true \
  -jar "$JAR"
