# 传艺 / 问艺联调清单（A3X-T20）

本清单未勾选，也不是阶段通过。当前 Debug 包打开后是占位页「刻灵 Android · dev」，传艺和问艺还没有界面，这十步现在不能在这台包上点通。勾选必须等界面接到启动页之后，由人用真机和本机 API 做，并记下 `request_id`。

JVM 单测不能代替本清单。V3 OpenAPI SHA 仍未评审。`4_server/docs/v3-ios-integration.md` 开头的指纹不是本清单的契约锁。

开始前：重启 api 和 worker。准备两只已有精灵的账号。不要调用 `/api/v1/v3/*`，也不要调用 `/api/v1/ops/craft-redeem`。失败只回传 HTTP 状态、`error.code`、`request_id` 和路径，不回传正文或 token。客户端不加 5 分或 10 分。

## 1. 空列表

- [ ] 已有精灵后，`GET /craft/skills` 是空列表，总分 0
- [ ] 没有精灵时不发这个请求

## 2. 创建

- [ ] `POST /craft/skills` 创建成功
- [ ] 同一 `client_id`、同一内容再发一次，技能 `id` 不变
- [ ] 同一 `client_id` 换内容是 409 `IDEMPOTENCY_CONFLICT`

## 3. 保存

- [ ] 列表和详情能看到刚创建的技能
- [ ] `PATCH` 保存后 `id` 不变

## 4. 自测

- [ ] 开始自测拿到 ticket，再发一句
- [ ] 回复照服务端原文显示。没配真实模型时服务端是「自测回复」，这句不是客户端写死的成功文案
- [ ] 自测不进问艺记录，也不加分

## 5. 提问

- [ ] 另一个已有精灵的账号 `POST /ask/questions`
- [ ] 匹配成功时 `matched` 为 true，`spirit_name` 是对方精灵名
- [ ] 问自己的精灵不另造错误码

## 6. 记录、追问、评分

- [ ] 最近三条不带游标，最多三条，顺序保持服务端
- [ ] 全部记录、详情、追问都能走通
- [ ] 评分只提交不满意、满意或非常满意
- [ ] 再评一次仍是第一次的等级

## 7. 分数与帮助次数

- [ ] 确认 worker 在跑之后，再拉主人技能列表、`GET /craft/redeem`、`GET /ask/helped`
- [ ] 满意一次后，总分是 5，帮助次数是 1。这个数来自服务端，不是客户端加的
- [ ] worker 停着时，评价可以成功，分数可以暂时不变。不要在客户端把分数改成 5

## 8. 公开页

- [ ] 提问者用问艺记录里的精灵 id 拉 `GET /spirits/{spirit_id}/public`
- [ ] 能看到技能标题和等级，看不到正文、邀请码或积分

## 9. 私密后再问

`4_server/docs/v3-ios-integration.md` 第 9 步和当前服务端是：匹配不到公开技能时落到官方精灵，`matched` 为 true，`spirit_name` 是「官方精灵」，`skill_title` 是「万能应答」。`3_ios/docs/V3-INTEGRATION-PLAN.md` 第 6 节的表仍写 `matched false`、`question null`。勾选前记下当场的 `matched`、`spirit_name`、`skill_title` 和 `request_id`。不要按计划表改客户端。

- [ ] 主人把技能设为私密
- [ ] 再提问，并记下上面四个字段

## 10. 删除

- [ ] 删除后主人列表为空
- [ ] 公开页 `skills` 为空，帮助次数还在
