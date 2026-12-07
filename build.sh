#!/bin/bash
# 编译 通知通知 —— 不依赖 Gradle，直接走 aapt2 / javac / d8
#
# 需要：
#   Android SDK（build-tools 35 + platforms/android-35）
#   JDK 17（javac + d8 都要 17，系统里的 Java 8 会报 UnsupportedClassVersionError）
#
# 可用环境变量覆盖默认路径：
#   ANDROID_SDK  build-tools 和 platforms 的上级目录
#   BUILD_TOOLS   build-tools 版本目录
#   ANDROID_JAR   android.jar 路径
#   JDK_BIN       javac / java / jar 所在目录
set -e

cd "$(dirname "$0")"

SDK="${ANDROID_SDK:-D:/AndroidDev/sdk}"
BT="${BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
JAR="${ANDROID_JAR:-$SDK/platforms/android-35/android.jar}"
JDK="${JDK_BIN:-D:/AndroidDev/jdk17/jdk-17.0.21.1+2/bin}"

for f in "$BT/aapt2.exe" "$JAR" "$JDK/javac.exe"; do
    [ -e "$f" ] || { echo "缺少: $f"; exit 1; }
done

rm -rf build
mkdir -p build/gen build/classes build/dex

echo "--- 1. 编译资源 ---"
"$BT/aapt2.exe" compile --dir res -o build/res.zip

echo "--- 2. 链接资源 + 生成 R.java ---"
"$BT/aapt2.exe" link \
    -o build/base.apk \
    -I "$JAR" \
    --manifest AndroidManifest.xml \
    -R build/res.zip \
    --java build/gen \
    --min-sdk-version 21 \
    --target-sdk-version 22 \
    --auto-add-overlay

echo "--- 3. 编译 Java ---"
"$JDK/javac.exe" -source 8 -target 8 -encoding UTF-8 -nowarn \
    -classpath "$JAR" \
    -d build/classes \
    build/gen/mark/notification/R.java \
    src/mark/notification/Notify.java \
    src/mark/notification/Main.java \
    src/mark/notification/ProcessText.java \
    src/mark/notification/SmsReader.java

echo "--- 4. 转 dex ---"
"$JDK/java.exe" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
    --lib "$JAR" --min-api 21 --output build/dex \
    build/classes/mark/notification/*.class

echo "--- 5. 打包 ---"
cp build/base.apk build/unsigned.apk
cd build
"$JDK/jar.exe" uf unsigned.apk -C dex classes.dex
cd ..

echo "--- 完成 ---"
ls -l build/unsigned.apk
echo "未签名，下一步用 apksigner 或 uber-apk-signer 签名后才能安装"
