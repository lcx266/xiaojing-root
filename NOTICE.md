# NOTICE

本仓库中的原创部分以 AGPL-3.0 许可发布，详见根目录 `LICENSE`。第三方组件的许可证以各自原文件为准。

## 上游与第三方

1. **mlc727/CVE-2026-99490** — <https://github.com/mlc727/CVE-2026-99490>
   - 许可证：AGPL-3.0
   - 本仓库 `third_party/cve-2026-99490-mlc727/` 保存其源码与文档（不含 `.git`）；应用侧脚本与 profile 的 vivo 适配依据来自该项目。

2. **Aoki-Shinshi/CVE-2026-99490（现 GitHub 重定向至 AwesomeHyper/CVE-2026-99490）** — <https://github.com/Aoki-Shinshi/CVE-2026-99490>
   - 许可证：MPL-2.0（Copyright (C) 2026 Aoki-Shinshi）
   - `third_party/cve-2026-99490-mlc727/third_party/cve-2026-99490-harness/` 是该项目的 clean-room harness。
   - 本地修改：为 PD2463 修正了 4 处 GATELEAK 常量（`data = kobj - 0x68 - 0xe00`、`phle = data + 0x108`、`nhle = 0xffffffc0821ec4e8`、`vr = 0xffffffc0822f37a8`）；并将 `Cargo.toml` 的二进制入口路径从 `src/main.rs` 改为 `main.rs` 以匹配上游仓库实际平铺文件结构。修改记录见相应 `MODIFICATIONS.md` 与本说明。
   - MPL-2.0 仅适用于该 harness 目录及其文件；其条款要求保留版权与许可证声明，修改文件需说明修改。

3. **KernelSU** — <https://github.com/tiann/KernelSU>（GPL-3.0）
4. **SukiSU Ultra / SukiSU Nova** — <https://github.com/SukiSU-Ultra/SukiSU-Ultra>（GPL-3.0）
5. **Shizuku** — <https://github.com/RikkaApps/Shizuku>（Apache-2.0）
6. **Android Open Source Project / NDK** — <https://source.android.com>（Apache-2.0）

## 不包含的组件

本仓库不包含任何管理器 APK、`ksud` 可执行文件、内核模块二进制、签名密钥或用户数据。运行时所需的这些文件由用户设备上已安装的管理器提供，或在本地构建时从第三方项目获取。

## 免责声明

本项目按“现状”提供，不附带任何明示或暗示的担保，包括但不限于适销性、特定用途适用性和非侵权担保。使用、编译或分发本项目导致的任何直接或间接损失，作者与贡献者不承担责任。请自行确认当地法律法规和软件许可要求。
