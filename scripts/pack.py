#!/usr/bin/env python3
"""把 base.apk、classes.dex 和 arm64 载荷合成 unsigned.apk。

输入（默认路径，可用环境变量覆盖）：
  build/base.apk        aapt2 link 生成的 base APK
  build/dex/classes.dex 编译后的应用 class 文件
  tools/cve99490        harness
  tools/bindko          符号绑定工具
  assets/               运行时脚本、profile、配置

输出：
  build/unsigned.apk   尚未签名的 APK
"""

from pathlib import Path
import os
import sys
import zipfile

ROOT = Path(__file__).resolve().parent.parent
BASE = Path(os.environ.get("BASE_APK", ROOT / "build" / "base.apk"))
DEX = Path(os.environ.get("DEX", ROOT / "build" / "dex" / "classes.dex"))
OUT = Path(os.environ.get("OUT_APK", ROOT / "build" / "unsigned.apk"))
TOOLS = ROOT / "tools"
SRC = ROOT / "src"
ASSETS = ROOT / "assets"


def req(path: Path) -> Path:
    if not path.is_file():
        sys.exit(f"缺少文件：{path}")
    return path


def main() -> None:
    libs = [
        ("lib64/libcve99490.so", TOOLS / "cve99490"),
        ("lib64/libbindko.so", TOOLS / "bindko"),
        ("lib64/librunner.so", SRC / "run_chain.sh"),
        ("lib64/libprecheck.so", ASSETS / "precheck.sh"),
        ("lib64/librace_a.so", ASSETS / "race_a.sh"),
        ("lib64/librace_b.so", ASSETS / "race_b.sh"),
        ("lib64/librace_common.so", ASSETS / "race_common.sh"),
        ("lib64/libko_probe.so", ASSETS / "ko_probe.sh"),
        ("lib64/libpkl_gen.so", ASSETS / "pkl_gen.sh"),
        ("lib64/libprofile.so", ASSETS / "p99490.txt"),
        ("lib64/libchain.so", ASSETS / "chain.env"),
        ("lib64/libbind_table.so", ASSETS / "bind_table.txt"),
    ]

    base = req(BASE)
    dex = req(DEX)
    for _, path in libs:
        req(path)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(base) as zin:
        if "classes.dex" in zin.namelist():
            sys.exit("base.apk 里已经有 classes.dex，请从 aapt2 生成的纯资源 APK 开始")
        with zipfile.ZipFile(OUT, "w") as zout:
            # 先写 base.apk 的内容（压缩，保持 manifest/resources 原样）
            for info in zin.infolist():
                zout.writestr(info, zin.read(info.filename), compress_type=zipfile.ZIP_DEFLATED)

            # 写入 classes.dex
            zout.write(dex, "classes.dex", compress_type=zipfile.ZIP_DEFLATED)

            # 写入 arm64 载荷。脚本和配置以 lib*.so 名义打包，运行时由主流程解出并执行。
            for name, path in libs:
                zout.write(path, name, compress_type=zipfile.ZIP_DEFLATED)

    print(f"OK {OUT} ({OUT.stat().st_size} B)")
    print("下一步：用 apksigner 对 unsigned.apk 签名后安装。")


if __name__ == "__main__":
    main()
