@echo off
set "JAVA_HOME=C:\Program Files\BellSoft\LibericaJDK-25"
if not exist "%JAVA_HOME%\bin\java.exe" set "JAVA_HOME=C:\BEES\tools\openjdk-25.0.2\jdk-25.0.2"
if not exist "%JAVA_HOME%\bin\java.exe" (
  echo JAVA_HOME invalido — ajuste scripts\env-jdk25.cmd
  exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT"