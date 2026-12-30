@echo off
rem Cree les donnees de test des ecoles (primaire, college, lycee) dans la base LOCALE de cet ordinateur, jamais ailleurs.
setlocal EnableExtensions
chcp 65001 >nul

rem Ces reglages pourraient envoyer psql vers un autre serveur que celui de cet ordinateur.
set "PGHOST="
set "PGHOSTADDR="
set "PGSERVICE="
set "PGOPTIONS="
set "PGCLIENTENCODING=UTF8"

set "PSQL="
for /d %%D in ("%ProgramFiles%\PostgreSQL\*") do if exist "%%~D\bin\psql.exe" set "PSQL=%%~D\bin\psql.exe"
if not defined PSQL for %%P in (psql.exe) do set "PSQL=%%~$PATH:P"
if not defined PSQL (
    echo psql est introuvable. Ouvrez plutot ecoles.sql dans pgAdmin, sur votre base locale.
    goto fin
)

set "BASE=gestion_scolaire"
set "PORT=5432"
echo Trois ecoles de demonstration : elles seront creees, ou remises a neuf, dans la base locale.
echo.
set /p "BASE=Nom de la base [%BASE%] : "
set /p "PORT=Port [%PORT%] : "
echo.
echo Mot de passe de l'utilisateur postgres de cet ordinateur :
"%PSQL%" -X -q -v ON_ERROR_STOP=1 -h localhost -p "%PORT%" -U postgres -d "%BASE%" -f "%~dp0ecoles.sql" -f "%~dp0notes-lycee.sql"
if errorlevel 1 (
    echo.
    echo Rien n'a ete cree. Lisez le message ci-dessus.
    goto fin
)
echo.
echo Comptes : direction, etudes, secretaire, surveillant, econome, enseignant, parent, eleve
echo suivis de .primaire, .college ou .lycee (exemple : direction.lycee). Pas de compte eleve au primaire.
echo Mot de passe : Password123!

:fin
echo.
pause
