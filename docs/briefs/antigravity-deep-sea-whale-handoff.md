# Deep Sea Whale Boss「ザ・アビス」引き継ぎ資料

## 1. 登録ID・単体テストコマンド

- **エンティティ登録ID**: `solarion:deep_sea_whale`
- **表示名**: 日本語 `ザ・アビス` / 英語 `The Abyss`
- **スポーンエッグ**: `solarion:deep_sea_whale_spawn_egg`（テスト用クリエイティブタブ `testing` に追加）
- **単体確認用コマンド**:
  ```mcfunction
  /summon solarion:deep_sea_whale ~ ~ ~
  ```
- **独立性**:
  - `DeepSeaEntities.DeepSeaAquaticMob` を**継承せず**、独立した `Monster implements GeoEntity` として実装（`DeepSeaPopulation` の通常敵数に混入しない）。
  - `setPersistenceRequired()` / `removeWhenFarAway = false` により登録個体が自然消滅しない。
  - `xpReward = 0`、かつ `Encounters.progression`・`GuideData.bosses` には未登録。`/summon` 単体では撃破記録や個人報酬は発生しない。
  - 専用ボス HP バーは既存 `BossBars` / `BossHud` 枠組みで `solarion-boss-bars.json` に登録済み（`deep_sea/{flukes,crown,abyss}.png`）。
  - `DeepSeaCity`・`DeepSeaTerrain`・`DeepSeaRules`・`DeepPressure`・`Underwater`・`solarion-underwater.json`・`PlayerSync` は未変更。

## 2. モデル原点・スケール・最大寸法と闘技場クリアランス

- **モデルファイル**: `src/main/resources/assets/solarion/geo/deep_sea_whale.geo.json`
- **テクスチャ**:
  - 本体: `src/main/resources/assets/solarion/textures/entity/deep_sea_whale.png` (`512x512`)
  - 発光層: `src/main/resources/assets/solarion/textures/entity/deep_sea_whale_glow.png` (`512x512`, `RenderType.entityTranslucentEmissive` で深度テスト有効・壁越し透過なし)
- **アニメーション**: `src/main/resources/assets/solarion/animations/deep_sea_whale.animation.json`
- **モデル原点**: エンティティ足元中央 `(0, 0, 0)`、正面は `-Z`
- **レンダースケール (`renderScale`)**: `2.0f`（`1 geo unit = 0.125 ブロック`、`8 geo units = 1 ブロック`）
- **静止時ワールド寸法 (`@2.0x`)**:
  - 全長: **26.62 ブロック** (`Z = -12.75 .. +13.88b`) — 沈んだ都の建物群（17〜25b）より大型
  - 胸ビレ全幅: **20.50 ブロック** (`X = -10.25 .. +10.25b`)、胴体幅 約 **7.0〜7.5b**
  - 全高（背棘先端まで）: **9.12 ブロック** (`Y = +0.50 .. +9.62b`)
- **カリング対策**: `getBoundingBoxForCulling()` を `getBoundingBox().inflate(14.0, 5.0, 14.0)` で拡張済み（頭部が画面端にかかっても消えない）。
- **闘技場クリアランス (`B = (+160, 0, 0)`, `radius = 52`, `halfHeight = 20`, 水深 41 層 `Y = -36..+4`)**:
  - 最大水平張り出し半径 `R`（回遊・旋回・尾薙ぎ払い時含む安全上限）: **`16.0b`**
  - 余白 `M` (`arenaMargin`): **`4.0b`**
  - 中心の安全移動半径: `52 - 16 - 4 = 32.0b`（直径 **64.0b** の回遊域）
  - 垂直余白: `floorClearance = 3.0b`, `ceilingClearance = 10.5b`（高さ 41b の水柱内に背棘まで十分収まる）

## 3. 当たり判定（本体・被弾・各攻撃ボリューム）

```text
上から見た概念図 (単位: blocks, 正面 -Z):

         [前方の突進チェック幅 ±5.0 / 長さ 32.0]
                     ▲
                +----+----+   <- hitLength: 11.0 / hitHalfWidth: 5.2
                |  頭〜胸  |   <- hitbox: 7.5 x 6.5 (幅 x 高さ)
      <=========|  胴  体  |=========>  胸ビレ全幅 20.5b
                |  尾  柄  |
                +----+----+
               /     |     \
              /   尾薙ぎ払い  \   <- arcRadius: 5.5 .. 16.0, halfAngle: ±68°
             /   (Y: -1..+7.5) \
```

- **本体 hitbox**: `width = 7.5`, `height = 6.5`（仮置き。設定ファイルで変更可能）
- **直線突進 (`attack_rush`)**:
  - 事前経路検査: 前方 `32.0b`、幅 `±5.0b`、高さ `9.5b`（0.72 倍安全ボックス）に固体ブロックがなく、`safeCenterRadius + 2.0` 以内である場合のみ発動
  - 実行中の安全停止: 進行先ボックスが壁または闘技場外周に達したら即座に停止
  - 命中判定: `getBoundingBox().inflate(hitHalfWidth*0.65, 1.5, hitHalfWidth*0.65).expandTowards(rushDir * hitLength*0.75)`（1突進あたり1人1回）
- **尾薙ぎ払い (`attack_tail_sweep`)**:
  - 命中範囲: 水平距離 `5.5 .. 16.0b`、高さ相対 `-1.0 .. +7.5b`、後方中心 `±68°`（1回あたり1人1回）
  - 予兆パーティクル: 同じ扇弧外縁 (`r = 16.0b`) にドット列を表示
- **水圧咆哮 (`attack_roar`)**:
  - `DeepPressure` とは完全独立
  - 発生点: 口元前方 `10.5b`, 高さ `+3.0b`
  - 拡大リング: 半径 `4.0 -> 28.0b`、厚み `3.0b`、垂直帯 **`±3.5b`**（上下に避けられる設計）
  - 命中判定: 1咆哮あたり1人1回

## 4. アニメーションクリップ・予備動作 / 判定 / 硬直タイミング

すべて `src/main/resources/solarion-deep-sea-whale.json` で調整可能（下記は仮置き値）。

| クリップ名 | ループ | 長さ | 予備動作 | 命中判定 | 回復・硬直 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `animation.deep_sea_whale.idle` | `true` | `3.6s` | - | - | - |
| `animation.deep_sea_whale.swim` | `true` | `2.8s` | - | - | - |
| `animation.deep_sea_whale.turn_left` | `true` | `2.0s` | - | - | - |
| `animation.deep_sea_whale.turn_right` | `true` | `2.0s` | - | - | - |
| `animation.deep_sea_whale.returning` | `true` | `2.4s` | - | - | - |
| `animation.deep_sea_whale.attack_rush` | hold | `3.2s` (64t) | `0..27t` | `28..49t` | `50..63t` |
| `animation.deep_sea_whale.attack_tail_sweep` | hold | `2.6s` (52t) | `0..21t` | `22..35t` | `36..51t` |
| `animation.deep_sea_whale.attack_roar` | hold | `2.8s` (56t) | `0..23t` | `24..47t` | `48..55t` |
| `animation.deep_sea_whale.attack_pillars` | hold | `3.0s` (60t) | `0..23t` | `24..45t` | `46..59t` |
| `animation.deep_sea_whale.attack_barrage` | hold | `2.8s` (56t) | `0..13t` | `14..39t` | `40..55t` |
| `animation.deep_sea_whale.attack_maelstrom` | hold | `3.6s` (72t) | `0..41t` | `42..55t` | `56..71t` |
| `animation.deep_sea_whale.hurt` | `false` | `0.5s` (10t) | - | - | - |
| `animation.deep_sea_whale.death` | hold | `3.0s` (60t) | 沈降・発光フェード `50t` | - | `60t` で消滅 |

## 5. Codex 側連携フック・仮置き設定

- **仮置き設定ファイル**: `src/main/resources/solarion-deep-sea-whale.json`
- **設定読込クラス**: `dev.solarion.DeepSeaWhaleRules`
- **ライフサイクル連携メソッド**（`dev.solarion.DeepSeaWhaleEntity`, package-private）:
  - `setArenaHome(BlockPos home, int radius, int halfHeight)`: 闘技場中心・半径・半高さを登録（NBT保存済み）
  - `setReturning(boolean returning)`: 攻撃を停止してホームへ滑らかに帰還させる
  - `isReturning()` / `arenaHome()` / `safeCenterRadius()`
- **AI無効 / 帰還 / 死亡時の安全制御**: `isNoAi()`, `isReturning()`, `isDeadOrDying()`, 対象なし時は攻撃を実行しない。
- **一時エンティティ（`noSave()`）**:
  - `solarion:deep_sea_whale_vfx`: 深海に揺らめく紫光の 3D 加算 VFX（`TYPE_RUSH_CORRIDOR` / `TYPE_TAIL_ARC` / `TYPE_ROAR_WAVE` / `TYPE_LIGHT_PILLAR` / `TYPE_MAELSTROM` / `TYPE_ORB_BURST`）。`TYPE_LIGHT_PILLAR`・`TYPE_MAELSTROM` はサーバー権威でダメージ・引き寄せ判定を実施。
  - `solarion:deep_sea_abyss_orb`: 背棘から放たれる揺らめく紫光球（滞空スウェイ後に追尾突進・着弾炸裂）。

## 6. BossBars / Encounters 状況

- **`solarion-boss-bars.json`（登録済み）**:
  - `deep_sea/flukes.png` (`80x40`)、`deep_sea/crown.png` (`28x13`)、`deep_sea/abyss.png` (`192x10`) を生成し、既存 `BossBars` / `BossHud` 枠組みで画面上部に表示されます。
  - 深海クラフトレシピ未追加のため、`TradeTownContentTest` では `solarion:deep_sea_whale` を一時除外済み（レシピ追加時に解除して交易オファーと接続）。
- **Encounter 候補ファイル（作成済み）**: `src/main/resources/data/solarion/solarion_encounters/deep_sea_whale.json`
  - 仮置き: `level: 44`, `xp: 600`, `factors: [0.85, 1.30, 0.90, 1.00]`（自然強・空間弱）
- **`GuideData.bosses` / `Encounters.progression` 候補**: `solarion:deep_sea_whale`（正式な撃破記録・報酬設計と同時追加）。

## 7. あわせて実施した深海モブ表示修正

- **アビスシャーク (`solarion:deep_sea_shark`) 一回り拡大**:
  - `solarion-deep-sea-mobs.json`: `width 1.45 -> 1.95`, `height 1.05 -> 1.42`（`population` 設定は維持）
  - `DeepSeaEntitiesClient`: `modelScale = 1.35f`, `shadowRadius = 0.95f`
  - `DeepSeaEntities`: 噛みつき射程 `2.65 -> 3.35`
- **頭上 HP バー / レベル表示修正 (`MarkingClient`)**:
  - GeckoLib エンティティは `RenderLivingEvent.Post` ではなく `GeoRenderEvent.Entity.Post` を発火するため、`overheadGeo` リスナーを追加（重複登録防止済み）。
  - `new Matrix4f(sourcePose.last().pose()).normalize3x3()` でモデルスケールだけを除き、カメラ回転 `R_cam^-1` と位置を保持することで、他モブと同様に敵の向きに関わらず常にプレイヤー正面を向くように修正。
  - `BestiaryFace.overheadHeight(...)` で各深海モブの実際の視覚高の上部に表示。
- **図鑑の上はみ出し修正 (`BestiaryFace` / `BestiaryPanel`)**:
  - `portraitFit(...)` と一覧アイコン用の `switch` 分岐を追加し、6種すべてを枠内に収めた。
  - `solarion-guide.json` の `tactics`、`solarion-journal-areas.json` の `deep_sea` エリア、`guide.solarion.tip.deep_sea_*` / `guide.solarion.area_deep_sea` 言語キーを補完。
