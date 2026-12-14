@echo off
setlocal DisableDelayedExpansion
if not exist "%~dp0Mars4_5.jar" goto missing_host
if not exist "%~dp0MARS-Pro.jar" goto missing_extension
if not exist "%~dp0lib\mars-pro-reader.jar" goto missing_extension
set "PRO_JAVA=java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "PRO_JAVA=%JAVA_HOME%\bin\java.exe"
"%PRO_JAVA%" -jar "%~dp0MARS-Pro.jar"
if errorlevel 1 goto launch_error
exit /b 0
:missing_host
echo Place your original Mars4_5.jar in the same folder as this launcher.
goto failed
:missing_extension
echo Extract the entire MARS Pro ZIP first, including the lib folder.
goto failed
:launch_error
echo MARS Pro could not start. Check that desktop Java 8 or newer is installed.
:failed
pause
exit /b 1
