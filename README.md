# ShinMineCart

Minecraft 1.21.1 / NeoForge 向けの高速トロッコ Mod です。パワードレールと燃料は不要で、バニラレール上を走行します。初期は手動マスコンで、Ctrl で自動巡航へ切り替えます。バニラのトロッコ挙動は変更しません。

## 必要環境

- Minecraft 1.21.1
- NeoForge 21.1.268 以降（21.1 系）
- Java 21

## 導入手順

1. [NeoForge 1.21.1](https://projects.neoforged.net/neoforged/neoforge) をクライアントおよび Dedicated Server に入れます。
2. `build/libs/shinminecart-1.0.0.jar` を `mods` フォルダへ入れます。
3. クライアントとサーバーの両方に同じ JAR を入れてください。
4. クリエイティブタブ `ShinMineCart` から Shinトロッコ・留置線レール・駅用レール・呼び出しブロックを入手します。
5. レール上で Shinトロッコを使うと設置されます。設置直後と乗車直後は手動で、マスコンと速度は 0 です。

Dedicated Server では同じ JAR を `mods` に置き、サーバーを起動してください。クライアント専用クラスはサーバー側から参照しません。

## 操作

- 乗車: トロッコを右クリック（1両あたり乗員は1人まで）
- 降車: スニーク
- 乗車直後は手動で、マスコンは必ず 0 です。乗車前に押していた W/S はマスコンに入りません（一度離してから操作）
- 乗車中に Ctrl で手動と自動巡航を切り替えます
- 自動巡航: 乗車中は自動加速し、最高速到達後は巡航します
- 手動: 左側にマスコン GUI が出ます。W/S で段操作です（0 → 2 → 4 → 以降 8 blocks/s 刻み）
- 運転操作は編成の先端と終端だけです。中間車はマスコンと速度の表示のみで、操作はできません
- 正面（進行方向）は金色マーカー、HUD の進行表示、粒子で示します
- R でリバースします。速度が 1 blocks/s 以下のときだけ切り替えできます
- 乗車中に別の Shinトロッコを右クリックすると連結または解除します。最大 12 両です
- スニーク右クリックでも、その車両の連結を外せます
- Ctrl と R は操作設定の ShinMineCart から変更できます
- 乗車中にスペースを押している間は緊急停止し、急減速します
- 降車後は短い惰性のあと減速して停止します
- 進行方向の未作動パワードレールを停車指標として、HUD におおよその距離を表示します

## 留置線・駅・呼び出し

- **留置線レール**（青枕木）: 車庫用レール。ここにある停止中の空車 Shinトロッコが呼び出し対象です
- **駅用レール**（黄枕木）: 呼び出し先の着線レール
- **呼び出しブロック**: 右クリック、またはレッドストーン信号の立ち上がりで作動します
  - 半径 16 ブロック内の最寄り・空き駅用レールを探します
  - 半径 64 ブロック内の留置線上にある停止中・空車 Shinトロッコを駅へ呼び出します
  - **連結編成**も一括対象です。両数ぶんの連続した空き駅用レールが必要です
  - 状態表示: 青=待機 / 緑=呼び出し中 / 黄=出庫・移動中 / 赤=使用不可（対象なし）
- **留置線への帰還**
  - スニーク右クリックで、駅にいる未使用トロッコ（連結編成含む）を留置線へ戻します
  - 駅用レール上で空車・停止のまま約 1 分放置すると自動帰還します（`autoReturnEnabled` / `autoReturnSeconds`）
  - 帰還先は呼び出し元の留置線を優先し、使えない場合は最寄りの空き留置線です（編成両数ぶんの連続レールが必要）

### 追加レシピ

| 成果物 | レシピ |
| --- | --- |
| 留置線レール x16 | 鉄 / 棒+青染料+棒 / 鉄 |
| 駅用レール x16 | 鉄 / 棒+黄染料+棒 / 鉄 |
| 呼び出しブロック | 鉄 8 + 中央レッドストーン |
| Shinトロッコ | 鉄 U 字 + 中央バニラトロッコ |

## 設定

初回起動後に次のファイルが作られます。

- サーバー: `config/shinminecart-server.toml`
- クライアント: `config/shinminecart-client.toml`

Dedicated Server ではサーバー設定が権威です。

### サーバー設定

| キー | 初期値 | 説明 |
| --- | --- | --- |
| maxSpeed | 256.0 | 最高速度 (blocks/s) |
| acceleration | 8.0 | 加速度 (blocks/s²) |
| emptyCartDeceleration | 4.0 | 空車減速度 (blocks/s²) |
| occupiedOnly | true | 乗車中のみ自動加速 |
| emergencyDeceleration | 64.0 | 緊急停止の減速度 (blocks/s²) |
| substepDistance | 0.25 | 高速移動のサブステップ距離 |
| maxSubsteps | 64 | 1 tick あたりの最大サブステップ |
| collisionDetection | true | 掃引衝突判定 |
| railFollowing | true | レール形状追従 |
| curveSpeedLimit | true | カーブの速度制限。坂には適用しません |
| preventUnloadedChunkEntry | true | 未ロードチャンク手前で停止 |
| stopMarkerEnabled | true | 未作動パワードレールを停車指標にする |
| stopMarkerLookAhead | 128.0 | 停車指標の先読み距離 (blocks) |
| autoReturnEnabled | true | 駅で未使用のまま放置したら自動帰還する |
| autoReturnSeconds | 60 | 自動帰還までの秒数 |

### クライアント設定

| キー | 初期値 | 説明 |
| --- | --- | --- |
| hudEnabled | true | HUD 表示 |
| hudScale | 1.0 | HUD 倍率 |
| hudPosition | BOTTOM_RIGHT | HUD 位置 |
| speedUnit | BLOCKS_PER_SECOND | `BLOCKS_PER_SECOND` または `KILOMETERS_PER_HOUR` |
| particlesEnabled | true | 乗車中の粒子 |

HUD 位置は `BOTTOM_RIGHT` / `BOTTOM_LEFT` / `TOP_RIGHT` / `TOP_LEFT` です。

## ビルド

Windows:

```bat
build.bat
```

直接実行する場合:

```bat
.\gradlew.bat build
```

成果物は `build/libs/shinminecart-1.0.0.jar` です。

## GitHub Release

`.github/workflows/release.yml` がビルドした jar を Release に添付します。

- Actions の **Release** で **Run workflow** を押し、タグ名（例: `v1.0.0`）を指定する
- タグを push しても同じ Release が走る

手動実行時は指定タグが作成され、そのタグに Release が作られます。

Actions のタグ入力欄は、この workflow がデフォルトブランチに載ったあとに表示されます。

開発起動:

```bat
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat runGameTestServer
```

## 動作確認

実施済み:

- `.\gradlew.bat build` 成功
- GameTest（登録、設置、自動加速、手動停止、マスコン加速、緊急停止、複数台生成、坂登坂、坂降坂、リバース、連結、乗車マスコン0、中間車操作不可、停車指標、呼び出し、連結呼び出し、留置帰還）
- Dedicated Server 起動と Mod 登録、クライアント専用クラス非ロード

未検証:

- クライアント実機での HUD、粒子、効果音、移動同期
- 256 blocks/s 到達
- カーブ、坂道、ブロック衝突、チャンク境界の実プレイ

## 既知の制限

- 未ロードチャンクへは入らず、手前で減速停止します。強制チャンクロードはしません。
- 急カーブでは速度を落としますが、下限 48 blocks/s は維持します。
- レール上では坂の支持ブロック衝突を無視し、レール座標を優先します。
- 停車指標は未作動パワードレールまでの概算距離です。自動停車はしません。
- 連結は Shinトロッコ同士だけです。最大 12 両です。
- 初期版の見た目はバニラトロッコのモデルとアイテムテクスチャを流用しています。
- 256 blocks/s は 12.8 blocks/tick です。視認と補間には限界があります。
