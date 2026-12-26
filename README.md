# GSI Minecraft World Generator

国土地理院の地理空間データを取得し、実世界の水平距離を基準に 1:1（1 Minecraft block = 1 metre）でブロック化した Minecraft Java Edition ワールドを生成するデスクトップアプリケーションです。

## 採用方針

- 対象: Minecraft Java Edition
- 地図表現: 地理院地図上で矩形範囲を選択し、地図タイルを実標高の地形表面へドレープ
- 基本スケール: X:Y:Z = 1:1:1（1 block = 1 m）
- 高さ基準: Y=0 は標高0m。標高値をMinecraft Yへ直接変換し、Yオフセットは使用しない。
- 高さ制限: 標準範囲外を利用するには、対象Minecraft 1.21.1に対応した高さ制限拡張Modが必須。対応Modの検証・選定は未完了。
- データソース: 国土地理院の地理院タイル、基盤地図情報、数値標高モデル（段階的に対応）
- ワールド構造: 地図面の下にユーザー定義ブロックレイヤーを任意数挿入し、最下部に岩盤レイヤーを配置
- 目標: DEMの実標高に沿った地形を基本とし、建物・道路・鉄道を任意で追加
- 配布形態: Minecraft MOD ではなく、独立したデスクトップアプリケーション

## 主要機能

1. 地理院地図上で矩形範囲を選択し、地図タイルとDEMタイルを取得・キャッシュする。
2. 地図タイルを地表面テクスチャとして扱い、DEMを標高データとして独立に復号する。
3. DEMを1mワールド格子へ再サンプリングし、Y=0=標高0mで起伏を生成する。地図タイルは地形表面にドレープする。
4. オプションで建物・道路・鉄道の地物を地形上に重ねる。
5. 高さ拡張Mod必須条件を明示したMinecraft Java Editionワールドを出力する。

## 1:1 スケールの定義

本プロジェクトの 1:1 は水平距離の仕様であり、地図画像の 1 ピクセルをそのまま 1 ブロックにする意味ではありません。地理座標を対象地域に適した平面直角座標系等のメートル単位の投影座標へ変換し、1 m 間隔のグリッドを生成してから画像を再サンプリングします。

投影法の縮尺係数、元画像の地上画素寸法、再サンプリング方法、座標変換誤差をメタデータとして保持します。元データに存在しない解像度を補間で作り出しても、実データの精度が上がったとは扱いません。地理座標系と Minecraft の X/Z 軸の対応、原点、軸方向、回転の有無をプロジェクト設定に明記します。

## レイヤー仕様

レイヤーは独立したデータとして管理し、追加・削除・複製・並べ替え・有効/無効化・厚さ変更・Y 座標変更・ブロック指定・プリセット保存を可能にします。

初期レイヤー:
- 地図画像レイヤー: 変換済みブロックを水平面に配置
- ユーザー定義レイヤー: 任意数。任意のブロックまたは将来のルールベース配置に対応
- 地下基礎レイヤー: 石・土等を配置
- 岩盤レイヤー: 最下部に配置。厚さを編集可能

レイヤーの上下端の包含規則を統一し、重複・意図しない隙間・ワールド高さ制限違反を生成前に検出します。地図面の Y 座標、岩盤の Y 座標、各層の厚さは固定値にせず設定可能にします。Minecraft バージョンごとの build height / min build height を検証し、範囲外配置を防止します。

## ブロック変換

- Natural モード: 写真の色をできるだけ保つパレット選択
- Custom モード: ユーザー指定のブロックパレットを優先
- 色距離: RGB の単純距離に固定せず、知覚色空間を比較して評価する
- ディザリング: オプション。オフ時は決定的なセル単位変換
- パレット: Minecraft バージョンで利用可能なブロック状態を検証し、存在しないブロック ID を拒否する

地図画像は平坦な水平面に貼るのではなく、DEMで得た各地点の地表面へドレープします。地図の色はMinecraftブロックパレットへ変換します。

## 技術方針

初期候補:
- Java 21 / Gradle
- JavaFX によるデスクトップ GUI
- Proj4J 等による座標変換
- Java HTTP Client による地理院タイル取得
- 画像モザイク・リサンプリング処理
- Minecraft Java Edition のチャンク / Anvil / NBT 出力アダプター
- JUnit 5 による単体・統合テスト
- GitHub Actions による CI

ワールド出力ライブラリや Minecraft データバージョンへの依存はアダプターに閉じ込め、採用ライブラリの保守状況・ライセンス・対応バージョンを Phase 4 の実装前に確認します。

## 開発ロードマップ

- [Phase 1: 地図取得・地理座標基盤](docs/ROADMAP.md#phase-1--地図取得地理座標基盤)
- [Phase 2: 1:1 グリッド・ブロック変換](docs/ROADMAP.md#phase-2--11-グリッドブロック変換)
- [Phase 3: レイヤーエンジン](docs/ROADMAP.md#phase-3--レイヤーエンジン)
- [Phase 4: Java Edition ワールド出力](docs/ROADMAP.md#phase-4--java-edition-ワールド出力)
- [Phase 5: 地形・建物外観・道路・鉄道・大規模化](docs/ROADMAP.md#phase-5--地形地物大規模化)
- [Phase 6: モダンなデスクトップ GUI](docs/ROADMAP.md#phase-6--モダンなデスクトップ-gui)

## データ利用・出典

国土地理院のデータは、データ種別・配信形式ごとの利用条件に従います。取得したデータの出典、取得日時、データ識別子、利用条件・必要な承認情報をプロジェクトメタデータへ記録します。利用条件に応じた出典表示をワールド内または同梱ファイルに含めます。複製・使用の手続きが必要となるデータは、条件確認を完了するまで自動取得・再配布対象にしません。

## 非目標（初期リリース）

- Minecraft Bedrock Edition 対応
- MOD としてのゲーム内動作
- DEMを使用しない平坦な地図面を主方式にすること
- 画像表示方式（地図アイテム等）を主方式にすること
- 入力データの解像度を超える地理的精度の保証

## 開発状況

**2026-12-26 方針変更:** ローカル画像の読み込みを主経路から外し、地理院地図上の矩形選択を起点にする方式へ変更しました。Y=0を標高0mに固定し、標準高さ範囲外のワールドには高さ制限拡張Modを必須とします。現在、JavaFX WebViewによる矩形選択UI、GSI DEMタイルURL、PNG標高タイル復号の初期実装を追加しました。選択タイルの一括取得・モザイク、DEM欠損補間、1m地形格子、地形表面への地図ドレープ、地物統合、実際のAnvil生成接続は未完了です。詳細は [Issue #13](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/13) を参照してください。

Phase 1 は実装・検証を継続中です。XYZ タイル取得、HTTP 条件付きキャッシュ、再試行・キャンセル、モザイク、JGD2011 平面直角座標系への再投影、行単位のメートル格子出力を実装しましたが、既知点精度・投影縮尺係数・地上画素寸法・利用条件のデータ単位検証が残っています。Phase 2 は CIE Lab 色距離、Floyd–Steinberg ディザリング、Natural / Custom パレット、ブロック行ストリーミング、プレビューを実装済みですが、完全な公式ブロック状態レジストリ生成と変換品質評価は未完了です。Phase 3 は型付きレイヤー、検証、JSON プリセット、レイヤー編集 GUI と断面プレビューを実装しましたが、生成出力への統合テストが残っています。Phase 4 は Minecraft Java 1.21.1（DataVersion 3955）向け Anvil region / NBT / level.dat 出力器、地図行と下層レイヤーを結ぶ RasterWorldBlockSource、出典・地理参照メタデータを追加しました。CI の構造テストは成功していますが、Minecraft 本体でのロード・保存・再起動検証と GUI 出力統合は未完了です。Phase 5 は空洞の建物外殻、道路・鉄道の独立 ON/OFF と線形ラスタライズ、DEM サンプルからの地形列生成、標高基準と Y オフセットによる 1:1 垂直配置を実装しましたが、DEM 実取得・建物/道路/鉄道の実データ取得と属性変換は未完了です。Phase 6 はモダンな JavaFX ワークスペース、ブロック変換・レイヤー・地形/オブジェクトの各ビューを実装しましたが、工程間のプロジェクト状態共有、地図取得/ワールド出力画面、進捗・キャンセル・ログ、設定永続化は未完了です。CI は Windows/Linux の配布 ZIP とテストレポートを Actions artifact として公開します。今回、1 km × 1 km / 100万セルの性能・容量試験は実施していません。各 Phase の完了は実ゲーム検証を含む完了条件を満たした場合にのみ宣言します。進捗: [Phase 2 #7](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/7)、[Phase 3 #8](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/8)、[Phase 5 #9](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/9)、[Phase 6 #10](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/10)、[Phase 4 #11](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/issues/11)。

## ビルドとダウンロード

GitHub Actions は `main` への push / `workflow_dispatch` で Linux と Windows のビルド・テストを実行します。成功した実行には、OS ごとのアプリケーション配布 ZIP が添付されます。

1. [Actions の CI 実行一覧](https://github.com/nestaida4096/GSI-Minecraft-World-Generator/actions/workflows/ci.yml) を開く。
2. 最新の `CI` 実行を選択し、各 OS の build job が成功していることを確認する。
3. 実行ページ下部の **Artifacts** から `gsi-world-generator-windows` または `gsi-world-generator-linux` を選択して ZIP をダウンロードする。
4. ZIP を展開し、Windows は `bin/gsi-minecraft-world-generator.bat`、Linux は `bin/gsi-minecraft-world-generator` を実行する。Java 21 が必要。
5. JavaFX アプリは JAR の直接起動ではなく、展開した配布 ZIP 内の OS 別ランチャーから起動してください。Windows は `bin/gsi-minecraft-world-generator.bat`、Linux は `bin/gsi-minecraft-world-generator` を使用します。JavaFX ランタイムは配布 ZIP の `lib/` に含まれる依存ライブラリから読み込まれます。

CI の配布 ZIP は実行ごとに 30 日間保持します。テストレポートも別 artifact として 14 日間保持します。Minecraft ワールド出力は Phase 4 の実装・検証が完了するまで配布アプリの完成機能として扱いません。

ローカルビルドは Java 21 と Gradle 8.10.2 以降を用意し、リポジトリのルートで以下を実行します。

```sh
gradle --no-daemon clean test build distZip
```

配布 ZIP は `build/distributions/` に生成されます。

