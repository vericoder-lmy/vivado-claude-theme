# Builds everything and packs dist\Vivado-Claude-theme.zip (the file for the Releases page)
#   powershell -ExecutionPolicy Bypass -File package.ps1 -Vivado <folder of Vivado 2022.1>
param([Parameter(Mandatory)][string]$Vivado)
$ErrorActionPreference = 'Stop'; $d = "$PSScriptRoot\dist"; $p = "$d\Vivado-Claude-theme"
if (Test-Path $p) { Remove-Item $p -Recurse -Force }; New-Item -ItemType Directory -Force $p | Out-Null
foreach ($f in 'src', 'launcher', 'skin.ini', 'install.ps1', 'uninstall.ps1', 'speed.ps1', 'build.ps1', '安装.bat', '卸载还原.bat', '修改说明与还原方法.md', 'LICENSE') { Copy-Item "$PSScriptRoot\$f" $p -Recurse -Force }
& "$p\build.ps1" -Vivado $Vivado
for ($i = 0; ; $i++) { try { Compress-Archive $p "$p.zip" -Force -ErrorAction Stop; break } catch { if ($i -ge 10) { throw }; Start-Sleep 1 } }  # a new jar can be locked for a moment by the virus scanner
Remove-Item $p -Recurse -Force; Get-FileHash "$p.zip" | Select-Object Hash, Path
