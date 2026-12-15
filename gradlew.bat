@echo off
setlocal
set APP_HOME=%~dp0
set JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if not exist "%JAR%" (
  echo ERROR: Official %JAR% is missing.
  echo Run scripts\bootstrap-wrapper.sh with official Gradle 8.7 SHA-256 checksums first.
  exit /b 1
)
java -classpath "%JAR%" org.gradle.wrapper.GradleWrapperMain %*
endlocal
