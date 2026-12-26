@echo off
setlocal
set APP_HOME=%~dp0
if exist "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" (
    java -jar "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" %*
) else (
    where gradle >nul 2>nul
    if %ERRORLEVEL%==0 (
        gradle %*
    ) else (
        echo ERROR: gradle-wrapper.jar is missing and system gradle was not found.
        exit /b 1
    )
)
