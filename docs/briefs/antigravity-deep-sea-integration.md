# 深海の沈んだ都 | Antigravity 接続ガイド

[制作依頼](antigravity-deep-sea-content.md) と [仕様36](../36-deep-sea-sunken-city.md) の補足。Minecraft 1.20.1 / Forge 47.4.10 / JDK 17。以下の寸法・性能は現行設定の読み方であり、未決定事項を確定するものではない。

**建築26か所と深海の敵5種は接続済み。** クジラの実体と死亡時の連携は未実装。通常プレイでの討伐と報酬入手はまだできない。下表は制作と基盤の担当区分を示す。

| 対象 | Antigravity が制作・提出するもの | Codex 側で接続するもの |
|---|---|---|
| 建築 | 水没建築、建材、発光生物、配置図、各部の占有範囲 | 生成前の安全確認、配置処理、既存ワールドの扱い |
| イカ・サメなど | エンティティ、遊泳・攻撃動作、描画、IDと出現条件案 | 区域限定の出現管理、上限、素材対象の設定 |
| 巨大クジラ | 本体、判定寸法、旋回・帰還・戦闘動作、VFX | 出現登録、区域制御との接続、参加者確定、討伐・復活処理 |

既存の生成・保存・通信・解放判定には手を入れず、必要な変更点を引き渡す。以下の Java は [dev.solarion](../../src/main/java/dev/solarion) 配下。区域やボスの API はパッケージ内限定。サーバー側で判定し、描画クラスはクライアント側だけに登録する。

## 1. 建築を置ける範囲

サーバーのオーバーワールドに1か所。参加後に Navigation.tick → DeepSeaCity.tick → [DeepSeaGeneration.step](../../src/main/java/dev/solarion/DeepSeaGeneration.java) で事前探索と分割生成を進める。ナビ用の destination() は安全確認後から使えるが、ボスや敵の処理は必ず完成後の area() を参照する。

```java
if (world.dimension() != Level.OVERWORLD) return;
var city = DeepSeaCity.get(world);  // world は ServerLevel
var area = city.area();
if (area == null) return;           // 未生成
var origin = area.center();
var inDungeon = area.inside(pos); // 市街地・水路・戦闘場
var inCity = area.city(pos);
var inArena = area.arena(pos);
```

[地形設定](../../src/main/resources/solarion-deep-sea.json) の新規生成例。中心を (0,0,0)、東を +X、南を +Z とする。旧セーブには半径21、38の都もあるため、保存済みの中心・入口・半径・ボス位置を設定値から再計算しない。

| 部位 | 中心からの相対座標 | 制作上の制約 |
|---|---|---|
| 市街地 | x²+z² ≤ 80²、y = −24〜+24 | 中心の絶対Yは −16。海底は波状の地形で、建物の下は各 floorSupportY に合わせる |
| 西の入口 | (−68,0,0) から海面へ | 半径 X6・Z10 の楕円から上へ広がる。縦穴と直下に屋根や梁を置かない |
| 主航路 | z = 0、x = −68〜+108 | 潜水艦の幅3.2・高さ2.35と降艦先の水域を確保。中心線の幅7・高さ11を空ける |
| 奥の水路 | x = +80〜+108、断面 y²+z² ≤ 12² | 発光するアーチに沿って東へ進む。区域判定は両側の空間に連続する |
| 戦闘場 | (+160,0,0) を軸に半径52 | 市街地と離れた直径104の専用空間。中心高±20は水域。底の起伏と外周の発光環を残す |

**配置処理**　[DeepSeaBuildings](../../src/main/java/dev/solarion/DeepSeaBuildings.java) が DeepSeaArchitecture.CITY の指定に従い、data/solarion/structures/deep_sea/ 配下の単一パレットNBTを読み込む。水を除いた全ブロックを配置前に検査する。外周の大聖堂と水道橋も使用する。

[DeepSeaTerrain](../../src/main/java/dev/solarion/DeepSeaTerrain.java) で地形の安全確認、テンプレート検査、地形生成、建物配置の順に処理する。旧保存分は現行と同じ区域寸法・位置関係で建物範囲がすべて水源、プレイヤー・潜水艦が範囲外の場合のみ一度追加する。小さい都は変更しない。ナビの「海域」は検査候補番号と試行上限を表示し、安全確認後は建設中でも入口を案内する。

## 2. 敵と攻略素材

登録例は [WorldLibraryEntities](../../src/main/java/dev/solarion/WorldLibraryEntities.java) と [WorldLibraryEntitiesClient](../../src/main/java/dev/solarion/WorldLibraryEntitiesClient.java)。EntityType、属性、登録バスへの接続、描画登録、テクスチャ、ja_jp / en_us の名前を揃える。登録後は /summon で単体確認できる。ID、当たり判定、必要水深、群れの規模案、発光生物と敵の区別を報告する。海洋バイオーム全域には追加しない。

- [DeepSeaPopulation](../../src/main/java/dev/solarion/DeepSeaPopulation.java) は都内に観戦者以外の生存プレイヤーがいる時、読み込み済みの水中で体積・水深・距離を確認し、海溝・主航路・戦闘区域を避けて出現させる。ピースフルと自然湧き無効時は停止。仮設定は [solarion-deep-sea-mobs.json](../../src/main/resources/solarion-deep-sea-mobs.json) の population を参照。
- [solarion-underwater.json](../../src/main/resources/solarion-underwater.json) の sources にはイカ、サメ、アンコウ、クラゲ、グソクムシに加え、従来のドラウンドとガーディアンを残す。クジラは含めない。

- [Underwater.drops](../../src/main/java/dev/solarion/Underwater.java) は LivingDropsEvent で isRecentlyHit、水中、対象ID、登録ボス以外、UnderwaterRules.nearby を確認する。素材範囲は市街地の半径+24（底から海面未満）に水路と戦闘場を含む。深海圧の範囲より広い。現設定は50%で solarion:tide_pearl 1個。独自の戦利品テーブルで同じ素材を二重に出さない。
- 魔法作業台で真珠1個とガラス瓶、エネルギー40、80 tick で solarion:tide_elixir。商人の消耗品交換でもエメラルド8個で入手可能。飲むと水中呼吸・暗視と深海圧の一時保護が付く。暗視だけでは深海圧を防げない。
- 都内では DeepPressure が討伐済み、乗艦、薬の保護、無防備の順に判定する。無防備なら継続ダメージ・MP回復停止・紫の霧。討伐による恒久解除は深海圧が対象。酸素管理は別に残る。

## 3. クジラの戦闘と報酬

濃青の腹、とげのある紫の外装。建物より大きなシルエットにしつつ、実寸・当たり判定・旋回時の尾の軌道・攻撃予告範囲を提出する。新しい戦闘区域は直径104ブロックで、最低41ブロックの高さを連続して確保している。旧セーブでボスのサイズが収まらない場合は、出現処理で要対応。収まらなければ生成設定を変える前に相談する。

[DeepSeaCity](../../src/main/java/dev/solarion/DeepSeaCity.java) の既存メソッドと、今後サーバー側で必要な呼び出しを示す。city.boss() は登録UUID、city.home() と area.boss() は座標。

| タイミング | 基盤との接続 |
|---|---|
| 初出現・復活 | DORMANT または REVIVING でのみ候補を作る。サーバーで実体の追加に成功したら city.spawn(id, pos) を呼ぶ。これは状態登録のみ。登録失敗時はその候補だけを取り消す。チャンク未読込で実体が見えなくても再生成しない |
| 戦闘 | ACTIVE の移動前に city.allowed(id, destination) を確認。判定は1点なので体積・突進経路・地形衝突も確認する。旋回中の壁抜けに注意 |
| 帰還 | 区域を出た登録 Mob は基盤が標的と経路を解除し RETURNING にする。自発的に戻す場合は city.requestReturn(id)。この間 allowed は常に false。攻撃を中止し、専用の帰還処理で home() へ泳ぐ |
| 仕切り直し | city.reset(id) で RESETTING。攻撃予告、残存判定、参加記録などを整理し、区域内に戻ってから city.ready(id, pos) で ACTIVE に復帰。帰還中の死亡を防ぐ方針も接続時に決める |
| 討伐 | 登録個体の死亡が確定した時だけ city.defeat(id, participants) を一度呼ぶ。ACTIVE かつUUID一致で DEFEATED になり登録解除。消去・アンロードは討伐にしない |
| 再戦 | 明示的な city.revive() で DEFEATED → REVIVING。復活方法は未決定。時間経過で自動復活させない |

**参加者は呼び出し側で確定する。** defeat は渡された UUID を重複排除するが、参加資格は検証しない。観戦者や無関係なプレイヤーを含めず、貢献条件・途中離脱の扱いは実装前に決める。ダメージ記録や死亡イベントとの接続は未実装。

初回は won が直ちに有効になる。Navigation.tick → Underwater.rewards が配布を担当し、空き不足やオフラインなら保留する。claimed は受取済みの印。クジラから同じ報酬を直接落とさない。再戦用 rematch は現状空配列。

## 4. 装備・潜水艦の描画

- 初回個人報酬は防具4点と武器の計5点。頭 tide_helm は攻撃力、胴 tide_mail は最大HP、脚 tide_leggings はノックバック耐性、足 tide_fins は移動速度と泳速を上げる。各部位単独で有効。旧 tide_fins は足スロットを維持する。描画は textures/models/armor/tide_layer_1.png と tide_layer_2.png を使用。

- 武器は solarion:tide_blade。性能の参照元は solarion-ability-info.json。既存IDを維持し、モデルと動きだけを合わせる。
- SubmarineRenderer の前方はローカル +Z。sub_searchlight と sub_booster は [取付設定](../../src/main/resources/solarion-submarine-attachments.json) を参照。module(SubModules.Kind.LIGHT / BOOST) の有無と lit()・boosting() を使う。一人称は SubmarineHud の窓を塞がず、第三者視点で取付状態を判別できるようにする。
- 建材はライト照射時に SubSearchlight の遮蔽と面の明るさを確認。透明・発光材、クジラの予告、命中点は紫の霧の中と壁の裏からも確認する。輪郭はドットで読み取れるようにする。

## 5. 建築接続前の基盤検証記録と今後の確認手順

Forge 統合サーバーの新規通常ワールド（シード 49478）で一時的な検証コードを使用。再検証は38項目通過。以下は今回の観測値で、生成位置やドロップ数の保証ではない。

1. 深海を案内先に指定。中心 (392,−16,1160)、入口 (362,−16,1160) に生成。海面に移動しても未到着。入口まで潜ると到着・案内解除、ミニマップに「沈んだ都」を確認。
2. 海面で潜水艦にライトとブースターを装着し、Jで潜航、Wで東進、Uで点灯、Yで加速。約23ブロック前進。船内保護中に酸素を50から回復。初回は最大値300との完全一致で失敗し、再測定で48 tick 連続299/300を確認。Oの収納、模擬同乗者との共有、Hの作業台、降艦位置も確認。
3. 降艦後に体力20→19、MPは4のまま。水中で用意したドラウンド14体をプレイヤー由来のダメージで倒し、真珠7個を確認。実際のドロップを魔法作業台で加工。服用後の保護・水中呼吸・MP回復、期限を短縮した後の再曝露、商人の交換処理を確認。
4. ガーディアンを代役にして登録、重複拒否、区域外での帰還状態への移行を確認。帰還先への移動、リセット、討伐通知、再戦は検証側から操作。満杯時の保留、空き確保後の個人配布、装備性能、再戦時の重複防止、区域・報酬・取付品・収納の NBT 復元を確認。

**制作後に実物で再確認する項目**

- 新規生成と旧セーブの両方で、入口から戦闘区域まで潜水艦で往復する。建材の欠損、浮遊、空気漏れ、降艦先の閉塞、再読込時の重複を調べる。
- 専用の敵が対象区域にだけ出現することを確認。水中と陸上、区域内外、プレイヤー討伐と環境死で素材条件を比較する。
- クジラを境界まで誘導し、帰還・仕切り直し・再入場を確認する。戦闘中のチャンク再読込で増殖せず、実際の死亡で一度だけ討伐処理が走ることを確認する。
- 実プレイヤー複数人で参加者と非参加者を分け、満杯・再ログイン・再戦を試す。専用サーバーでも報酬と深海圧解除が個人別に維持されることを確認する。
