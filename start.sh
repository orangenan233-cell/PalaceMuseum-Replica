#!/bin/sh
# Linux / macOS terminal:  sh start.sh   (add --port 9000 to choose a port)
cd "$(dirname "$0")"
command -v java >/dev/null 2>&1 || { echo "Java was not found. Install JDK 17 or newer: https://adoptium.net/temurin/releases/"; exit 1; }
exec java -jar dpm-replica.jar --open "$@"
