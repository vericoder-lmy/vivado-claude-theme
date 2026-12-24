# Vivado Claude Theme

给 Vivado 2022.1 换上 Claude 风格的深色 / 浅色界面，加一段启动动画。**不改动 Vivado 的任何原文件**，随时可以一键还原。

A dark / light theme and an animated start screen for the Vivado 2022.1 GUI on Windows. No Vivado file is modified. [English](#english)

![启动动画](docs/splash.webp)

![框图设计，深色](docs/block-design.png)

| 启动页，深色 / 浅色 | 波形，默认橙色 |
|---|---|
| ![启动页](docs/start-page.png) | ![波形](docs/waveform.png) |

## 特点

- **三种配色当场切换**：Claude 深色、Claude 浅色、Vivado 原版，右键托盘图标即可，不用重启
- **没有白边**：窗口标题栏、边框和弹出的对话框一起变色
- **该黑的还是黑**：器件视图和波形保持黑底；波形默认橙色，红色的 X 保留
- **启动动画**：下方文字显示真实的启动进度
- **不拖慢**：在作者的电脑上，启动时间和界面重绘速度与原版没有明显差别
- **可还原**：只新增一个文件夹和两个快捷方式，双击 `卸载还原.bat` 全部删除

## 安装

需要：Windows 11，已经装好的 Vivado 2022.1（本仓库**不包含** Vivado，也不包含它的任何文件）。

1. 在 [Releases](../../releases/latest) 下载 `Vivado-Claude-theme.zip` 并解压
2. 双击 `安装.bat`。它会自动查找 Vivado；找不到时会让你输入路径
3. 用桌面上新增的 **Vivado 2022.1 (Claude)** 启动

原来的 Vivado 图标不受影响，打开仍是原版外观。

安装时会问要不要把布局布线从默认的 2 个线程改成 8 个，**直接回车就是不改**。作者用 xc7z020、约 8.7 万个单元的工程实测，布局加布线 2 线程 261 秒、8 线程 257 秒，几乎没有区别；更大的设计可以自己试。选 `y` 时只在你的 `Vivado_init.tcl` 里加一段带标记的 `general.maxThreads` 设置，卸载时会删除。

## 卸载

关掉 Vivado，双击 `<Vivado>\vivado-skin\卸载还原.bat`。手工还原的步骤和全部改动清单见[修改说明与还原方法](修改说明与还原方法.md)。

## 原理

Vivado 的界面是 Java Swing。启动器按原版快捷方式的方法启动 Vivado，再用 Java 官方的 Attach 接口加载一个 jar；它在内存里给 Java 运行库的 12 处画图方法加上"先换颜色"，然后所有控件自然就是新配色。不碰 Vivado 自己的代码，也不参与综合、布线和仿真。标题栏用 Windows 的 DWM 接口上色。

任何一步失败，Vivado 都会以原版外观继续运行。

## 自己编译

不需要另装开发环境，用的是 Vivado 自带的 Java 11 和 Windows 自带的 .NET Framework 4：

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1 -Vivado D:\Xilinx\Vivado\2022.1
```

颜色在 `src\vskin\Tone.java`，动画在 `launcher\Splash.cs`。

## 已知限制

- 只在 Vivado 2022.1 + Windows 11 上测试过
- 直接双击 `.xpr` 打开的是原版外观，请把工程拖到新图标上
- 常用窗口、报告和向导都逐个看过配色；IP 种类太多，参数窗口只看了 ZYNQ PS、Clocking Wizard、FIFO Generator、ILA。接上板子抓数据时的 ILA 界面也还没看过。发现问题欢迎提 Issue 并附截图
- 启动器没有数字签名，Windows 可能提示"未知发布者"；不放心可以自己编译

## English

- Three looks, switched live from the tray icon: Claude dark, Claude light, original
- Title bars, borders and dialogs follow the theme; device view and waveforms stay dark
- Install: download the zip from [Releases](../../releases/latest), run `安装.bat` (install), start Vivado with the new desktop icon. Uninstall: `卸载还原.bat` in `<Vivado>\vivado-skin`
- How it works: a small launcher starts Vivado normally and attaches a Java agent that recolours 12 drawing methods of the Java runtime, in memory only
- Tested only with Vivado 2022.1 on Windows 11. Vivado itself is not included

## 声明

非官方项目，与 AMD / Xilinx、Anthropic 没有关系，也没有得到它们的认可。Vivado、Xilinx 是 AMD 的商标，Claude 是 Anthropic 的商标。向 AMD 反馈问题前，请先用原版图标确认问题仍然存在。

[MIT](LICENSE)
