@echo off
rem Rebuild dpm-replica.jar from src\ (JDK 17+).   build.bat        compile + package
rem                                              build.bat test   also run API + SQLite tests
cd /d "%~dp0"
if exist build rmdir /s /q build
mkdir build\classes build\test-classes
if not exist lib\sqlite-jdbc-3.45.3.0.jar goto :missingjdbc
javac --release 17 -encoding UTF-8 -cp "lib\*" -sourcepath src -d build\classes src\com\iems5731\palace\App.java || goto :fail
jar --create --file dpm-replica.jar --manifest MANIFEST.MF -C build\classes . || goto :fail
echo Built dpm-replica.jar
if /i "%~1"=="test" (
  javac --release 17 -encoding UTF-8 -cp "build\classes;lib\*" -sourcepath test -d build\test-classes test\com\iems5731\palace\ApiTest.java test\com\iems5731\palace\DatabaseTest.java || goto :fail
  java -cp "build\classes;build\test-classes;lib\*" com.iems5731.palace.ApiTest . || goto :fail
  java -cp "build\classes;build\test-classes;lib\*" com.iems5731.palace.DatabaseTest . || goto :fail
)
pause
exit /b 0
:missingjdbc
echo Missing lib\sqlite-jdbc-3.45.3.0.jar
goto :fail
:fail
echo Build failed.
pause
exit /b 1
