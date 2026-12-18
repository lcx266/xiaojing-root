# tools/

这里放置构建后才能得到的 arm64 可执行文件（不提交到仓库）：

- `cve99490`：CVE-2026-99490 harness，来自 `third_party/cve-2026-99490-mlc727/third_party/cve-2026-99490-harness`。
- `bindko`：由 `src/bindko.c` 编译得到的 ELF 符号绑定工具。

## 编译 cve99490

安装 Rust 的 `aarch64-unknown-linux-musl` target 后：

```sh
cd third_party/cve-2026-99490-mlc727/third_party/cve-2026-99490-harness
cargo build --release --target aarch64-unknown-linux-musl
cp target/aarch64-unknown-linux-musl/release/cve99490 ../../../../tools/cve99490
chmod 755 ../../../../tools/cve99490
```

## 编译 bindko

使用 Android NDK 的 clang，将 `src/bindko.c` 针对 `aarch64-linux-android` 静态编译为可执行文件，输出到 `tools/bindko`。不同 NDK 版本命令略有差别，示例：

```sh
$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android33-clang \
  -O2 -static -s -o tools/bindko src/bindko.c
```

编译完成后确认 `file tools/bindko` 显示为 `ELF 64-bit LSB executable, ARM aarch64` 且可执行。
