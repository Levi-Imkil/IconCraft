# IconCraft（绘标工坊）

一个在 Android 手机端**自动绘制 / 重绘 App 图标**，并直接本地打包成标准图标包 APK 接入 **Niagara Launcher**（及 Nova / Lawnchair / Smart 等主流桌面）的开源工具。

An on-device Android app icon generator and standard Icon Pack APK builder crafted for **Niagara Launcher** and compatible launchers.

---

## 核心特性 / Features

- **四大图标生成引擎**
  1. **智能程序化重绘（Offline）**：支持 Adaptive Icon 前景与 Android 13+ 原生 `monochrome` 优先提取；内置 **四角双线性插值背景模型 + 平滑抗锯齿分割 + 封闭孔洞清除**（`IconGlyphExtractor`），可将实心纯色/渐变底板图标一键转化为锐利的 **纯白去底** 主体，同时保护原本透明底的图标不被侵蚀。
  2. **极简文字 / 几何符号（Offline）**：自动提取中文首字或英文首字母/双字母缩写，搭配外环、圆点、角标、网格等几何装饰。
  3. **云端 BYOK AI 图生图**：自带 API Key 直连 **OpenAI Images**（`/images/edits` & `/images/generations`）、**OpenAI Chat Image** 与 **Gemini Image**，支持自定义 Base URL、任意模型名、参考图传入、多选批量确认、暂停/取消/重试与本地缓存防重复扣费。
  4. **混合覆盖模式**：全局默认引擎 + 任意单个 App 独立切换引擎、调整去底容差/反色提取/自定义文字/独立提示词或单独导出 PNG。
- **8 套 Niagara 风格预设**：置顶「纯白去底（Pure White）」，以及无底板极简、Material You 动态取色、磨砂毛玻璃、单色线性、柔和微拟物、极简纯文字、几何徽章、炫彩圆角。
- **本地一键封装标准图标包 APK**：纯 Kotlin 组装二进制 `AndroidManifest.xml`、`resources.arsc`、`appfilter.xml`、`drawable.xml` 与 4 字节对齐 PNG，本地持久化自签证书（`v1/v2/v3`），支持同包名无痛覆盖更新（Niagara 只需选一次图标包）。
- **双渠道合规架构**：
  - `sideload`：包含 `REQUEST_INSTALL_PACKAGES`，支持一键调起系统安装器覆盖更新图标包。
  - `play`：零 `QUERY_ALL_PACKAGES`、零 `REQUEST_INSTALL_PACKAGES`、`usesCleartextTraffic="false"`，通过系统文件选择器 / 分享面板导出纯资源图标包 APK。
- **包含自身图标**：绘标工坊自身也会出现在应用列表中并随图标包一起导出，同时提供 `<monochrome>` 原生矢量单色层。

---

## 下载与使用 / Download & Usage

前往 [GitHub Releases](https://github.com/Levi-Imkil/IconCraft/releases) 下载最新的 `IconCraft-v*-sideload-release.apk`：

1. 安装 `IconCraft` 后打开 **工坊（Studio）**，选择预设（默认「纯白去底」）或微调去底容差/形状/颜色。
2. 如需使用 **AI 图生图**，在 **设置（Settings）** 添加任意 OpenAI / Gemini 兼容服务商，回到工坊切换 **`AI 重绘`** 或在应用页点 **✨ AI 批量**。
3. 点击底部 **「导出图标包 / 应用到 Niagara」**，安装生成的 `IconCraft Pack`。
4. 打开 **Niagara 设置 → 外观 → 图标包**，选择 `IconCraft Pack` 即可生效。

---

## 构建说明 / Build

要求：JDK 21 / 17、Android SDK 35、Gradle 8。

```bash
# 轻量编译与单元测试（双渠道）
gradle compilePlayDebugKotlin compileSideloadDebugKotlin testPlayDebugUnitTest testSideloadDebugUnitTest

# 打包 Sideload 正式瘦身版（若无 keystore.properties 将自动回退 debug 签名）
gradle assembleSideloadRelease

# 打包 Google Play App Bundle
gradle bundlePlayRelease
```

> 正式签名配置请写入被 `.gitignore` 忽略的 `keystore.properties`：
> ```properties
> storeFile=keystore/iconcraft-release.jks
> storePassword=...
> keyAlias=iconcraft
> keyPassword=...
> ```

---

## 隐私政策 / Privacy Policy

- [docs/privacy-policy.html](docs/privacy-policy.html)（纯本地工具，无账号、无广告、无数据收集；AI API Key 使用 Android Keystore AES-GCM 加密存储于设备本地。）

## License

[MIT License](LICENSE) © 2026 Levi-Imkil
