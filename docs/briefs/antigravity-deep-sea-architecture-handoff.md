# 深海の沈んだ都・建築引き渡し仕様（Antigravity → Codex）

> 現行配置の参照先は [接続ガイド](antigravity-deep-sea-integration.md)。以下の座標表は初回引き渡し時の記録。拡張後の26か所の座標と高さは [DeepSeaArchitecture.CITY](../../src/main/java/dev/solarion/DeepSeaArchitecture.java) を参照する。

[接続ガイド](antigravity-deep-sea-integration.md) に沿って、**都の建築・オリジナル建材（紫基調）・発光生物・Structure NBT テンプレート**を作成しました。既存の `DeepSeaCity.java` / `DeepSeaTerrain.java` / `DeepSeaRules.java` / `solarion-deep-sea.json` / `DeepPressure.java` / `Underwater.java` / `PlayerSync.java` は変更していません。

---

## 1. 追加したオリジナルブロック（全 20 種）

登録クラス: `dev.solarion.DeepSeaBlocks`（`Solarion.java` 登録済み）、クライアント描画層: `dev.solarion.DeepSeaClient`、クリエイティブタブ: `building`。

| 登録 ID（`solarion:`） | 種別 | 発光 | 描画層 | 水没対応 / 備考 |
|---|---|---:|---|---|
| `deep_sea_abyssal_stone` | フルブロック | 0 | solid | 深海基壇・基礎石 |
| `deep_sea_violet_brick` | フルブロック | 0 | solid | 王宮主壁（紫基調） |
| `deep_sea_cracked_brick` | フルブロック | 0 | solid | 風化・藻付き壁材 |
| `deep_sea_violet_brick_stairs` | StairBlock | 0 | solid | `waterlogged` 対応 |
| `deep_sea_violet_brick_slab` | SlabBlock | 0 | solid | `waterlogged` 対応 |
| `deep_sea_carved_relief` | フルブロック | 2 | solid | 海竜紋・真珠金象嵌レリーフ |
| `deep_sea_pillar` | RotatedPillarBlock | 0 | solid | `axis=x/y/z` 溝柱 |
| `deep_sea_gilded_cornice` | フルブロック | 2 | solid | 真珠金と紫光の長押 |
| `deep_sea_mosaic_tile` | フルブロック | 2 | solid | 床モザイク |
| `deep_sea_canal_marker` | フルブロック | 8 | solid | 潜水艦航路の導標石 |
| `deep_sea_shell_roof` | フルブロック | 0 | solid | 紫貝瓦（ドーム／屋根） |
| `deep_sea_shell_roof_stairs` | StairBlock | 0 | solid | `waterlogged` 対応 |
| `deep_sea_shell_roof_slab` | SlabBlock | 0 | solid | `waterlogged` 対応 |
| `deep_sea_stained_glass` | GlassBlock | 3 | translucent | 紫晶ステンドグラス（`noOcclusion`） |
| `deep_sea_balustrade` | 独自立体 | 0 | cutout | `waterlogged` 対応・欄干 |
| `deep_sea_violet_lantern` | 独自立体 | 14 | cutout | `waterlogged` 対応・海灯 |
| `deep_sea_amethyst_brazier` | 独自立体 | 15 | cutout | `waterlogged` 対応・紫晶篝火 |
| `deep_sea_luminous_coral` | 独自立体 | 11 | cutout | `waterlogged` 対応・非衝突発光珊瑚 |
| `deep_sea_abyss_anemone` | 独自立体 | 12 | cutout | `waterlogged` 対応・非衝突発光イソギンチャク |
| `deep_sea_pearl_orb` | 独自立体 | 15 | cutout | `waterlogged` 対応・導珠ビーコン |

---

## 2. Structure NBT テンプレートと配置表（現行 `cityRadius = 38` 用・10 配置）

すべてのテンプレートは `src/main/resources/data/solarion/structures/deep_sea/` 配下（`DataVersion: 3465`）。
- **空気ブロック完全禁止**：開放空間はすべて `minecraft:water`（`level: "0"`）、階段・ハーフ・装飾・発光生物はすべて `waterlogged: "true"`。
- 型定義と自動検証ヘルパー：`dev.solarion.DeepSeaArchitecture.CORE_PLACEMENTS`。

| 配置 ID | テンプレート（`.nbt`） | 基準点相対 `(x, y, z)` | サイズ `(X×Y×Z)` | 最大相対 `(x, y, z)` | 向き / 入口 | 床支持 Y | 水没状態 |
|---|---|---|---|---|---|---:|---|
| `entry_gate` | `grand_triumphal_gate` | `(-21, -10, -8)` | `9×21×17` | `(-13, +10, +8)` | 東 / 東西貫通 | `-11` | 完全水没 |
| `central_aqueduct` | `aqueduct_arch_span` | `(-6, -10, -8)` | `7×21×17` | `(0, +10, +8)` | 東 / 東西貫通 | `-11` | 完全水没 |
| `north_palace` | `sunken_palace_north` | `(-15, -10, -30)` | `23×20×17` | `(+7, +9, -14)` | 南 / 南玄関 | `-11` | 完全水没 |
| `south_observatory` | `tidal_observatory_south` | `(-14, -10, +14)` | `21×20×17` | `(+6, +9, +30)` | 北 / 4方向開放 | `-11` | 完全水没 |
| `west_dock` | `submarine_dock_north` | `(-27, -10, -18)` | `10×13×8` | `(-18, +2, -11)` | 南 / 南開放 | `-11` | 完全水没 |
| `west_market` | `sunken_market_south` | `(-27, -10, +11)` | `10×14×8` | `(-18, +3, +18)` | 北 / 北開放 | `-11` | 完全水没 |
| `arena_pylon_north` | `arena_sentinel_pylon` | `(+8, -10, -19)` | `7×19×7` | `(+14, +8, -13)` | 東 / 開放 | `-11` | 完全水没 |
| `arena_pylon_south` | `arena_sentinel_pylon` | `(+8, -10, +13)` | `7×19×7` | `(+14, +8, +19)` | 東 / 開放 | `-11` | 完全水没 |
| `garden_north` | `coral_promenade_garden` | `(+15, -10, -28)` | `9×11×7` | `(+23, 0, -22)` | 南 / 開放 | `-11` | 完全水没 |
| `garden_south` | `coral_promenade_garden` | `(+15, -10, +22)` | `9×11×7` | `(+23, 0, +28)` | 北 / 開放 | `-11` | 完全水没 |

### 干渉検査結果（`DeepSeaArchitectureTest` で全実体ブロック検証済み）
- 全構造ブロックが `x² + z² ≤ 37²` かつ `y ∈ [-10, +10]` に収まる。
- 西の入口海溝（`DeepSeaTerrain.shaft(x, z, 0) ≤ 1.0`）との干渉 **0**。
- 主航路（`x ∈ [-30, +11], z ∈ [-3, +3], y ∈ [-9, +2]`）との干渉 **0**。アーチ内有効空間は幅 9・高さ 14。
- 東の戦闘区域（`(x - 24)² + z² ≤ 13²`）との干渉 **0**。
- 10 配置同士のブロック重複 **0**。

---

## 3. 潜水艦向け大規模拡張案（`cityRadius = 76` 用・追加テンプレート 2 種）

「都は潜水艦が活きるよう、かなり広い範囲に配置する」方針に合わせ、外周用の大型テンプレートも同梱しました（現行 `r=38` では未配置、`DeepSeaArchitecture.EXPANDED_OUTER_PLACEMENTS` に候補座標を定義）。

- `grand_cathedral_nave.nbt`（`25×21×21`）：フライングバットレス・バラ窓・双尖塔を持つ深海大聖堂（北西／南西候補）
- `sunken_canal_viaduct.nbt`（`19×19×11`）：導珠ビーコンを吊るした潜水艦高速高架アーチ（西入口／東奥候補）

※ 空気区画（仕様上の「提案」）は未決定のため、今回の全テンプレートでは誤った水抜けを防ぐべく**完全水没**にしています。空気ドーム区画を導入する場合は Codex 側で生成方針と合わせて確定してください。

---

## 4. 単体確認用コマンド例（中心 `(cx, cy, cz)` を仮定）

```mcfunction
/place template solarion:deep_sea/grand_triumphal_gate ~-21 ~-10 ~-8
/place template solarion:deep_sea/aqueduct_arch_span ~-6 ~-10 ~-8
/place template solarion:deep_sea/sunken_palace_north ~-15 ~-10 ~-30
/place template solarion:deep_sea/tidal_observatory_south ~-14 ~-10 ~14
/place template solarion:deep_sea/submarine_dock_north ~-27 ~-10 ~-18
/place template solarion:deep_sea/sunken_market_south ~-27 ~-10 ~11
/place template solarion:deep_sea/arena_sentinel_pylon ~8 ~-10 ~-19
/place template solarion:deep_sea/arena_sentinel_pylon ~8 ~-10 ~13
/place template solarion:deep_sea/coral_promenade_garden ~15 ~-10 ~-28
/place template solarion:deep_sea/coral_promenade_garden ~15 ~-10 ~22
```

Codex 側で `DeepSeaTerrain.build` の地形生成後に `CORE_PLACEMENTS` を自動配置し、必要に応じて `cityRadius` 拡張時に `EXPANDED_OUTER_PLACEMENTS` を接続してください。
