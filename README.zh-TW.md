# 臨摹台 TraceSpace

[简体中文](README.md) · 繁體中文 · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

戴上 PICO Space Pro，讓半透明線稿疊在紙張、畫板或牆面上，順著輪廓描圖。臨摹台為 Vibe Lab 開發，可離線使用，無須帳號。操作介面提供簡體中文與英文。

![TraceSpace · PICO Space Pro](store/poster-2560x1440.jpg)

## 第一次描圖

1. 在圖庫（W1）選一張內建線稿，例如銀杏圖案。也可以透過系統檔案選擇器從相簿、隨身碟或 `Download/GazeDrop` 匯入，或從其他應用程式分享圖片。
2. 準備一張紙，或在牆上標出矩形。若要核對尺寸，可從 Calibration 分享 A4 圖檔，按原尺寸（100%）列印，關閉「符合頁面」。用尺量 100 mm 方框，誤差超過 2 mm 就重新列印。
3. 點選 Start calibration，授權存取空間資料。慢慢環顧四周，讓頭戴裝置辨識平面。依序對準同一平面的**左上 → 右上 → 左下**，逐一取點。也可以用 3 秒倒數預留轉頭時間。
4. 用右下角核對位置。若只有尺寸不符，在調整視窗（W2）微調 Scale。若邊線不平行，或還原上次校正後發現紙張移位，請重新校正。
5. 在 W2 調整不透明度、旋轉角度並從五種墨色中挑選一種。按 `L` 鎖定或解鎖，按 `H` 隱藏或顯示參考圖來檢查筆跡。選取 Paper White 會開啟線稿增強，並將不透明度調高至至少 85%，之後仍可手動調整。

| 商店方形海報 | MR 描圖示意 |
| --- | --- |
| ![商店方形海報](store/square-poster-1024.jpg) | ![MR 描圖示意](store/detail-1.jpg) |

海報取材自 JVM 繪製的 Compose 介面，右圖為程式合成的示意圖。兩者皆非實機擷取。 [商店素材](store/README.md) · [紙張來源](store/source/PAPER_SOURCES.md)

## 建置與驗證

`io.github.boulea7.tracespace` · arm64-v8a · Android API 32+ · Kotlin 2.1.20 · AGP 8.13.2 · PICO Spatial SDK 6.3.4

使用 JDK 17（CI）或 21，將 `ANDROID_HOME` 指向已安裝 API 35 和 Build Tools 35.0.0 的 Android SDK。在專案根目錄執行

```sh
./gradlew assembleDebug testDebugUnitTest
```

連接已授權偵錯的裝置後，用 `./gradlew installDebug` 安裝。相依套件都已快取時可加上 `--offline`。預設的發行版 APK 未簽署，由 Vibe Lab 在雲端簽署。

**仍待實機驗證**。100 mm 方框的邊長誤差目標為 ≤3 mm，角點與邊中點的偏差目標為 ≤5 mm。平面追蹤、重新啟動後還原校正及連續使用 30 分鐘也須在裝置上測試。

[規格](docs/SPEC.md) · [執行階段](docs/RUNTIME_WIRING.md) · [開發紀錄](docs/DEVELOPMENT.md) · [參與貢獻](CONTRIBUTING.md)

## 隱私權政策 · Apache-2.0 · MIT

應用程式未宣告 `INTERNET` 權限。匯入的圖片存放於應用程式的私有目錄。從圖庫移除時只會刪除副本和縮圖，原圖仍會保留。 [隱私權政策](PRIVACY.md)

產品程式碼與 16 張原創線稿 · [Apache-2.0](LICENSE)

[MIT 參考核心 · pico-space-pro-kit](THIRD_PARTY_NOTICES.md) · [LICENSE-MIT](third_party/tracing-kernel/LICENSE-MIT) · [素材出處](ASSET_CREDITS.md)
