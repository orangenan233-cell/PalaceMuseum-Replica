@echo off
rem Rebuild dpm-replica.jar from src\ (JDK 17+).   build.bat        compile + package
rem                                              build.bat test   also run the 16 API tests
cd /d "%~dp0"
if exist build rmdir /s /q build
mkdir build\classes build\test-classes
javac --release 17 -encoding UTF-8 -sourcepath src -d build\classes src\com\iems5731\palace\App.java || goto :fail
jar --create --file dpm-replica.jar --main-class com.iems5731.palace.App -C build\classes . || goto :fail
echo Built dpm-replica.jar
if /i "%~1"=="test" (
  javac --release 17 -encoding UTF-8 -cp build\classes -sourcepath test -d build\test-classes test\com\iems5731\palace\ApiTest.java || goto :fail
  java -cp "build\classes;build\test-classes" com.iems5731.palace.ApiTest .
)
pause
exit /b 0
:fail
echo Build failed.
pause
exit /b 1
