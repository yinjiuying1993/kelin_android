# 刻灵 Android 开发说明

面向 `5_android/` 日常构建与测试。施工任务见 `../../1_plan/v1_phases_android/`。

## 环境变量（Windows）

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:GRADLE_USER_HOME = "$env:USERPROFILE\.gradle"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
```

`local.properties` 的 `sdk.dir` 指向本机 SDK，勿提交。

## 命令索引

均在仓库根目录 `5_android/` 执行。本阶段只冻结这一条：

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:GRADLE_USER_HOME = "$env:USERPROFILE\.gradle"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon
```

`sdk.dir` 在 `local.properties`。`connectedDebugAndroidTest` 没有跑过，不能写成通过。`assembleRelease` 只在 A0-T02 的记录里出现过一次。

模拟器或真机 UI 验收由人工执行，不得虚构。清单见 [MANUAL_ACCEPTANCE.md](MANUAL_ACCEPTANCE.md)，目前全部未勾选。

## 配置

见根目录 `README.md` 与 `secrets.properties.example`。

## 传艺 / 问艺实现清单（A3X-T21）

- [x] DTO 与路径可严格解码。未知键失败
- [x] 传艺、问艺服务接口在主源码。假服务只在测试源码
- [x] `ASK_CLOSED`、`MODERATION_REJECTED` 和 `client_id` 重放
- [x] 列表游标、追问、评价、公开页使用问艺记录里的精灵 id
- [x] 主源码不调用 `/api/v1/v3/*`。Release 配置不写联调 IP。预览只在 Debug
- [ ] 联调清单人工验收（真机 + 本机 API，记录 `request_id`）
- [x] A15-T02：传艺 Compose 宿主已接 `RoomTab.CRAFT`（需传入 `craftClient` / `CraftBundle`）。积分与兑付仍只读服务端

当前包启动页在样例环境下仍可能是占位；传艺 Tab 在接入 `craftClient` 后可用。`GET /ask/helped` 没有界面。第 9 步以当场响应为准，不在这里勾选。

## 验证记录

```text
A0-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
A1-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomSpiritDtoTest；契约指纹见 ContractVersions
A1-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryFeedSettingsDtoTest（记忆/找回/投喂/设置）
A1-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 BootstrapContractTest；三类 bootstrap fixture 已锁
A2-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 SessionPatchEnvelopeTest（patch 合入 / 拒 notification_actions）
A2-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 ClientSettlementBanTest（本地 +1 羁绊等必须失败）
A2-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 BootstrapSessionTest（缓存优先 / 单飞 / 失败保留 / 换号隔离）
A2-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 FeatureSessionReadOnlyTest（同 snapshot_version / 只交 patch）
A2-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 UnknownEnumAndStalePatchTest（未知枚举失败 / 迟到 patch 拒绝并刷新）
A3-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomPresenceRulesTest（lost>study>away>home 只读映射）
A3-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 VitalityDisplayRulesTest + DesignTokensTest（档位文案 / 视觉 Token）
A3-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 LostPresentationRulesTest（走丢→找回 / 禁聊天 / 无惩罚文案）
A3-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 OfflinePresentationRulesTest（离线横幅 / 缓存快照仍显示）
A3-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 PresenceSettlementBanTest（禁止本地 elapsed 改去向）
A4-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomHostCanvasTest（Host 分层 / 禁 weather·motion·light）
A4-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomFourPieceBindingTest（四件套绑定 SessionStore / patch 同步）
A4-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomHostStateRulesTest（空态/加载/错误/无网）
A4-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RoomDockMoreMenuTest（Dock/更多菜单只发意图）
A4-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 KelinWidthRulesTest（375–430 / 360·411 宽度策略）
A5-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryListServiceTest（filter+cursor / 禁 speech·sight / fixture 分页）
A5-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryDetailSheetTest（详情展示 / 诊断日志不含 summary）
A5-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryMutationServiceTest（纠正/封存/删除/清空 + 稳定 client_id）
A5-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryPatchApplyTest（成功只合 SessionStore patch / clear / stale）
A5-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryEmptyErrorCopyTest（空态/筛选空/离线/ErrorCopy）
A5-T06: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 MemoryContractTest（list/mutation fixture 契约；S5 SHA 待核实）
A6-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 GrowthStageDisplayTest（stage/stage_image_key 只读；图不跟 stage 枚举推演）
A6-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 GrowthTraitsDisplayTest（五维档/认知档只读；禁本地加减）
A6-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 GrowthStageDerivationBanTest（禁 bond/时间/付费/traits 推阶段）
A6-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 GrowthResourcePlaceholderTest（缺失/未知/无资产 → whelp 占位）
A6-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 GrowthValueImmutabilityTest（Feature/VM 不改写成长字段）
A7-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 QuotaPresentationRulesTest / FeedSubmissionRulesTest / FeedServiceTest / FeedPatchApplyTest
  （口粮·知识·情绪投喂 + 配额只读；失败零正向；无 sight）
A7-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 PromiseSubmissionRulesTest / PromiseServiceTest / PromisePatchApplyTest
  （约定创建/改/完成/取消；expected_version=spirit.version；禁本地 +bond）
A7-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 PactSubmissionRulesTest / PactServiceTest / PactPatchApplyTest
  （共学 create/session/answer/skip；无 complete；合入 patch.pact；禁本地算分）
A7-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 RecallSubmissionRulesTest / RecallServiceTest / RecallPatchApplyTest
  （lost 口粮找回 POST /recall；与 /feed 分离；无 sight_memory）
A7-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 ChatRulesTest / ChatServiceTest / ChatPatchApplyTest
  （文本聊天·消息缓存·Session Overlay；排队≤3；overlay 不上线/不进记忆）
A7-T06: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 VoiceRulesTest / AudioSessionCoordinatorTest / ChatVoiceLostTest
  （走丢不陪聊；ASR 进同一队列；取消/过短/空识别不入队；TTS 只读已落库；录音与播放互斥）
  真机待验：按住录音、上滑取消、短按、空识别、TTS 与录音抢占、走丢无麦克风入口。本机未接 AudioRecord。
A8-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 FriendRulesTest / FriendServiceTest / FriendPatchApplyTest
  （好友列表·添加·公开详情；邀请码去空格大写；禁自己的码；不写记忆。S8 SHA 未锁，fixture 为草案）
A8-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 VisitCardRulesTest / VisitCardServiceTest / VisitCardReadReplyTest
  （串门卡列表·只读字条·收件箱回复；发件箱不可回；不写记忆。未做上传）
A8-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 ReportRulesTest / ReportServiceTest / ReportEligibilityTest
  （无资格空态写出剩余天数和轮次；失效记忆不回显正文；补句不改冻结卡。GET /report 草案，SHA 未锁）
A9-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 SnapshotVersionConsistencyTest
  （房间/聊天/记忆/鉴定同一 snapshot_version；成功 patch 一起前进，过期 patch 一起停在当前版）
A9-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 ApiErrorCopyTest
  （已知错误码 → AppError → 中文；配额看 quota；无独立文案的码走「请稍后再试。」；不露出英文 message / request id）
A9-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 SyncCoordinatorTest
  （FIFO 重放同一 client_id；无 id 跳过；永久失败留着手动再试；更早的未到期失败挡住后面；in-flight 中断后接着发。队列仍是进程内存储）
A9-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 LogRedlineTest
  （JWT / Bearer / 正文 / 音频路径 / 签名地址不能进日志；记忆详情日志不含 summary；main 源码没有 Log、println、System.out、Timber）
A10-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 LegacyEntryRemovalTest
  （设置行改为「播报 · 数据管理」；投喂四类、记忆四类、找回只有口粮；字符串字面量不再出现见闻/通知/勿扰/口癖/学者纹。聊天 context.weather 仍按现行契约发送）
A10-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 DebugPanelGateTest
  （DEBUG 只显示 env；像 JWT 的环境值不显示；Release 的 DebugPanelHost 是空实现，没有调试文案，也不提供改五维/见闻/百炼按钮）
A10-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 ManualAcceptanceChecklistTest
  （docs/MANUAL_ACCEPTANCE.md 含启动/孵化/房间/聊天/记忆，复选框未勾。当前 Debug 包仍是占位页，清单不是设备验收通过）
A10-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CommandIndexFreezeTest
  （命令索引只留 .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon。仪器测试未跑；assembleRelease 不在索引里）
A3X-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftAskDtoTest
  （传艺/问艺 DTO 与已挂路由；未知键失败。服务端 schema 仍是草案，无经评审 SHA。结论：Mock完成-契约阻塞）
A3X-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 V3ErrorAndClientIdTest
  （title/keywords/detail/reference_links 出中文，不露出字段名；进行中且 retryable 才用同一 client_id 再试。client_id 仍是进程内存储）
A3X-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 V3SpiritGateTest
  （无精灵不发请求，列表停在「还传不了艺 / 还问不了艺」。有精灵才区分空列表与失败。未接界面）
A3X-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftListTest
  （列表与总蕴；差额只用 total_points。游标原样回传，INVALID_CURSOR 清空后重拉一次。段位只保存。未接界面。契约仍是草案）
A3X-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftCreateTest
  （创建请求字段与空字段提示。同一 client_id 同内容回放，换内容冲突。进行中重试不换 id。成功不改列表和会话。未接界面）
A3X-T06: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftDetailTest
  （详情、保存、可见性、带正文的删除。保存和可见性不改积分。删除后列表用下一次服务端总分。未接界面）
A3X-T07: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftSelfTestTest
  （开票无正文。回合只有 ticket 和 text。回复原样展示，不写死自测文案。404 清空凭证。未接界面）
A3X-T08: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 CraftRedeemTest
  （GET /craft/redeem 无正文。联系客服只看 eligible。已兑付即使分高也关闭。无打标路由。未接界面）
A3X-T11: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 AskMatchTest
  （POST /ask/questions 只有 client_id 和 text。匹配结果用返回的问题和回合。未匹配只提交一次。未接界面）
A3X-T12: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 AskHistoryTest
  （recent 最多三条且无游标。分页保持服务端顺序。换 view 丢掉游标。列表项没有 turns。未接界面）
A3X-T13: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 AskQuestionDetailTest
  （详情保留回合顺序。追问正文只有 client_id 和 text。成功后重拉详情。ASK_CLOSED 撤掉刚加上的那句。未接界面）
A3X-T14: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 AskReviewTest
  （评价正文只有 client_id 和等级。锁定的是返回的等级。重复评价仍是第一次。不加分。未接界面）
A3X-T15: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 AskSpiritProfileTest
  （公开页用 display_name、help_count 和技能标题与等级。空技能仍保留帮助次数。聊天只对别人的非官方精灵打开。未接界面）
A3X-T20: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 V3ManualAcceptanceChecklistTest
  （十步清单未勾选。不是阶段通过。第 9 步计划表与联调文档不一致，勾选前记下当场响应）
A3X-T21: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 V3ReleaseCleanupTest
  （假服务移出主源码。预览里的模拟器地址只在 Debug。Release 配置不写联调 IP。人工清单仍未勾选）
A5X-T01: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardSubmitTest
  （四入口各用各的 client_id。等待阶段没有结果 id。可重试的失败留在等待失败，不进结果页。未接真实接口）
A5X-T02: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardFormRulesTest
  （阳历非法日拒绝。2020 农历四月有闰月，1998 三月没有。问题按码点 1–200。数字 1–999。未接真实接口）
A5X-T03: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardDraftSubmitTest
  （不合格草稿不调用提交。审核拒绝后同一问题同一数字沿用 client_id。改问题或改数字才换新的。未接真实接口）
A5X-T04: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardReadingShelfTest
  （列表按入口分开。打开缺失记录只请求那一个 id。未接真实接口）
A5X-T05: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardVerseRulesTest
  （卦辞只在第一个句号后换行。空卦辞用占位。动爻一到六用本地标题。未接真实接口）
A5X-T06: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardLeapSwitchTest
  （阳历闰月固定为否。阴历只有真实闰月能打开，改月后关掉。时刻不加前导零。未接真实接口）
A5X-T07: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardWaitingCopyTest
  （等待页只有「正在写」。排盘、抽牌、连不上各一句并可重试。审核拒绝写「这句话不能发」，不放重试。未接真实接口）
A5X-T08: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardQuestionCounterTest
  （计数是去掉首尾空白后的码点，写成 3/200。超过 200 变危险色。空白或超限不能开始。未接真实接口）
A5X-T09: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardHubTest
  （入口只有四张卡。没有精灵时写「还没有精灵」且不能进入填写页。写入返回缺失后先回入口，精灵再次出现才能进。未接真实接口）
A5X-T10: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardResultRulesTest
  （桃花五段、紫微三段、求签签语与解签分开、塔罗三段。空段不借下一段。签级只认六档原文。打开记录不进等待页。未接真实接口）
A5X-T11: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardHistoryRulesTest
  （记录主文字沿用已有摘要。日期按给定时区只写月和日，不加年份。同一入口新的在上。未接真实接口）
A5X-T12: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryStackTest
  （成功用结果页换掉等待页。侧滑和冲突回到表单且不记这条。记录打开不经过等待页。精灵缺失时离开入口。未接真实接口）
A5X-T13: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardStartFormTest
  （历法、性别、时刻默认空。不齐或等待中不能开始。阳历闰月请求记成否。求签只收两个 1–999 的数。塔罗只认问题。未接真实接口）
A5X-T14: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardPageLimitsTest
  （手机不排盘、不起卦、不抽牌。巫师源码不写十二宫、大运、体用、互卦、提示词和英文错误码。未接真实接口）
A5X-T15: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardCardLineTest
  （牌行写成「现在  圣杯Ace · 逆位」。牌名不改写。空牌名用占位，不借另一张。按过去、现在、未来排。未接真实接口）
A5X-T16: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardDtoTest
  （字段按 schemas/wizard.py 和现行成功夹具。未知键失败。紫微多出的格局字段失败。牌序必须是 past、present、future。请求不带四柱、卦名或牌。未接界面）
A5X-T17: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardClientIdRulesTest
  （排盘、起卦、抽牌、处理中、429、503、超时沿用 client_id，间隔 500 毫秒。内容不合法回表单并丢掉 id。坏游标清空后只重拉一次。错误详情里的问题正文不进入错误对象。未接界面）
A5X-T18: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardServiceTest
  （四条写入、列表和详情按路径分开。同一 client_id 同一正文重放。换入口或改小时冲突。没有精灵不记这一次。列表丢掉别的入口。牌名照服务端原文。未接真实网络，未接界面）
A5X-T19: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardServiceSubmitterTest
  （不合格表单不调用服务。起卦失败后的再试一次沿用同一个 client_id 和同一份出生资料。阳历闰月请求记成否。塔罗只提交去掉空白后的问题。未接真实网络，未接界面）
A5X-T20: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardHistoryModelTest
  （空列表是成功。摘要和创建时间原样保留。下一页带上一次的游标。坏游标重拉第一页一次，再坏就停。换入口不带游标。第一页本身失败也只重拉一次。未接真实网络，未接界面）
A5X-T21: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardDetailModelTest
  （列表上的入口决定读桃花、紫微、求签还是塔罗。详情保留创建时间。找不到只请求这一次，不用另一条顶上。入口不对时两种正文都空。塔罗牌名照服务端原文，不从解释里拆。未接真实网络，未接界面）
A5X-T22: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardResultPresenterTest
  （结果段只取这一次的正文。空段不借下一段。紫微没有格局。求签卦名、签级、动爻和塔罗牌名不在客户端写死。解释为空时不把牌名填进去。详情失败时结果为空。未接真实网络，未接界面）
A5X-T23: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardTimeoutTest
  （桃花、紫微、求签、塔罗写入各 120 秒。列表和详情各 15 秒。房间对话不在这张表里，预算是 80 秒。未接真实网络，未接界面）
A5X-T24: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardHistoryLinesTest
  （摘要原样。日期只按给定时区显示月和日，不带年份。顺序保持服务端顺序。空列表是「还没有记录」。加载失败不说还没有记录。时间无法解析时日期留空。未接真实网络，未接界面）
A5X-T25: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryFlowTest
  （没开入口或表单不合格不调用服务。写入成功后打开这次的详情并排出正文。没有精灵时关掉入口，改过的出生资料不再发送。打开不存在的记录只读这一次，不写新的，也不关掉入口。未接真实网络，未接界面）
A5X-T26: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardPageLimitTest
  （列表默认 30 条。0 和负数收成 1，超过 50 收成 50。历史列表、翻页和换入口都带上收过的条数。未接真实网络，未接界面）
A5X-T27: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryHistoryTest
  （入口没开或已被没有精灵关掉时不拉列表。打开后只拉这一类，带 30 条。摘要和月日照旧。点开一条只读详情，不写新的。别的入口的记录不打开。空列表仍是「还没有记录」。未接真实网络，未接界面）
A5X-T28: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryRefreshTest
  （写入成功后打开详情，再按服务端列表刷新这一类。摘要不在本地编。排盘失败不拉列表。再试一次沿用同一个 client_id 和同一份出生资料，成功后才刷新。未接真实网络，未接界面）
A5X-T29: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryModerationTest
  （求签、塔罗审核拒绝不入库、不拉列表、不提供重试，入口保持打开。同一句话再送沿用 client_id。塔罗去掉首尾空白后仍算同一句。换问题用新的 client_id，成功后才刷新列表。未接真实网络，未接界面）
A5X-T30: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardHubScreenTest
  （对照 iOS WizardView 接入口页。标题与四张卡用 WizardHub 已定文案。没有精灵时显示「还没有精灵」且卡不可点。不放十二宫、大运、Motto。MainActivity 先打开这一页。表单、等待、结果页未接。未接真实网络）
A5X-T31: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardEntryFormScreenTest
  （对照 iOS 出生资料 / 求签 / 塔罗开始页。历法性别时刻默认不选。阴历才显示闰月，且当年月无闰月时开关不可用。问题占位与计数沿用 WizardFormRules。开始按钮文案对齐 iOS。返回关闭入口。记录区先空文案。等待页未接。未接真实网络）
A5X-T32: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardWaitingScreenTest
  （对照 iOS 等待页：无返回。文案与重试走 WizardSubmitRules。开始后进入等待并调用现有提交机。真联网未接，UnwiredWizardService 短暂停留后报 NetworkUnavailable，便于看见「正在写」和「再试一次」。结果页未接）
A5X-T33: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardResultScreenTest
  （对照 iOS 结果页。成功后进入结果，分段展示 WizardResultPresenter 的正文。空段不借下一段。返回回到表单。UnwiredWizardService 改为返回本地样例以便走通结果页，仍不是真联网）
A5X-T34: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 WizardFormHistoryScreenTest
  （表单进入时拉这一类记录。摘要与月日用 WizardHistoryLines。点一行只 openRecord，进结果页。结果返回后再拉一次。空列表仍是「还没有记录」。未接真实网络）
A5X-T35: assembleDebug + testDebugUnitTest → BUILD SUCCESSFUL, 退出码 0
  覆盖增加 LiveWizardServiceTest；依赖增加 okhttp / mockwebserver
  （对照 iOS APIWizardService。KelinApiClient 拼 `/api/v1`、Bearer、X-Request-ID，并按 WizardTimeouts 设超时。LiveWizardService 解码信封并用 ApiErrorMapper。空令牌不发请求。启动页仍默认 UnwiredWizardService，待会话令牌后再替换）
```
