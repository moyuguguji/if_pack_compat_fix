# IF Pack Compat Fix (`if_pack_compat_fix`)

[中文](#中文简介) | [English](#english)

---

## 中文简介

适用于 **Minecraft 1.21.1 (NeoForge 21.1.267)** 的整合包兼容性修复模组。

### 主要功能
- **配方与标签错误修复**：修复兼容数据包加载过程中出现的配方（recipe）和标签（tag）加载报错。
- **EMI Loot 崩溃修复**：修复 **[EMI Loot](https://modrinth.com/mod/emi-loot)** 箱子战利品网络包解码崩溃问题。

### 构建方式
```powershell
.\gradlew.bat build
```

> 本地编译前请将 `emi_loot-0.7.10-1.21-neoforge.jar` 放入 `libs/` 目录。

### 许可证
MIT License

---

## English

A modpack compatibility fix mod for **Minecraft 1.21.1 (NeoForge 21.1.267)**.

### Key Features
- **Recipe & Tag Loading Fixes**: Fixes recipe and tag loading errors caused by compatibility packs.
- **EMI Loot Crash Fix**: Fixes chest loot packet decoding crashes in **[EMI Loot](https://modrinth.com/mod/emi-loot)**.

### Build & Run
```powershell
.\gradlew.bat build
```

> Place `emi_loot-0.7.10-1.21-neoforge.jar` in `libs/` before building locally.

### License
MIT License
