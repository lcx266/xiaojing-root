# 小鲸提权（XiaoJing Root）v1.8

基于 CVE-2026-99490 的 Android 临时提权工具源码。

> 仅供学习研究与本人设备使用。CVE-2026-99490 是内核 UAF，使用可能导致内核 panic、死机或数据损坏。本仓库不提供任何担保，使用前请确认已备份重要数据并了解风险。

## 适用范围

当前随附的 `assets/p99490.txt`（profile）只针对：

- 机型：vivo iQOO Neo10 Pro+（PD2463 / V2463A）
- 系统：`PD2463D_A_17.2.11.1.W10.V000L1`
- 内核：`6.6.127-android15-8-g74f250df7ca1-abogki587457014-4k`
- 管理器：SukiSU Nova（默认）或 KernelSU 官方（uapi 7）
- 运行环境：Shizuku 以 shell（uid 2000，`u:r:shell:s0`）运行

其他机型或内核 build 需要重新生成 profile，不能直接套用本仓库的地址表。上下游的适配方法与脚本见 `third_party/cve-2026-99490-mlc727/`。

## 功能流程

1. `assets/precheck.sh`：检查当前内核、boot 标记、管理器包、uapi、是否已尝试过等。
2. `assets/race_a.sh`：第一次 race，用于修改 SELinux 状态并获取临时能力。
3. `assets/ko_probe.sh`：从管理器 APK 提取 `kernelsu.ko`，并检查符号/产物。
4. `tools/bindko`：对管理器提供的 `.ko` 按当前 build 的 KASLR slide 绑定符号并重写 `.modinfo`。
5. `assets/pkl_gen.sh`：根据管理器包名/uid 生成包名列表等参数。
6. `assets/race_b.sh`：第二次 race，加载内核模块。
7. 装载后验证 root（`su`、`/proc/modules` 等）并恢复 SELinux `Enforcing`。
8. 重启后临时内核模块消失，需要重新走一次流程。

## 目录结构

```
src/          Android 应用 Java 源码与打包/运行脚本
  MainActivity.java / CreditsActivity.java
  AndroidManifest.xml
  run_chain.sh          主流程（assets 中的脚本会被打包进 lib*.so）
  bindko.c              ELF 符号绑定工具源码
assets/       运行时脚本、profile 与配置
scripts/      pack.py —— 把 base.apk、classes.dex 和 arm64 载荷合成 unsigned.apk
tools/        构建产物放置处（cve99490、bindko，不随仓库提交）
third_party/  上游研究与 harness 源码
  cve-2026-99490-mlc727/   vivo 系适配源码、文档与 clean-room harness
```

## 使用方法

1. 在目标 vivo/iQOO 设备上安装并运行可用的 Shizuku（通过 ADB 或无线调试），确认 Shizuku 会话的 uid 是 2000（shell）。
2. 安装签名后的 APK，打开「小鲸提权」。
3. 先授权「请求 Shizuku 权限」，选择已安装的内核管理器（SukiSU Nova 或 KernelSU 官方），点击「开始提权」。
4. 成功后按提示重启；重启后如需再次提权，重新执行上述步骤。

注意：

- 不要在同一次 boot 中反复尝试 race；失败后工具会写入 poison 标记，此时应重启再试。
- 首次使用前请确认设备 bootloader/管理器版本与 profile 匹配。
- 本仓库不包含管理器 APK、`ksud`、内核模块或签名密钥；这些在运行时从设备上的管理器提取。
- 请根据所在地区法律法规和开源协议使用。

## 构建

需要：JDK 17、Android SDK（build-tools 的 `aapt2`/`d8`、平台 `android-33` 的 `android.jar`）、Shizuku API 的 `classes.jar`、Rust 工具链（`aarch64-unknown-linux-musl` target）、Android NDK/clang（编译 `bindko.c`）。

1. 编译 harness 并放入 `tools/cve99490`；编译 `src/bindko.c` 得到 `tools/bindko`。详见 `tools/README.md`。
2. 编译 Java：

```sh
mkdir -p build/classes build/dex
javac -encoding UTF-8 -source 8 -target 8 \
  -cp "$ANDROID_HOME/platforms/android-33/android.jar:shizuku-api.jar" \
  -d build/classes src/MainActivity.java src/CreditsActivity.java
d8 --lib "$ANDROID_HOME/platforms/android-33/android.jar" \
  --output build/dex $(find build/classes -name '*.class')
```

3. 生成 base APK 并合成二进制：

```sh
aapt2 link -I "$ANDROID_HOME/platforms/android-33/android.jar" \
  --manifest src/AndroidManifest.xml -o build/base.apk
python3 scripts/pack.py
```

4. 签名（使用你自己的 keystore）：

```sh
mkdir -p dist
apksigner sign --ks <your.keystore> --out dist/xiaojing-root.apk build/unsigned.apk
```

`scripts/pack.py` 默认读取 `build/base.apk`、`build/dex/classes.dex`，输出 `build/unsigned.apk`；可通过环境变量 `BASE_APK`、`DEX`、`OUT_APK` 覆盖。

说明：当前 Android 工程的 `minSdk=28`、`targetSdk=33`；Shizuku 的 API 类需从 Shizuku API AAR 中提取 `classes.jar` 加入 classpath。原构建环境中的 `lspdev` 工具链与签名密钥不属于本仓库。

## 已知限制

- 只支持随附 profile 对应的 PD2463 build；不同内核需要重新推导地址表。
- 临时 root 只在当前 boot 有效。
- 依赖 Shizuku 的 shell 权限（uid 2000）；Shizuku 以 root 模式运行时会被工具拒绝。
- 不修改系统分区；工具使用 `/data/local/tmp`、`/data/adb` 等数据区路径。

## 致谢与上游

- **mlc727 · CVE-2026-99490 vivo 系适配（Android arm64）** — 本工具使用的适配链路、脚本与 harness 版本来源：<https://github.com/mlc727/CVE-2026-99490>（AGPL-3.0）
- **青木信史（Aoki-Shinshi）· Clean-room CVE-2026-99490 Wacom shared->pen UAF write-study harness（Android arm64）** — 上游研究与 harness：<https://github.com/Aoki-Shinshi/CVE-2026-99490>（MPL-2.0）
- KernelSU（<https://github.com/tiann/KernelSU>）、SukiSU Ultra / Nova（<https://github.com/SukiSU-Ultra/SukiSU-Ultra>）、Shizuku（<https://github.com/RikkaApps/Shizuku>）、Android Open Source Project（<https://source.android.com>）

更完整的第三方说明与许可证边界见 `NOTICE.md`。应用内「开源与致谢」页面也有同样的链接。
