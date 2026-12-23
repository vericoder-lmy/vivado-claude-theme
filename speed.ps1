# 布局布线用几个线程。  speed.ps1 -Threads 8 = 写入，speed.ps1 -Threads 0 = 删除（恢复 Vivado 默认）
# 只在你自己的设置文件 %APPDATA%\Xilinx\Vivado\Vivado_init.tcl 里增减下面这一段，别的内容不动。
param([int]$Threads = 8)
$ErrorActionPreference = 'Stop'
$f = "$env:APPDATA\Xilinx\Vivado\Vivado_init.tcl"; $a = '# >>> vivado-skin speed >>>'; $z = '# <<< vivado-skin speed <<<'
$utf = New-Object Text.UTF8Encoding $false; $old = if (Test-Path $f) { [IO.File]::ReadAllText($f, $utf) } else { '' }
$new = [regex]::Replace($old, '(\r?\n)?' + [regex]::Escape($a) + '[\s\S]*?' + [regex]::Escape($z) + '(\r?\n)?', '')
if ($Threads -gt 0) {
    $n = [Math]::Min($Threads, [Environment]::ProcessorCount)
    $new += "`n$a`ncatch {if {[get_param general.maxThreads] < $n} {set_param general.maxThreads $n}}`n$z`n"
}
if ($new -eq $old) { return }
if ($new.Trim()) { New-Item -ItemType Directory -Force (Split-Path $f) | Out-Null; [IO.File]::WriteAllText($f, $new, $utf) } else { Remove-Item $f }
Write-Host $(if ($Threads -gt 0) { "多线程: 已写入 $f" } else { "多线程: 已从 $f 删除，恢复 Vivado 默认" })
