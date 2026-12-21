# ソラリオン

Minecraft 1.20.1 / Forge 47.4.10 / JDK 17 用。第0段階ではプレイヤーデータの保存と同期のみ行う。

## 開発と動作確認（PowerShell）

1. `java -version` で JDK 17 を確認し、`.\gradlew.bat clean build` でテストと配布用 JAR の生成を行う。出力先は `build/libs/`。
2. `.\gradlew.bat runClient` を実行し、Mods 一覧で Solarion を確認する。チートを許可した新規ワールドに入る。
3. `/data get entity @s ForgeData.PlayerPersisted.solarion` で保存内容を確認する。`run/logs/debug.log` の `Received Solarion snapshot` と照合する。
4. 死亡・リスポーン、ディメンション移動、ワールドの再入場後も同じ内容が届くことを確認する。複数人では各クライアントに本人の値だけが届くことを確認する。

初期値は仮置きで、専用レベル1、経験値・未割り振りポイント・HP・MP・4親和の割り振りは各0、パッシブと進化履歴は空。数値の配布時既定値は `src/main/resources/solarion-defaults.properties`、ワールドごとの設定は `serverconfig/solarion-server.toml` の `[initial]`。設定は初めてデータを作成するときだけ参照する。

サーバースレッドで `Solarion.get(player)` を使って読み、検証済みの変更を `Solarion.update(player, change)` で保存・同期する。クライアントは `ClientPlayerData.current()` で同期済みの値を参照する。保存形式を変更するときは `PlayerData.load` に旧版からの移行処理を追加する。

## 仕様フォルダ

- `AGENTS.md` … Codexが最初に読む開発ルールと、仕様ファイルの読み順
- `docs/` … 項目ごとの仕様書。1項目1ファイル
- `docs/briefs/` … 段階ごとのCodex用指示文（そのまま貼れる）
- `docs/templates/` … 新しい仕様を足すときの雛形

## 運用ルール

- 仕様を変えたら、該当する1ファイルだけ直す。全体を書き直さない。
- 各ファイルは「決定」「提案」「未決定」に分かれている。Codexには決定だけを実装させ、提案は参考、未決定は勝手に固定させない。
- 数値を変えたくなったら仕様ファイルと、実装側のデータ／設定の両方を直す。
- コミットはユーザーが行う。Codexにはコミットさせない。
