#!/bin/bash
# 取件码规则单测 —— 编的是仓库里的 CodePattern.java，不是复制出来的副本。
#
# 用法：bash test/run.sh
# 需要 JDK 17（跟 build.sh 同一个），可以覆盖：
#   JDK_BIN=/path/to/jdk17/bin bash test/run.sh
set -e

cd "$(dirname "$0")"

JDK="${JDK_BIN:-D:/AndroidDev/jdk17/jdk-17.0.21.1+2/bin}"
OUT=../build/test

[ -e "$JDK/javac.exe" ] || { echo "缺少: $JDK/javac.exe"; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT"

echo "--- 编译（源码 + 单测）---"
"$JDK/javac.exe" -encoding UTF-8 -d "$OUT" \
    ../src/mark/notification/CodePattern.java \
    CodePatternTest.java

echo "--- 运行 ---"
"$JDK/java.exe" -Dfile.encoding=UTF-8 -cp "$OUT" CodePatternTest
