# Vivado Claude 主题 - 安装。只新增一个文件夹和两个快捷方式，不改动 Vivado 的任何原文件。
#   双击 安装.bat；或者:  install.ps1 -Vivado D:\Xilinx\Vivado\2022.1 [-Speed 0]
param([string]$Vivado, [string]$Speed = 'ask', [switch]$Quiet)
$ErrorActionPreference = 'Stop'
$name = 'Vivado 2022.1 (Claude)'

function Find-Vivado {
    $c = @()
    if ($env:XILINX_VIVADO) { $c += $env:XILINX_VIVADO }
    $sh = New-Object -ComObject WScript.Shell    # 1. 原版快捷方式里写着安装位置
    foreach ($d in "$env:PUBLIC\Desktop", [Environment]::GetFolderPath('Desktop'), "$env:ProgramData\Microsoft\Windows\Start Menu\Programs", "$env:APPDATA\Microsoft\Windows\Start Menu\Programs") {
        Get-ChildItem $d -Recurse -Filter 'Vivado*2022.1*.lnk' -ErrorAction SilentlyContinue | ForEach-Object { $s = $sh.CreateShortcut($_.FullName); if (($s.TargetPath + ' ' + $s.Arguments) -match '([A-Za-z]:[^"|]*?Vivado[\\/]2022\.1)[\\/]bin') { $c += $Matches[1] } }
    }
    foreach ($v in [IO.DriveInfo]::GetDrives()) { if ($v.DriveType -eq 'Fixed' -and $v.IsReady) { $r = $v.RootDirectory.FullName; $c += "$($r)Xilinx\Vivado\2022.1"; Get-ChildItem $r -Directory -ErrorAction SilentlyContinue | ForEach-Object { $c += "$($_.FullName)\Xilinx\Vivado\2022.1", "$($_.FullName)\Vivado\2022.1" } } }  # 2. 常见位置
    foreach ($x in $c) { $x = $x -replace '/', '\'; if (Test-Path "$x\bin\vivado.bat") { return (Get-Item $x).FullName } }
}

if (-not $Vivado) { $Vivado = Find-Vivado }
if (-not $Vivado) { Write-Host '没有自动找到 Vivado 2022.1。'; $Vivado = (Read-Host '请输入 Vivado 2022.1 的文件夹（里面有 bin\vivado.bat）').Trim('"', ' ') }
if (-not (Test-Path "$Vivado\bin\vivado.bat")) { throw "这里没有 Vivado: $Vivado" }
if (-not (Get-ChildItem "$Vivado\tps\win64" -Directory -Filter 'jre11*' -ErrorAction SilentlyContinue)) { throw '这个 Vivado 版本没有自带 Java 11，本主题只在 2022.1 上测试过，没有安装。' }
$to = Join-Path $Vivado 'vivado-skin'; Write-Host "Vivado:   $Vivado"; Write-Host "安装到:   $to"
if (Get-Process Vivado-Claude -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$to\*" }) { throw '用 Claude 图标启动的 Vivado 还开着，请先保存并关闭它，再安装。' }

# 文件夹没有写权限时，以管理员身份重新运行
try { New-Item -ItemType Directory -Force $to | Out-Null; [IO.File]::WriteAllText("$to\test.tmp", ''); Remove-Item "$to\test.tmp" }
catch { if ($Quiet) { throw }; Write-Host '需要管理员权限，请在弹出的窗口里确认。'; Start-Process powershell -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -Vivado `"$Vivado`" -Speed $Speed"; exit }

$keep = if (Test-Path "$to\skin.ini") { [IO.File]::ReadAllText("$to\skin.ini") }
$files = @()
if ($PSScriptRoot -ne $to) {
    foreach ($f in 'Vivado-Claude.exe', 'vivado-skin.jar', 'skin.ini', 'install.ps1', 'uninstall.ps1', 'speed.ps1', 'build.ps1', '安装.bat', '卸载还原.bat', '修改说明与还原方法.md', 'LICENSE', 'src', 'launcher') { Copy-Item "$PSScriptRoot\$f" $to -Recurse -Force }
    Get-ChildItem $to -Recurse -File | Unblock-File
}
if ($keep) { [IO.File]::WriteAllText("$to\skin.ini", $keep, (New-Object Text.UTF8Encoding $true)) }  # 保留你的设置

$sh = New-Object -ComObject WScript.Shell
foreach ($d in [Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('Programs')) {
    $s = $sh.CreateShortcut("$d\$name.lnk"); $s.TargetPath = "$to\Vivado-Claude.exe"; $s.WorkingDirectory = $to; $s.IconLocation = "$to\Vivado-Claude.exe,0"; $s.Description = 'Vivado 2022.1，Claude 配色 + 启动动画'; $s.Save(); $files += "$d\$name.lnk"
}

# 可选: 布局布线用更多线程（写在你自己的 Vivado_init.tcl 里，带标记，卸载时删除）
if ($Speed -eq 'ask' -and -not $Quiet) { $Speed = if ((Read-Host '布局布线线程数: Vivado 默认 2 个，要改成 8 个吗？作者实测几乎没有区别，直接回车 = 不改 (y/N)') -match '^[yY]') { '8' } else { '0' } }
if ($Speed -ne 'ask') { & "$PSScriptRoot\speed.ps1" -Threads ([int]$Speed) }  # 0 = 不改；以前写入过的会删掉

[IO.File]::WriteAllText("$to\installed.txt", ((@("安装时间 $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')", "文件夹 $to") + ($files | ForEach-Object { "快捷方式 $_" }) + "日志 %LOCALAPPDATA%\vivado-skin") -join "`r`n"), (New-Object Text.UTF8Encoding $true))
Write-Host ''; Write-Host "安装完成。桌面上的「$name」就是带主题的 Vivado；原来的 Vivado 图标不受影响。"
