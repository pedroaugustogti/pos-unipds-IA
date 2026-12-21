@echo off
setlocal
call "%~dp0scripts\env-jdk25.cmd" || exit /b 1
mvn %*
endlocal