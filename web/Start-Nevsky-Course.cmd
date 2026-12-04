@echo off
setlocal
set "NEVSKY_WEB=%~dp0"
for %%I in ("%NEVSKY_WEB%..") do set "NEVSKY_ROOT=%%~fI"
set "NEVSKY_ASSETS=%NEVSKY_ROOT%\app\src\main\assets"
set "NEVSKY_ICON=%NEVSKY_ROOT%\app\src\main\res\drawable-nodpi\nevsky_course_mark.png"
set "NEVSKY_ROUTER=%NEVSKY_ROOT%\app\libs\brouter-1.7.10-ro.jar"
set "NEVSKY_JAVA="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "NEVSKY_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined NEVSKY_JAVA if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" set "NEVSKY_JAVA=%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe"
if not defined NEVSKY_JAVA for /d %%D in ("%USERPROFILE%\.jdks\*") do if exist "%%D\bin\javac.exe" set "NEVSKY_JAVA=%%D\bin\java.exe"
if not defined NEVSKY_JAVA for %%I in (javac.exe) do if not "%%~$PATH:I"=="" for %%J in ("%%~$PATH:I") do set "NEVSKY_JAVA=%%~dpJjava.exe"
if not defined NEVSKY_JAVA (
  echo Java JDK 17 or newer is required. Set JAVA_HOME to your JDK folder.
  pause
  exit /b 1
)
"%NEVSKY_JAVA%" -Dfile.encoding=UTF-8 -Xmx384m -cp "%NEVSKY_ROUTER%" "%NEVSKY_WEB%DesktopServer.java" "%NEVSKY_WEB%." "%NEVSKY_ASSETS%" "%NEVSKY_ICON%" %*
if errorlevel 1 pause
