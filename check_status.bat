@echo off
setlocal
cd /d "%~dp0"

REM NOTE: keep this file ASCII-only. cmd.exe reads .bat in the OEM codepage
REM (GBK on zh-CN), so any UTF-8 Chinese text turns into mojibake and breaks
REM parsing. Chinese labels were removed on purpose.

echo ============================================================
echo  Create 26.3 - status check
echo ============================================================

echo.
echo [1] Files deleted by a crashed datagen
git status --porcelain src/generated/resources/data/ | findstr /B /C:" D" > tmp_del.txt
if exist tmp_del.txt (
  for %%A in (tmp_del.txt) do if %%~zA GTR 0 (
    type tmp_del.txt
    echo     [!] Fix with: git checkout -- src/generated/resources/data/
  )
)
if not exist tmp_del.txt echo     [OK] none

echo.
echo [2] loot_table containing minecraft:air
findstr /S /C:"minecraft:air" src\generated\resources\data\create\loot_table\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] none) else (echo     [!] found - must be noDrop)

echo.
echo [3] worldgen configured_feature legacy format
findstr /S /C:"config" src\generated\resources\data\create\worldgen\configured_feature\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] no config wrapper) else (echo     [!] config wrapper present)
findstr /S /C:"Name" /C:"Properties" src\generated\resources\data\create\worldgen\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] no Name/Properties) else (echo     [!] Name/Properties present)

echo.
echo [4] recipe / advancement legacy format
findstr /S /C:"\"item\":" src\generated\resources\data\create\recipe\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] recipe ingredients are plain strings) else (echo     [!] {"item":...} present)
findstr /S /C:"\"condition\":" src\generated\resources\data\create\advancement\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] no legacy condition key) else (echo     [!] "condition" present)
findstr /S /C:"\"recipe\":" src\generated\resources\data\create\advancement\*.json >nul 2>&1
if errorlevel 1 (echo     [OK] advancement uses recipes (plural)) else (echo     [!] singular recipe present)

echo.
echo [5] Orphan worldgen JSON (1.21.1 leftovers - mc26.3 registers via bootstrap)
if exist "src\generated\resources\data\create\worldgen\placed_feature\*.json" (
  echo     [!] placed_feature JSON exists - should be code-registered only
) else (
  echo     [OK] no placed_feature JSON
)
if exist "src\generated\resources\data\create\neoforge\biome_modifier\*.json" (
  echo     [!] biome_modifier JSON exists - should be code-registered only
) else (
  echo     [OK] no biome_modifier JSON
)

echo.
echo [6] Errors in latest.log
if exist "run\logs\latest.log" (
  findstr /C:"Unbound values" /C:"Failed to parse" run\logs\latest.log > tmp_err.txt
  if exist tmp_err.txt (
    for %%A in (tmp_err.txt) do if %%~zA GTR 0 (
      echo     [!] recent errors:
      type tmp_err.txt
    )
  )
  if not exist tmp_err.txt echo     [OK] none
) else (
  echo     [?] no latest.log - run the game once first
)

del tmp_del.txt tmp_err.txt 2>nul
echo.
echo ------------------------------------------------------------
echo  datagen tasks:
echo    runServerData = recipes / loot / tags
echo    runClientData = models / atlases / blockstates
echo  after running, re-check step 1
echo ============================================================
pause