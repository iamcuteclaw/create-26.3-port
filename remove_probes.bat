@echo off
REM ============================================================
REM  Remove all temporary render probes (motor rotation debugging).
REM  ASCII-only: cmd.exe reads .bat in the OEM codepage (GBK on zh-CN).
REM
REM  What it does:
REM    1. delete the 4 probe mixin files
REM    2. delete the RenderProbe helper class
REM    3. remove their entries from create.mixins.json
REM    4. verify no leftovers
REM
REM  Usage: double-click, or run from the project root
REM ============================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

echo ============================================================
echo  Removing render probes
echo ============================================================

REM ---- 1. delete probe mixins ----
for %%F in (CreativeMotorProbeMixin KineticRendererProbeMixin CreateBufferProbeMixin KineticBufferProbeMixin) do (
  if exist "src\main\java\com\simibubi\create\foundation\mixin\%%F.java" (
    del /q "src\main\java\com\simibubi\create\foundation\mixin\%%F.java"
    echo   deleted mixin\%%F.java
  ) else (
    echo   skip mixin\%%F.java (not present)
  )
)

REM ---- 2. delete RenderProbe helper + its package ----
if exist "src\main\java\com\simibubi\create\foundation\debug\RenderProbe.java" (
  del /q "src\main\java\com\simibubi\create\foundation\debug\RenderProbe.java"
  echo   deleted debug\RenderProbe.java
) else (
  echo   skip debug\RenderProbe.java (not present)
)
if exist "src\main\java\com\simibubi\create\foundation\debug" (
  rmdir /s /q "src\main\java\com\simibubi\create\foundation\debug" 2>nul
)

REM ---- 3. clean create.mixins.json ----
python -c "import io,json;p='src/main/resources/create.mixins.json';d=json.load(io.open(p,encoding='utf-8'));bad=[x for x in ('CreativeMotorProbeMixin','KineticRendererProbeMixin','CreateBufferProbeMixin','KineticBufferProbeMixin')];d['mixins']=[m for m in d.get('mixins',[]) if m not in bad];d['client']=[m for m in d.get('client',[]) if m not in bad];io.open(p,'w',encoding='utf-8').write(json.dumps(d,indent=4,ensure_ascii=False)+chr(10))" 2>nul
if errorlevel 1 (
  echo   [WARN] could not rewrite create.mixins.json - remove the 4 entries by hand:
  echo          CreativeMotorProbeMixin, KineticRendererProbeMixin,
  echo          CreateBufferProbeMixin, KineticBufferProbeMixin
) else (
  echo   cleaned create.mixins.json
)

echo.
echo ============================================================
echo  Verification
echo ============================================================
echo  --- leftover files ---
if exist "src\main\java\com\simibubi\create\foundation\debug" (
  echo   [!] debug\ still exists
) else (
  echo   OK: no debug\ directory
)
findstr /S /N "RenderProbe ProbeMixin" "src\main\java\com\simibubi\create\foundation\mixin\*.java" >nul 2>&1
if errorlevel 1 (
  echo   OK: no mixin references RenderProbe
) else (
  echo   [!] some mixin still imports RenderProbe - delete those files too
)
findstr /C:"ProbeMixin" /C:"RenderProbe" "src\main\resources\create.mixins.json" >nul 2>&1
if errorlevel 1 (
  echo   OK: create.mixins.json has no probe entries
) else (
  echo   [!] create.mixins.json still lists probes
)

echo.
echo  --- registered mixins whose file is missing (would crash on start) ---
python -c "import json,io,os;d=json.load(io.open('src/main/resources/create.mixins.json',encoding='utf-8'));b='src/main/java/com/simibubi/create/foundation/mixin';m=[(s,n) for s in ('mixins','client') for n in d.get(s,[]) if not os.path.exists(os.path.join(b,n.replace('.',os.sep)+'.java'))];print(m if m else 'OK')"

echo.
echo  Now run: gradlew compileJava
echo ============================================================
pause