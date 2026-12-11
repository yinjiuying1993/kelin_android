# 刻灵 Android（`5_android`）

寄灵 Android 客户端工程。产品与契约权威在工作区 `0_kelin/`、`1_plan/`；本仓库只放 Android 源码、资源、客户端配置与测试。

施工计划：`../1_plan/v1_phases_android/`（任务号 `Axx-Txx`）。

日常命令与测试约定：[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)。

## 环境

- Android Studio / AGP 8.7.x
- JDK 17+（可用 Android Studio 自带 JBR）
- Android SDK Platform 35
- minSdk 28，targetSdk / compileSdk 35

本机 SDK 默认读取 `local.properties` 的 `sdk.dir`（已加入 `.gitignore`）。

## A0 基线

- `applicationId`：`com.kelin.app`
- UI：Jetpack Compose + Version Catalog（`gradle/libs.versions.toml`）
- 当前仅占位页，无业务 API
- JVM 单测：`SmokeTest` + `AppConfigTest` + `RoomSpiritDtoTest` + `MemoryFeedSettingsDtoTest`
- A1-T01：房间四件套 / 精灵公开 DTO（严格 JSON；拒 weather/layers/pending_sight/scholar_marks）
- A1-T02：记忆四类 / 找回仅 food / 投喂无 sight / 设置无 push·dnd·image_feed；旧枚举拒绝
- A1-T03：三类 bootstrap（无精灵 / 刚创建 / 完整用户）fixture 解码锁定；无 onboarding 第三态
- A2-T01：Mutation 信封 `resource+patch+events+quotas`；拒 `notification_actions`；null 字段不合入假默认
- A2-T02：`ClientSettlementBan` 锁定禁止本地结算 bond/hunger/mood/status/stage
- A2-T03：缓存优先 + bootstrap 单飞；失败保留旧快照；注销/换号不展示他号房间
- A2-T04：Feature 只读 SessionStore；聊天成功只把服务端 patch 交给 Store
- A2-T05：未知枚举可观测失败；迟到低版本 patch 拒绝并标 `needsBootstrapRefresh`
- A3-T01：去向展示映射 `lost > study > away > home`（只读；不按 elapsed 改态）
- A3-T02：饥饿/精力/心情（情绪标签）档位文案 + DesignTokens（暗色视觉系统）
- A3-T03：走丢态 → 找回入口；禁用普通聊天/知识情绪投喂；无死亡惩罚文案
- A3-T04：离线横幅「连不上，房间还在」；仍展示缓存快照；offline 非第五去向
- A3-T05：锁定禁止本地按 elapsed/18h/72h 改去向（仅服务端 patch）
- A4-T01：房间 Host + 主画布分层（背景/精灵/Dock/浮层）；无 weather/motion/light
- A4-T02：四件套字段只读绑定 SessionStore（阶段图/字条/文字状态；情绪标签待契约）
- A4-T03：房间 Host 空态/加载/错误/无网（缓存保留；「连不上，房间还在」）
- A4-T04：Dock/更多菜单只发 `RoomUserIntent`，不改 bond/hunger/status
- A4-T05：设计宽度策略（375–430 + Android 360/411；Host≤417、内容≤353）
- A5-T01：记忆列表 filter+cursor（四类型；禁 speech/sight；MemoryService + Feature 分页）
- A5-T02：记忆详情 Sheet（展示规则）；诊断日志不含正文 summary
- A5-T03：纠正/封存/删除/清空；稳定 `client_id`（MemoryClientIdStore）
- A5-T04：成功只合入服务端 patch（SessionPatchApplier；clear → clearsAllMemories）
- A5-T05：记忆空态/筛选空/离线与错误文案（MemoryErrorCopy + HostState）
- A5-T06：记忆 fixture 契约测试（list/mutation；禁 speech/sight；S5 SHA 待核实）
- A6-T01：成长 stage / stage_image_key 只读展示（图跟 key，标题跟 stage）
- A6-T02：五维/认知档只读（全量合入服务端事实；无滑条；SpiritPublic 尚无五维字段）
- A6-T03：禁止客户端推演阶段（bond/时间/付费/traits → stage 均 hard-fail）
- A6-T04：stage_image 资源键缺失/未知/无资产 → whelp 占位（不跟 stage 猜图）
- A6-T05：回归：Feature/VM 不改写成长字段（仅 SessionStore patch）
- A7-T01：口粮/知识/情绪投喂 + 配额只读展示（失败零正向；无 sight；禁本地 used+1）
- A7-T02：约定创建/改/完成/取消（稳定 client_id + spirit expected_version；完成禁本地 +bond）
- A7-T03：共学 create/session/answer/skip（无 complete；不本地算分/完整度/bond；合入 patch.pact）
- A7-T04：lost 口粮找回 POST /recall（仅 food；与 /feed 分离；无 sight_memory；成功只合 patch）
- A7-T05：文本聊天 + 消息缓存 + Session Overlay；生成中排队 ≤3；overlay 不上线/不进记忆列表
- A7-T06：ASR/TTS 互斥骨架；走丢停普通/语音陪聊；取消·过短·空识别不入队；TTS 只读已落库正文（真机待验）
- A8-T01：好友列表/添加/详情（公开称号·阶段·状态；邀请码去空格大写；禁填自己的码；不拉私人记忆）
- A8-T02：串门卡/字条只读；收件箱开放卡可回复；不改正文、不写入记忆
- A8-T03：七日鉴定资格只读；无资格明确空态；卡片冻结；补句不改五维/Top（草案，服务端尚无 GET /report）
- A9-T01：房间/聊天/记忆/鉴定读同一个 snapshot_version；过期 patch 四页都不动
- A9-T02：服务端错误码先变成 AppError，再出固定中文；不展示英文原因和 request id
- A9-T03：待发送队列按原 client_id 顺序重放；无 id 不自动发；中断的 in-flight 恢复后续发
- A9-T04：日志红线挡住 JWT、正文、音频路径和签名地址；正式代码不直接打 Log
- A10-T01：房间名录设置行去掉「通知」；见闻、勿扰、口癖、学者纹、旧见闻不出现在入口文案
- A10-T02：调试面板只在 DEBUG 构建出现，只显示 env；Release 宿主是空的，不能改五维或调用模型
- A10-T03：启动/孵化/房间/聊天/记忆手工验收清单在 `docs/MANUAL_ACCEPTANCE.md`，未勾选。当前包仍是占位页
- A10-T04：命令索引冻结为 `assembleDebug` + `testDebugUnitTest --no-daemon`。仪器测试未跑
- A3X-T01：传艺/问艺 DTO 与路径可严格解码（草案，无经评审的 V3 SHA）。未知键、未知可见性、未知评分会失败。不在客户端算段位或 +5/+10
- A3X-T02：传艺字段错误出中文提示；问艺已结束/没收下沿用原表。写操作的 client_id 按动作保留到成功
- A3X-T03：没有精灵不发传艺/问艺请求。无精灵与空列表分开，404 不能当成列表成功
- A3X-T04：技能列表用服务端 total_points。兑换差额是 max(0, 1000 - 总分)，不用单技能 points_to_next。失效游标清空后重拉一次
- A3X-T05：创建技能提交 title、keywords、description、reference_links 和 client_id。同一 id 同一内容得到同一技能；换内容冲突。成功前不换 id
- A3X-T06：技能详情、保存、公开/私密、删除。删除带 client_id 正文。删完重拉列表，不在本地改总分
- A3X-T07：自测先拿 ticket，再按句发送。请求只有 ticket 和 text。回复照服务端原文显示。过期凭证要重新开始
- A3X-T08：兑换只读 eligible、total_points、redeemed。联系客服跟着 eligible，不按分数改资格
- A3X-T11：问艺提交 client_id 和 text。匹配到就用返回的问题；没匹配上停住，不自动再提交、不换 client_id
- A3X-T12：最近三条走 `/ask/questions/recent`，不带游标。全部记录按 all/rated/unrated 分页，换筛选丢掉游标，不重排，列表项没有回合
- A3X-T13：问艺详情带完整回合。追问只提交 client_id 和 text，成功后再拉详情。已评价则不能再追问
- A3X-T14：评价只提交不满意、满意、非常满意和 client_id。重复评价沿用第一次，客户端不加分
- A3X-T15：精灵公开页只保留显示名、帮助次数和技能标题与等级。打开时用问艺记录里的精灵 id
- A3X-T20：传艺/问艺 1–10 步联调清单在 `docs/V3_MANUAL_ACCEPTANCE.md`，未勾选。当前包仍是占位页
- A3X-T21：传艺/问艺假服务只留在测试源码。预览和模拟器地址只在 Debug。主源码不调用 `/api/v1/v3/*`
- A5X-T01：桃花、紫微、起卦、塔罗共用一套提交状态机。等待和结果是两个阶段。未接真实接口
- A5X-T02：提交前只做本地校验。阳历日期、闰月、问题 1–200 字、两个 1–999 的数字。未接真实接口
- A5X-T03：没填好的内容不提交。审核没过时，问题和数字不变就沿用原来的 client_id
- A5X-T04：四个入口的记录互相分开。打开一条记录只用它自己的 id，找不到也不改查另一条
- A5X-T05：卦辞在第一个句号后换行，标点不动。动爻标题只在本地排成「动爻 一」到「动爻 六」
- A5X-T06：阳历不显示闰月。阴历只有这一年这个月真有闰月才能打开，年月一变就关掉。时刻写成「12时」，空列表是「还没有记录」
- A5X-T07：等待页只写「正在写」。排盘失败、抽牌失败、连不上各有一句，被拒绝的问题写「这句话不能发」且不能重试
- A5X-T08：问题和计数用同一段去掉首尾空白的文字。超过 200 码点计数变危险色，空白或超限都不能开始
- A5X-T09：巫师页只有桃花、紫微、求签、塔罗。没有精灵时四张卡都不能进。提交发现精灵不在，先回到这一页
- A5X-T10：结果页每段只用自己的正文，空段写「这次没有写出来」。打开旧记录直接进结果，不进等待页
- A5X-T11：记录主文字沿用已有摘要。旁边只显示设备时区的月和日，新的一条在上面
- A5X-T12：等待页没有返回。成功后换成结果页。侧滑或冲突离开时不记这条。从记录打开不经过等待页
- A5X-T13：历法、性别、时刻默认不选。填写不齐，或这次还在等待，开始按钮不可用。求签只留两个数
- A5X-T14：手机不排盘、不起卦、不抽牌。页面上不放十二宫、大运、体用、互卦、提示词和英文错误码
- A5X-T15：塔罗牌行按过去、现在、未来排列。牌名照原样，后面写正位或逆位。空牌名不借另一张
- A5X-T16：四条写入和列表、详情按现行夹具解码。未知键失败。紫微不能当成桃花。请求不带四柱、卦名或牌
- A5X-T17：排盘、起卦、抽牌、仍在处理、超时、限流和依赖不可用沿用原来的 client_id。内容不合法回到表单。坏游标丢掉后只重拉一次
- A5X-T18：四条写入、列表和详情走各自的路径。同一个 client_id 原样重放；换入口或改小时就冲突。列表不把别的入口混进来
- A5X-T19：没填好不调用服务。提交用当前表单和这次的 client_id。起卦失败后再试一次，还是同一份出生资料。阳历的闰月请求会记成否
- A5X-T20：记录列表按当前入口拉取。摘要和时间用服务端原文。空列表也算成功。坏游标丢掉后重拉第一页一次，再坏就停在这个错误。换入口不带上一个游标
- A5X-T21：打开一条记录时用列表上的入口决定读哪一种。详情带上服务端的创建时间。找不到时不拿另一条顶上。用错入口也不会借到另一种正文
- A5X-T22：结果页只排这一次读到的正文。空段显示「这次没有写出来」，不借下一段。紫微没有格局。求签的卦名、签级、动爻和塔罗牌名都用服务端原文。找不到时结果是空的
- A5X-T23：四条写入的等待时间是 120 秒。列表和详情是 15 秒。房间对话不在这张表里，也不使用 120 秒
- A5X-T24：记录行的主文用服务端摘要，日期只显示本地的月和日。空列表是「还没有记录」。时间读不出来时不编日期，也不改摘要
- A5X-T25：没开入口、表单没填好，都不发送。写入成功后打开这一次的详情。没有精灵时表单关掉，改过的出生资料不会再送出去。打开一条不存在的记录不写新的，也不关掉入口
- A5X-T26：记录列表每次带上条数。不写时是 30。小于 1 记成 1，大于 50 记成 50。翻页和换入口也带着这个条数
- A5X-T27：入口没开，或没有精灵把入口关掉之后，不拉记录。打开后再拉这一类，摘要和月日照原来的规则。点一条只读详情，不另写一次。别的入口的记录点不开
- A5X-T28：写入成功后，用服务端列表再拉一次这一类，摘要不在本地编。排盘失败时不拉列表。再试一次仍是同一个 client_id 和同一份出生资料，成功后才拉列表
- A5X-T29：求签和塔罗这句话不能发时，没有重试按钮，也不拉列表，入口还开着。同一句话再送仍用原来的 client_id。换了问题才用新的 client_id，成功后才拉列表
- A5X-T30：巫师页入口界面接上。标题是「巫师页」。四张卡是桃花、紫微、求签、塔罗，副文用已定的说明。没有精灵时显示「还没有精灵」，卡不能点。不放十二宫、大运这类标签。启动页先打开这一页。表单页还没接。未接真实网络
- A5X-T31：点开入口进入表单。桃花和紫微填历法、年月日、时刻、性别；阴历才有闰月开关。求签填两个数和问题。塔罗只填问题。没填好开始按钮不可用。返回回到入口。记录区先显示「还没有记录」。等待页还没接。未接真实网络
- A5X-T32：开始后进入等待页，没有返回。先显示「正在写」。连不上时显示「连不上，再试一次」，并给出「再试一次」。结果页还没接。真联网还没挂，先用未接线的本地占位服务
- A5X-T33：写入成功后打开结果页。各段只显示自己的正文，空段是「这次没有写出来」。返回回到表单。本地占位服务会给出样例正文，仍不是真联网
- A5X-T34：表单下方显示这一类的记录。摘要用服务端原文，日期只显示本地月日。空列表是「还没有记录」。点一条只读详情进结果页，不另写一次。从结果返回会再拉一次列表
- A5X-T35：对照 iOS 接上 LiveWizardService 与 KelinApiClient。走 `/api/v1`，带 Bearer 和 X-Request-ID。写入 120 秒，列表和详情 15 秒。业务错误只看 error.code。启动页仍用本地占位服务，等有会话令牌再挂上去
- A15-T02：传艺 Compose 页替换 `RoomTab.CRAFT` 占位；主页总蕴/列表/空态/错误重试、新增传艺、详情保存·公开私密·删除、自测、兑换只读资格。积分/阶位/可见性/兑付仍只合服务端事实；写操作保留 `client_id`

## 配置（A0-T02）

| 键 | 说明 |
| :--- | :--- |
| `API_BASE_URL` | FastAPI 根，例如模拟器访问本机 `http://10.0.2.2:8000` |
| `SUPABASE_URL` | Supabase 项目 URL（仅 Auth） |
| `SUPABASE_ANON_KEY` | Supabase anon key |
| `APP_ENV` | `dev` 或 `prod` |

1. 复制 `secrets.properties.example` → `secrets.properties`（已 gitignore，禁止提交密钥）。
2. Debug：无 `secrets.properties` 时使用本地占位默认值，App 可启动；**不会**用空字符串发起业务请求（后续网络层必须先拿到校验通过的 `AppConfig`）。
3. Release：不注入默认密钥。缺项、空串或仍含 `REPLACE_WITH_` 时，`AppConfig` 校验失败，进入**配置错误页**，禁止继续请求。

策略代码：`app/src/main/java/com/kelin/app/config/AppConfig.kt`。

## 构建与测试

本阶段命令索引只保留实际跑过的这一条。在 `5_android/` 下执行：

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:GRADLE_USER_HOME = "$env:USERPROFILE\.gradle"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon
```

`connectedDebugAndroidTest` 没有跑过。`assembleRelease` 只在 A0-T02 跑过一次，不在本索引里。`gradle/wrapper/gradle-wrapper.properties` 默认使用腾讯云 Gradle 镜像。

### 验证记录

```text
A0-T01: .\gradlew.bat :app:assembleDebug --no-daemon → BUILD SUCCESSFUL, 退出码 0
A0-T02: .\gradlew.bat :app:assembleDebug :app:assembleRelease --no-daemon → BUILD SUCCESSFUL, 退出码 0
A0-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A1-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
  S1 SHA: b2983c42…；fixture manifest: 6c231c2e…（现行 room/spirit 形状）
A1-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A1-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
  bootstrap fixtures: no_spirit|just_created|full_user；SHA 见 ContractVersions
A2-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A2-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A2-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A2-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A2-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A4-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A4-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A4-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A4-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A4-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5-T06: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A6-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A6-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A6-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A6-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A6-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A7-T06: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A8-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A8-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A8-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A9-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A9-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A9-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A9-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A10-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A10-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A10-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A10-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T06: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T07: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T08: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T11: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T12: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T13: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T14: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T15: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T20: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A3X-T21: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T01: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T02: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T03: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T04: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T05: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T06: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T07: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T08: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T09: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T10: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T11: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T12: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T13: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T14: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T15: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T16: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T17: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T18: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T19: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T20: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T21: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T22: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T23: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T24: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T25: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T26: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T27: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T28: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T29: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T30: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T31: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T32: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T33: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T34: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A5X-T35: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon → BUILD SUCCESSFUL, 退出码 0
A15-T02: ./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon → 本 Cloud VM 无 Android SDK（缺 sdk.dir / ANDROID_HOME），未能完成；已新增 CraftHomePresentationTest + TeachSkillFormModelTest
```

