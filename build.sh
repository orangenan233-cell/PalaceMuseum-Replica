#!/bin/sh
# Rebuild dpm-replica.jar from src/ (JDK 17+, no Maven needed).
#   sh build.sh         compile + package
#   sh build.sh test    compile, package and run 16 API tests plus SQLite integration tests
set -e
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/classes build/test-classes
test -f lib/sqlite-jdbc-3.45.3.0.jar || { echo "Missing lib/sqlite-jdbc-3.45.3.0.jar"; exit 1; }
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src -d build/classes src/com/iems5731/palace/App.java
jar --create --file dpm-replica.jar --manifest MANIFEST.MF -C build/classes .
echo "Built dpm-replica.jar"
if [ "$1" = "test" ]; then
  javac --release 17 -encoding UTF-8 -cp "build/classes:lib/*" -sourcepath test -d build/test-classes test/com/iems5731/palace/ApiTest.java test/com/iems5731/palace/DatabaseTest.java
  java -cp "build/classes:build/test-classes:lib/*" com.iems5731.palace.ApiTest .
  java -cp "build/classes:build/test-classes:lib/*" com.iems5731.palace.DatabaseTest .
fi
