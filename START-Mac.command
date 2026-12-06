#!/bin/sh
# Double-click on macOS: starts the site and opens it in the browser.
# (First time: if macOS blocks it, right-click the file -> Open -> Open.)
cd "$(dirname "$0")"
JAVA=java
if [ -x /usr/libexec/java_home ] && JH=$(/usr/libexec/java_home -v 17+ 2>/dev/null); then JAVA="$JH/bin/java"; fi
if ! "$JAVA" -version >/dev/null 2>&1; then
  echo "Java was not found. Install JDK 17 or newer: https://adoptium.net/temurin/releases/"
  open "https://adoptium.net/temurin/releases/" 2>/dev/null
  printf "Press Enter to close..."; read _; exit 1
fi
if [ ! -f dpm-replica.jar ]; then
  echo "dpm-replica.jar not found; building it from source..."
  sh build.sh || { printf "Build failed. Press Enter to close..."; read _; exit 1; }
fi
"$JAVA" -jar dpm-replica.jar --open
