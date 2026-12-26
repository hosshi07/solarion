# 複数能力HUDの素材と確認手順

対象は通常の杖の切替技。左クリックの通常攻撃、変身、ワールド内の魔法陣は対象外。

## テーマを作る

1. `src/main/resources/assets/solarion/ability_ui.json` の `items` に、アイテムの登録IDをキーにして既存のテーマを複製する。リソースパックからも同じパスで差し替えられる。
2. `primary` は名前欄の縁、`shadow` は下地と陰影、`light` は選択名と印、`accent` は切替時の強調、`cooldown` は待機時間の境界、`lowMana` はMP不足の雫。色は # を付けないRGBの16進6桁。
3. `motif` に通常枠、`selected` に選択枠を指定する。透過PNG 40×40で、中央24×24に技を重ねる。枠自体の装飾と色はPNGに描き込む。
4. `icons` に技IDをキーとして透過PNG 24×24のリソースIDを指定する。黒枝杖は `solarion-spells.json` の skills 配列の id、蝶の杖は arrow と heal を使う。通常攻撃は含めない。未指定の技は従来の glyph を使う。
5. 素材の置き場は `src/main/resources/assets/solarion/textures/gui/abilities/`。現在の9枚は `python tools/ability_ui_art.py` で再生成できる（Pillow使用、同名PNGを上書きするため手描き差し替え後は注意）。F3+T で再読み込み。

## レイアウトの仮値

layout の width は最大幅110、cell は通常32、selected は選択40、gap は間隔2、iconPercent は枠に対する技の大きさ60%。通常は最大3枠を表示し、それ以上は選択位置に追従して表示範囲を移す。狭い画面では左手スロットとHPバーの位置に応じて縮小する。

## 手動確認

- アンナのガイド開始後、蝶の杖でRを押し、2枠で光の矢と花粉の癒しが交互に選ばれることを確認する。
- `/give @s solarion:agra_staff` で黒枝杖を入手し、Rでれんぞく魔弾、赤砲、魔女の結界を一巡する。前の能力にキーを割り当てると逆順になる。
- MPを確保して発動し、待機中の暗幕がピクセル単位で縮み、他の技に替えても元の技の上に残ることを確認する。MPが足りない技には赤い雫が付く。
- GUIスケール2・3と小さなウィンドウで、名前、HP、ホットバー、左手スロットとの重なりを確認する。
