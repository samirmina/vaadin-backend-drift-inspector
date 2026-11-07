@echo off

REM Maven Wrapper Startup Script

setlocal

@rem ##########################################################################
@rem
@rem  Maven Wrapper
@rem
@rem ##########################################################################

@rem Set MAVEN_OPTS if not already set
if "%MAVEN_OPTS%"=="" set MAVEN_OPTS=-Xmx1024m

@rem Resolve the directory of this script
set "WRAPPER_DIR=%~dp0"

@rem Resolve the jar file
set "WRAPPER_JAR=%WRAPPER_DIR%.mvn\wrapper\maven-wrapper.jar"

@rem Check if the jar exists
if not exist "%WRAPPER_JAR%" (
    echo ERROR: Maven wrapper jar not found at %WRAPPER_JAR% >&2
    exit /b 1
)

@rem Execute Maven
java %MAVEN_OPTS% -classpath "%WRAPPER_JAR%" org.apache.maven.wrapper.MavenWrapperMain %*
