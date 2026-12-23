# Builds Vivado-Claude.exe and vivado-skin.jar from the sources in this folder (src, launcher).
# Needs nothing but Vivado itself (its own Java compiler) and Windows (.NET Framework 4 compiler).
#   powershell -ExecutionPolicy Bypass -File build.ps1 [-Vivado <folder>] [-Out <folder>]
param([string]$Vivado, [string]$Out)
$ErrorActionPreference = 'Stop'
if (-not $Vivado) { $Vivado = Split-Path $PSScriptRoot; if (-not (Test-Path "$Vivado\bin\vivado.bat")) { throw 'Vivado not found, please use: build.ps1 -Vivado <folder of Vivado 2022.1>' } }
if (-not $Out) { $Out = $PSScriptRoot }
$java = (Get-ChildItem "$Vivado\tps\win64" -Directory -Filter 'jre11*' | Select-Object -First 1).FullName + '\bin'
$tmp = Join-Path $env:TEMP ('vskin_' + $PID); New-Item -ItemType Directory -Force "$tmp\cls", $Out | Out-Null
try {
    # 1. the part that runs inside Vivado
    $files = Get-ChildItem "$PSScriptRoot\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
    $x = 'java.base/jdk.internal.org.objectweb.asm', 'java.desktop/sun.font', 'java.desktop/sun.java2d', 'java.desktop/sun.awt.image' | ForEach-Object { '--add-exports'; "$_=ALL-UNNAMED" }
    & "$java\javac.exe" '-J-Duser.language=en' -encoding UTF-8 -nowarn '-XDignore.symbol.file' @x -d "$tmp\cls" @files; if ($LASTEXITCODE) { throw 'javac' }
    [IO.File]::WriteAllText("$tmp\m.txt", "Agent-Class: vskin.Agent`nCan-Retransform-Classes: true`nCan-Redefine-Classes: true`nMain-Class: vskin.Attach`n")
    & "$java\jar.exe" cfm "$Out\vivado-skin.jar" "$tmp\m.txt" -C "$tmp\cls" .; if ($LASTEXITCODE) { throw 'jar' }
    # 2. the launcher with the start animation
    $net = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319"
    & "$net\csc.exe" /nologo /optimize /platform:x64 /target:winexe /codepage:65001 /nowarn:618 "/lib:$net,$net\WPF" "/win32icon:$PSScriptRoot\launcher\icon.ico" "/out:$Out\Vivado-Claude.exe" /r:PresentationCore.dll /r:PresentationFramework.dll /r:WindowsBase.dll /r:System.Xaml.dll /r:System.Windows.Forms.dll /r:System.Drawing.dll "$PSScriptRoot\launcher\Launcher.cs" "$PSScriptRoot\launcher\Splash.cs"
    if ($LASTEXITCODE) { throw 'csc' }
    Get-Item "$Out\vivado-skin.jar", "$Out\Vivado-Claude.exe" | Select-Object Name, Length
} finally { Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue }
