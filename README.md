# 通知通知（NoticeNotice）

一个把待办事项钉在通知栏的安卓小工具。输入几行文字，点一下勾，就变成一条划不掉的常驻通知。

体积约 30 KB，不联网、没有后台服务。唯一的权限是读短信，只在你主动点 💬 时才查一次。

## 功能

- **多行待办**：默认 2 行，右上角箭头点一下加一行，最多 7 行
- **展开与收起**：展开到 7 行后出现收起按钮，点击会把所有空白行挤掉，只留有内容的行（最少剩 1 行）
- **自动展开**：打开时如果后面几行有内容，会直接展开到最后一个有内容的行
- **选中文字发进来**：在浏览器等应用里长按选中文字，系统选择菜单里会出现「通知通知」，点它文字直接落到下一个空行，人不用切出当前应用
- **短信取件码**：第 1 行右侧的 💬 点一下，扫未读短信里的取件码/提货码，自动填到下一个空行，然后发通知
- **自动保存**：编辑框内容实时存进 SharedPreferences，关掉重开还在
- **常驻通知**：用 `FLAG_ONGOING_EVENT` 发出，不会被左右滑动清掉，点清除按钮才撤销

填行规则：全空则进第 1 行；已有内容则接在最后一个有内容行的下一行；7 行全满则追加到第 1 行末尾，中间空两格。选字投递和取件码填行都走这套规则，已经在框里的码不会重复添加。

## 构建

不依赖 Gradle，`build.sh` 直接调 aapt2 / javac / d8 五步出包。

需要：

- Android SDK，含 `build-tools` 和 `platforms/android-35`
- **JDK 17**（`javac` 和 `d8` 都要 17，系统里的 Java 8 跑 d8 会报 `UnsupportedClassVersionError`）

```bash
bash build.sh
# 产出 build/unsigned.apk，未签名
```

工具链路径默认指向 `D:/AndroidDev/...`，可以用环境变量覆盖：

```bash
ANDROID_SDK=/path/to/sdk \
BUILD_TOOLS=/path/to/sdk/build-tools/35.0.0 \
JDK_BIN=/path/to/jdk17/bin \
bash build.sh
```

签完名才能装：

```bash
apksigner sign --ks your.keystore --out notice.apk build/unsigned.apk
# 或者用 uber-apk-signer：java -jar uber-apk-signer.jar -a build/unsigned.apk
```

## 测试

取件码的文本规则（正则、8 位码插 `~`、判重归一化）都在 `CodePattern.java` 里，不 import `android.*`，所以能脱离设备直接跑：

```bash
bash test/run.sh
# 通过 24 / 失败 0
```

`test/CodePatternTest.java` 直接 `import mark.notification.CodePattern`——测的是打进包里的那份代码，不是复制出来的副本。要件跟构建一样（JDK 17），可用 `JDK_BIN` 覆盖。

## 图标

`res/drawable/ic_close.xml` 里的叉不是手画的，是从字体里取的 `U+2717`（✗ BALLOT X）的真实轮廓。

重新生成：

```bash
python tools/make_icons.py
```

需要 `pip install fonttools`，脚本默认读 `C:/Windows/Fonts/seguisym.ttf`。改 `TARGET_H` 调高度，改码位换字形。

勾（`ic_check.xml`）是手写的贝塞尔曲线，颜色取 `@color/themeColor`（`#00BEA8`）。

短信气泡（`ic_sms.xml`）是手写的线框路径，1.8 描边、三个实心点，末端下移对齐横线。

## 已知限制

- **targetSdk 22**：保持 22 是为了让通知在老设备上行为稳定。代价是 Android 14 及以上会拒绝安装（系统要求 targetSdk ≥ 23）。若要在新机上用，需提到 33 并补 `POST_NOTIFICATIONS` 运行时权限。
- **选字入口依赖系统选择菜单**：Via、系统 WebView、Chrome 这类走的都是系统菜单，能用。部分自带内核的浏览器自己画菜单，不调 `PROCESS_TEXT`，那种情况只能复制粘贴。
- **短信权限**：只查 `content://sms/inbox` 里 `read=0` 的短信，读完不标记已读、不外传。targetSdk 22 下多数 ROM 会直接给，海信这类定制 ROM 仍会弹框；被拒了可以在系统设置里打开，或者 `adb shell pm grant mark.notification android.permission.READ_SMS`。
- **取件码正则偏保守**：只认「取件码 / 提货码 / 取货码 / 领取码 / 取件号 / 提货号」后面跟的 4-12 位数字（也认 `1-2-3-4` 这种分段码），故意不认「运单号 / 尾号 / 单号 / 验证码」，免得把快递单号和登录验证码一起塞进通知。
- **签名自签**：与任何官方版本签名都不一致，从别的版本升级必须先卸载，数据会清空。

## 来源声明

应用包名 `mark.notification`、包名结构、应用图标（`res/drawable-xxhdpi/ic_launcher.png`）、通知小图标（`ic_notice.png`），均来自原作者发布的原版「通知通知」APK（versionName 1.0，2015 年）。

本仓库是原版的重写版本：早期版本通过 apktool 反编译原 APK 直接修改 smali，后来因为功能复杂度上升（动态显隐、行压缩、`PROCESS_TEXT` 接收），改为用 Java 重新实现并保留原包名与资源，以便覆盖升级。

除上述保留的标识资源外，`src/` 下的代码、布局、样式与全部图标均为重写产物。

## 许可

本包改自通知通知（mark.notification），纯自用备份。版权归属原作者，如原作者认为不妥，请联系删除。
