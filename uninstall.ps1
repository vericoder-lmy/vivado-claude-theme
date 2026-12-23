# Vivado Claude 主题 - 卸载还原。删掉安装时新增的东西，Vivado 本来就没有被改过。
param([string]$Dir = $PSScriptRoot, [switch]$Quiet)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path "$Dir\installed.txt")) { Write-Host "这里没有安装记录 (installed.txt): $Dir，没有删除任何东西。"; return }
if (Get-Process Vivado-Claude -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$Dir\*" }) { Write-Host '用 Claude 图标启动的 Vivado 还开着，请先保存并关闭它，再卸载。'; return }
if (-not $Quiet -and (Read-Host "删除 $Dir 和两个快捷方式？(y/N)") -notmatch '^[yY]') { Write-Host '已取消。'; return }

# 没有写权限时，以管理员身份重新运行
try { [IO.File]::WriteAllText("$Dir\test.tmp", ''); Remove-Item "$Dir\test.tmp" }
catch { if ($Quiet) { throw }; Start-Process powershell -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -Dir `"$Dir`" -Quiet"; return }

& "$Dir\speed.ps1" -Threads 0
foreach ($l in [IO.File]::ReadAllLines("$Dir\installed.txt")) { if ($l -match '^快捷方式 (.+\.lnk)$' -and (Test-Path $Matches[1])) { Remove-Item $Matches[1] } }
if (Test-Path "$env:LOCALAPPDATA\vivado-skin") { Remove-Item "$env:LOCALAPPDATA\vivado-skin" -Recurse -Force }
Set-Location $env:TEMP
# 只删安装时放进去的东西；你自己放进这个文件夹的文件会留下
foreach ($f in 'src', 'launcher', 'Vivado-Claude.exe', 'vivado-skin.jar', 'skin.ini', 'build.ps1', 'install.ps1', 'speed.ps1', '安装.bat', '修改说明与还原方法.md', 'LICENSE', 'installed.txt', 'uninstall.ps1') { if (Test-Path "$Dir\$f") { Remove-Item "$Dir\$f" -Recurse -Force } }
Write-Host '已还原。原来的 Vivado 图标照常使用。'
# 最后删除正在运行的 .bat 和空文件夹
Start-Process cmd.exe -WindowStyle Hidden -ArgumentList "/d /c ping -n 3 127.0.0.1 >nul & del `"$Dir\卸载还原.bat`" & rd `"$Dir`""
