# Numismatic Overhaul (NeoForge 1.21.1 Custom Build)

[中文](#中文简介) | [English](#english)

---

## 中文简介

适用于 **Minecraft 1.21.1 (NeoForge)** 的泰拉瑞亚风格货币系统模组，基于 [NotSosig69/Numismatic-Overhaul-Neoforged](https://github.com/NotSosig69/Numismatic-Overhaul-Neoforged) 进行本地定制与兼容性调整（本仓库为独立仓库，非 Fork）。

### 主要改动（相对上游）
- 移除商店方块（Shop / Inexhaustible Shop）与存钱罐（Piggy Bank）相关方块、界面、网络包与资源。
- 调整村民交易映射、钱袋与提示框渲染，并新增 `VillagerTradingPlusTradeOfferManagerMixin` 兼容支持。
- 更新 `build.gradle`、`neoforge.mods.toml`、`numismaticoverhaul.mixins.json` 等构建与配置项。

### 原作者与致谢
- 原版 Fabric 作者：glisco、Pois1x、Noaaan
- Forge 移植：Nyfaria、TallestRed
- NeoForge 1.21.1 移植：Sosig ([Numismatic-Overhaul-Neoforged](https://github.com/NotSosig69/Numismatic-Overhaul-Neoforged))

### 构建方式
```powershell
.\gradlew.bat build
```

### 许可证
MIT License（保留上游原协议）

---

## English

A Terraria-style currency system mod for **Minecraft 1.21.1 (NeoForge)**. This standalone repository is a customized build based on [NotSosig69/Numismatic-Overhaul-Neoforged](https://github.com/NotSosig69/Numismatic-Overhaul-Neoforged) (not a GitHub fork).

### Local Modifications (vs. Upstream)
- Removed Shop / Inexhaustible Shop and Piggy Bank blocks, screens, packets, and related assets/data.
- Adjusted villager trade remapping, money bag, and currency tooltip handling, and added `VillagerTradingPlusTradeOfferManagerMixin` compatibility.
- Updated `build.gradle`, `neoforge.mods.toml`, and `numismaticoverhaul.mixins.json`.

### Credits
- Original Fabric authors: glisco, Pois1x, Noaaan
- Forge ports: Nyfaria, TallestRed
- NeoForge 1.21.1 port: Sosig ([Numismatic-Overhaul-Neoforged](https://github.com/NotSosig69/Numismatic-Overhaul-Neoforged))

### Build & Run
```powershell
.\gradlew.bat build
```

### License
MIT License (retained from upstream)
