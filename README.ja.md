# TraceSpace

[简体中文](README.md) · [繁體中文](README.zh-TW.md) · [English](README.en.md) · 日本語 · [Русский](README.ru.md)

PICO Space Pro で紙や画板、壁に半透明の線画を重ね、輪郭をなぞれます。Vibe Lab 向けのアプリで、アカウントなしでオフラインで使えます。画面表示は簡体字中国語と英語に対応しています。

![TraceSpace · PICO Space Pro](store/poster-2560x1440.jpg)

## 初めてのトレース

1. ライブラリ（W1）でイチョウなどの内蔵線画を選びます。システムのファイル選択画面から写真、USB メモリ、`Download/GazeDrop` の画像を取り込むか、別のアプリから画像を共有することもできます。
2. 紙を置くか、壁に長方形の目印を付けます。寸法を確認するには **Calibration** から A4 シートを共有し、用紙に合わせる設定を切って原寸（100%）で印刷します。定規で正方形の一辺を測り、100 mm との差が 2 mm を超えたら印刷し直してください。
3. **Start calibration** を選び、空間データへのアクセスを許可します。ゆっくり周囲を見回して平面を検出し、同じ平面上の **左上 → 右上 → 左下** の順に照準を合わせて各点を記録します。頭を動かす時間が必要なら、3 秒のカウントダウンを使えます。
4. 右下の角で位置を確認します。大きさだけが違う場合は調整ウィンドウ（W2）の **Scale** で微調整します。辺が平行にならない場合や前回の調整後に紙を動かした場合は、再度キャリブレーションしてください。
5. W2 で不透明度と回転角を調整し、5 色から線の色を選びます。`L` でロックを切り替え、`H` で見本を隠したり表示したりして筆跡を確認できます。Paper White を選ぶと線画の強調が有効になり、不透明度が 85% 以上になります。どちらも後で変更できます。

| ストア用ポスター | MR 表示のイメージ |
| --- | --- |
| ![ストア用ポスター](store/square-poster-1024.jpg) | ![MR 表示のイメージ](store/detail-1.jpg) |

ポスターには JVM で描画した Compose の画面を使っています。右の図は合成画像です。いずれも実機で撮影したものではありません。 [ストア素材](store/README.md) · [紙の出典](store/source/PAPER_SOURCES.md)

## ビルドと検証

`io.github.boulea7.tracespace` · arm64-v8a · Android API 32+ · Kotlin 2.1.20 · AGP 8.13.2 · PICO Spatial SDK 6.3.4

JDK 17（CI）または 21 を使い、API 35 と Build Tools 35.0.0 を導入した Android SDK の場所を `ANDROID_HOME` に設定します。リポジトリのルートで次のコマンドを実行します。

```sh
./gradlew assembleDebug testDebugUnitTest
```

ヘッドセットを接続し、デバッグを許可して `./gradlew installDebug` でインストールします。依存関係がすべてキャッシュ済みなら `--offline` を追加できます。標準のリリース APK は未署名で、Vibe Lab がクラウドで署名します。

**実機検証は未完了です。** 一辺 100 mm の正方形で、辺の長さの誤差は 3 mm 以内、角と各辺の中点のずれは 5 mm 以内が目標です。平面追跡、再起動後の復元、30 分間の連続使用も実機で確認する必要があります。

[仕様](docs/SPEC.md) · [ランタイム](docs/RUNTIME_WIRING.md) · [開発記録](docs/DEVELOPMENT.md) · [貢献ガイド](CONTRIBUTING.md)

## プライバシー · Apache-2.0 · MIT

アプリは `INTERNET` 権限を宣言していません。画像はアプリ専用領域にコピーされます。ライブラリから削除しても、コピーとサムネイルだけが消え、元の画像は残ります。 [プライバシー](PRIVACY.md)

製品コードとオリジナル線画 16 点 · [Apache-2.0](LICENSE)

[MIT 参照カーネル · pico-space-pro-kit](THIRD_PARTY_NOTICES.md) · [LICENSE-MIT](third_party/tracing-kernel/LICENSE-MIT) · [素材の出典](ASSET_CREDITS.md)
