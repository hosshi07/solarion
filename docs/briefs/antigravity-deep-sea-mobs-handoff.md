# 深海の沈んだ都・周辺の敵引き渡し仕様（Antigravity → Codex）

[仕様36](../36-deep-sea-sunken-city.md) と [接続ガイド](antigravity-deep-sea-integration.md) に沿って、**採用済みの 5 種**を実装しました。海洋バイオーム全域への自然湧き登録、`solarion-underwater.json`、`Underwater.java`、`DeepSeaCity.java`、`DeepSeaTerrain.java`、`DeepPressure.java`、`PlayerSync.java` は変更していません。

---

## 1. 追加した敵エンティティ（採用済みの 5 種）

| 登録 ID | 名称 | 当たり判定 `(W×H)` | 必要水深 | 群れ案 | 上限案 | 役割・攻撃 |
|---|---|---|---:|---|---|---|
| `solarion:deep_sea_squid` | 深海の紫烏賊 | `1.15 × 1.35` | 4 | 2〜3 | 6〜8 | 中距離から紫墨弾（盲目・鈍足）、近距離で10本触手の薙ぎ払い。空間弱点 |
| `solarion:deep_sea_shark` | **アビスシャーク** | `1.45 × 1.05` | 5 | 1〜2 | 4〜6 | 噛みつき近接、紫背棘の発光・予備動作後の高速突進。空間弱点 |
| `solarion:deep_sea_angler` | 深海チョウチンアンコウ | `1.25 × 1.15` | 5 | 1〜2 | 4〜6 | 誘引灯で水中プレイヤーを引き寄せ、大顎で噛み砕く。空間弱点 |
| `solarion:deep_sea_jellyfish` | 深海紫クラゲ | `1.10 × 1.45` | 4 | 2〜4 | 6〜10 | 傘の収縮予備動作後に全方位の毒触手バースト。空間弱点 |
| `solarion:deep_sea_isopod` | 深海ダイオウグソクムシ | `1.50 × 0.88` | 3 | 1〜2 | 4〜6 | 海底歩行タンク。突進＋防御丸まり（被ダメ軽減）からの衝撃波。空間弱点 |

- 数値設定：[solarion-deep-sea-mobs.json](../../src/main/resources/solarion-deep-sea-mobs.json)（仮置き値）
- 図鑑・耐性 JSON（Lv.27〜30、空間弱点）：`data/solarion/solarion_encounters/deep_sea_{squid,shark,angler,jellyfish,isopod}.json`
- 関連補助実体：`solarion:deep_sea_ink_bolt`（紫烏賊の紫墨弾・`noSave`）
- 描画：GeckoLib 4.8.6（通常テクスチャ + 発光レイヤー `RenderType.eyes`）
- 発光生物ブロックとの区別：`deep_sea_luminous_coral`、`deep_sea_abyss_anemone`、`deep_sea_pearl_orb` は**装飾用の水没ブロック（非敵対）**です。

---

## 2. Codex 側で接続する項目

1. **素材ドロップ連携**：[solarion-underwater.json](../../src/main/resources/solarion-underwater.json) の `sources` に以下を追加してください（独自ルートテーブルに `solarion:tide_pearl` は入れていないため二重ドロップは発生しません）。
   - `"solarion:deep_sea_squid"`
   - `"solarion:deep_sea_shark"`
   - `"solarion:deep_sea_angler"`
   - `"solarion:deep_sea_jellyfish"`
   - `"solarion:deep_sea_isopod"`
   - 代役（`minecraft:drowned` / `minecraft:guardian`）を残すか外すかは別途決定。
2. **区域限定の出現管理**：西の入口海溝・主航路・東の戦闘区域を避け、読み込み済みの水中（`minWaterDepth` 以上・実体全体の衝突なし。ダイオウグソクムシは海底付近）に出現させてください。

---

## 3. 単体確認用コマンド

```mcfunction
/summon solarion:deep_sea_squid ~ ~ ~5
/summon solarion:deep_sea_shark ~ ~ ~6
/summon solarion:deep_sea_angler ~ ~ ~6
/summon solarion:deep_sea_jellyfish ~ ~ ~5
/summon solarion:deep_sea_isopod ~ ~ ~5
```

クリエイティブタブ `testing` に全 5 種のスポーンエッグを追加済みです。

---

## 4. 未採用（提案のまま追加していない候補）

`docs/36-deep-sea-sunken-city.md` の「提案」のうち、以下の 3 種は採用未決定のため**追加していません**：

- ウツボ
- タコ
- マンタ
