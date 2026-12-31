# Codexへの依頼　仮音を専用SFXに置き換える

このファイルを指定して「この手順で未生成の効果音を生成・実装し、ビルドしてください」と依頼する。

## 作業前

1. AGENTS.md、docs/00-overview.md、docs/13-vfx-style.md、docs/34-katana.md、docs/11-undecided.md、docs/roadmap.md を確認。作業ツリーを保ち、コミット・プッシュしない。対象は以下の効果音のみ。
2. リポジトリ内の Stability Audio の README と既存の実行例を確認。見つからない環境では音を生成せず、仮音を残す。外部素材を持ち込まない。
3. ルートで `python tools/sfx_queue.py` を実行する。全 `tools/*_audio.json` の原文・秒数・seed・最終パスを `build/sfx_queue/audit.json` に集約し、未生成分だけを `build/sfx_queue/batch.json` に書き出す。スクリプト自体は音声を生成しない。生成済みの ready は保持し、wire は再生成せず登録と呼び出しを確認する。ready はファイルと sounds.json の照合結果であり、試聴結果ではない。
4. 作成時点の125イベント中、専用OGG登録済み109、未生成16。レベルアップの候補3件は1イベントとして扱う。プロンプトのないバニラ音を一括変更しない。バッチは作業ツリーの最新状態から再生成する。

## 生成と仕上げ

- 原本は `tools/katana_audio.json` と `tools/world_library_mobs_audio.json`。後者の旧出力パスには先頭に solarion/ があるため、生成にはルート基準の上記バッチを使う。出力先は `build/sfx_queue/<イベントID>.wav`。既存の中間音は確認してから扱う。
- 各行の prompt、seconds、seed を使用。ツールの対応形式に合わせて引数を渡し、採用したモデル、ステップ数、実際の生成条件、加工内容、採用ファイルを tools に記録する。音楽や人声は含めない。
- `tools/master_castle_mobs_audio.py` を参考に再実行可能な仕上げスクリプトを作成。無音の頭、DC、クリック、クリップを点検し、定位可能なモノラル Ogg Vorbis として `src/main/resources/assets/solarion/sounds/<イベントID>.ogg` に保存。音量はゲーム内の同種の音と合わせ、連打時に余韻が重ならないか確認する。

## 差し替え対応表

表のIDをそのまま使用する。現在の発音タイミングを維持し、専用音と仮音を重ねない。

### 鉄の刀　katana_

Magic.java で登録済み。HorizontalFlash.java から再生する。assets/solarion/sounds.json の6イベント内の minecraft 名前空間の type=event 参照を、生成済みの solarion 名前空間の同名ファイル参照に差し替える。type=event は削除する。Java の二重登録を避ける。

| イベントID | タイミング | 現在の音 |
|---|---|---|
| katana_draw | 初撃 | minecraft:item.armor.equip_iron |
| katana_cut | 通常斬撃 | minecraft:entity.player.attack.sweep |
| katana_sheathe | 自動納刀 | minecraft:item.armor.equip_chain |
| katana_charge | 構え開始と段階変化。1音を3段階のピッチで再生 | minecraft:block.amethyst_block.chime |
| katana_flash | 横一閃 | minecraft:entity.player.attack.strong |
| katana_hit | 一閃の命中。複数同時でも1回 | minecraft:entity.player.attack.crit |

### 世界の図書館　library_

WorldLibraryEntities.java の各技を対象に SoundEvent を共通側で登録し、sounds.json に同名ファイルを追加する。下表の定数を技ごとに差し替える。共通の定数を全置換しない。字幕を付ける場合は日英の言語ファイルを更新する。

| イベントID | タイミング | SoundEvents の仮音 |
|---|---|---|
| library_automaton_slash | ACT_SLASH 命中 | IRON_GOLEM_ATTACK |
| library_automaton_seal | 封印陣の発動 | BELL_RESONATE |
| library_weaver_volley | 連射開始 | AMETHYST_BLOCK_CHIME。3連射音を含む場合は最初の弾だけで鳴らす |
| library_weaver_blink | 転移 | BOOK_PAGE_TURN と ENDERMAN_TELEPORT を1音に統合 |
| library_astrolabe_charge | ACT_BEAM 予備動作 | BEACON_POWER_SELECT |
| library_astrolabe_beam | ビーム発射 | BEACON_ACTIVATE |
| library_astrolabe_gravity | 重力波の発動 | RESPAWN_ANCHOR_DEPLETE |
| library_tome_chain | ACT_CHAIN_SWEEP | CHAIN_BREAK |
| library_tome_clap | ACT_PAGE_PRESS 衝撃波 | GENERIC_EXPLODE と BELL_RESONATE を1音に統合 |
| library_tome_unseal | HP半減時の封印解除 | BELL_RESONATE |

## 完了条件

- 再び `python tools/sfx_queue.py` を実行し、対象の generate と wire が空であること、実際の再生箇所、登録、OGGの形式を点検する。
- `.\gradlew.bat --offline build` をテスト除外なしで実行する。JARへの同梱、起動ログ、各技のタイミング、距離減衰、同時発音、他プレイヤーの聞こえ方を確認。採用音・生成条件・変更ファイル・未確認点を報告する。
