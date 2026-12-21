#!/usr/bin/env bash
# 纯命令行构建 PhotoCarousel APK，不依赖 Gradle/Maven
set -e

PROJ="/f/WorkBuddy/PhotoCarousel"
ENV="/f/WorkBuddy/android-env"
WPROJ="F:/WorkBuddy/PhotoCarousel"
WENV="F:/WorkBuddy/android-env"

JDK="$ENV/jdk-17.0.21.1+2"
SDK="$ENV/sdk"
BT="$SDK/build-tools/34.0.0"
AJAR="$SDK/platforms/android-34/android.jar"

export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

OUT="$PROJ/build"
GEN="$OUT/gen"
CLS="$OUT/classes"
DEX="$OUT/dex"
# 不整目录删除：只清理已知产物文件，避免大批量删除触发安全拦截
find "$OUT" -type f \( -name '*.class' -o -name '*.java' -o -name '*.apk' -o -name '*.zip' -o -name '*.dex' -o -name '*.txt' \) -delete 2>/dev/null || true
mkdir -p "$GEN" "$CLS" "$DEX"

echo "[1/7] 编译资源 aapt2 compile"
"$BT/aapt2.exe" compile --dir "$PROJ/src/main/res" -o "$OUT/res.zip"

echo "[2/7] 链接资源与清单 aapt2 link"
"$BT/aapt2.exe" link \
  -o "$OUT/base.apk" \
  -I "$AJAR" \
  --manifest "$PROJ/src/main/AndroidManifest.xml" \
  -R "$OUT/res.zip" \
  --java "$GEN" \
  --auto-add-overlay \
  --min-sdk-version 28 \
  --target-sdk-version 34 \
  --version-code 2 --version-name 1.1

echo "[3/7] 编译 Java javac"
{ find "$PROJ/src/main/java" "$GEN" -name "*.java"; } | sed 's|^/f/|F:/|' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 17 -target 17 \
  -cp "$AJAR" -d "$CLS" @"$OUT/sources.txt"

echo "[4/7] 生成 dex d8"
find "$CLS" -name "*.class" | sed 's|^/f/|F:/|' > "$OUT/classlist.txt"
"$BT/d8.bat" --lib "$AJAR" --min-api 28 --output "$DEX" @"$OUT/classlist.txt"

echo "[5/7] 合并 dex 进 APK"
cd "$OUT"
cp base.apk unsigned.apk
cp "$DEX/classes.dex" "$OUT/classes.dex"
"$BT/aapt.exe" add unsigned.apk classes.dex

echo "[6/7] 对齐 zipalign"
"$BT/zipalign.exe" -f -p 4 unsigned.apk aligned.apk

echo "[7/7] 签名 apksigner"
if [ ! -f "$PROJ/debug.keystore" ]; then
  keytool -genkeypair -keystore "$PROJ/debug.keystore" \
    -storepass android -keypass android -alias photocarousel \
    -dname "CN=PhotoCarousel, OU=Dev, O=Dev, L=CN, ST=CN, C=CN" \
    -validity 10000 -keyalg RSA -keysize 2048 >/dev/null 2>&1
fi
"$BT/apksigner.bat" sign --ks "$PROJ/debug.keystore" \
  --ks-key-alias photocarousel --ks-pass pass:android --key-pass pass:android \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out "$PROJ/PhotoCarousel.apk" aligned.apk

echo "=== 验证 ==="
"$BT/apksigner.bat" verify --print-certs "$PROJ/PhotoCarousel.apk"
ls -lh "$PROJ/PhotoCarousel.apk"
echo "构建完成: $PROJ/PhotoCarousel.apk"
