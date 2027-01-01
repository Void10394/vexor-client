param([string]$R, [string]$Name)
# Compiles patch\src into a fresh folder and builds out\$Name. patchjar.py redirects the GL calls.
$ErrorActionPreference = 'Stop'
# Beim Auto-Update liegen kurz zwei Jars im Ordner. Fabric nimmt die hoehere Version, darum muss die Build-Nummer darin stehen.
$number = (Select-String "$R\patch\res\vexor-build.properties" -Pattern '^build=(\d+)').Matches[0].Groups[1].Value
if (-not ([IO.File]::ReadAllText("$R\patch\res\fabric.mod.json").Contains('"version": "1.0.' + $number + '+'))) { throw "fabric.mod.json: version muss mit 1.0.$number+ beginnen" }
$cp = (Get-Content "$R\cp-game.txt" -Raw).Trim()
$nested = (Get-ChildItem "$R\in\nested" -Filter *.jar | ForEach-Object { $_.FullName }) -join ';'
$base = "$R\out\Fps-extra-26.3.jar"
$classes = "$R\patch\classes-vk"
if (Test-Path $classes) { Remove-Item $classes -Recurse -Force -Confirm:$false }
New-Item -ItemType Directory -Force $classes | Out-Null

Get-ChildItem "$R\patch\src" -Recurse -Filter *.java | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' } | Set-Content -Encoding ascii "$R\patch\files-vk.txt"
"-cp `"$("$base;$cp;$nested".Replace('\', '/'))`"" | Set-Content -Encoding ascii "$R\patch\args-vk.txt"
$ErrorActionPreference = 'Continue'
& javac "@$R\patch\args-vk.txt" -d $classes --release 25 -proc:none -nowarn -encoding UTF-8 -Xmaxerrs 100 "@$R\patch\files-vk.txt" 2>&1 | ForEach-Object { "$_" }
if ($LASTEXITCODE -ne 0) { "FEHLER: javac $LASTEXITCODE"; exit 1 }

& python -I "$PSScriptRoot\patchjar.py" $base $classes "$R\out\$Name" "$R\patch\res"
if ($LASTEXITCODE -ne 0) { "FEHLER: patchjar $LASTEXITCODE"; exit 1 }
"--- Klassen, die noch direkt GL aufrufen (erlaubt: VexorGl3, MixinGlDevice, VGl)"
& python -I "$PSScriptRoot\scangl.py" "$R\out\$Name" | Select-String -NotMatch '^class ' | ForEach-Object { ($_.Line -split '<- ')[1] -split ', ' } | Sort-Object -Unique
Get-Item "$R\out\$Name" | Select-Object Name, Length | Format-Table -AutoSize | Out-String
