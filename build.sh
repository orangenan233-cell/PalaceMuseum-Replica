#!/bin/sh
# Rebuild dpm-replica.jar from src/ (JDK 17+, no Maven needed).
#   sh build.sh         compile + package
#   sh build.sh test    compile, package and run the 16 API tests
set -e
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/classes build/test-classes
javac --release 17 -encoding UTF-8 -sourcepath src -d build/classes src/com/iems5731/palace/App.java
jar --create --file dpm-replica.jar --main-class com.iems5731.palace.App -C build/classes .
echo "Built dpm-replica.jar"
if [ "$1" = "test" ]; then
  javac --release 17 -encoding UTF-8 -cp build/classes -sourcepath test -d build/test-classes test/com/iems5731/palace/ApiTest.java
  java -cp build/classes:build/test-classes com.iems5731.palace.ApiTest .
fi
