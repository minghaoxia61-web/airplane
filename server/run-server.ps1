$ErrorActionPreference = "Stop"
$OutputEncoding = [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$classes = Join-Path $root "build\classes"
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = Get-ChildItem -Path (Join-Path $root "src") -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName
& javac --add-modules jdk.httpserver -encoding UTF-8 -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Set-Location $root
& java "-Dfile.encoding=UTF-8" --add-modules jdk.httpserver -cp $classes edu.hitsz.server.GameServer @args