package com.kelin.app.feature.launch

/** Mirrors iOS `ConsentDocuments.swift` and `LegalCopy` in `ConsentDocumentSheet.swift`. */
internal object ConsentDocuments {
    const val CURRENT_VERSION: String = "2026-11-12"

    fun defaultHatchDocuments(): HatchDocuments = HatchDocuments(
        aiDisclosureVersion = CURRENT_VERSION,
        userTerms = HatchDocument(
            version = CURRENT_VERSION,
            body = LegalCopy.userAgreement.joinToString("\n\n") { it.text },
        ),
        dataNotice = HatchDocument(
            version = CURRENT_VERSION,
            body = LegalCopy.privacyPolicy.joinToString("\n\n") { it.text },
        ),
    )
}

internal enum class ConsentDocumentKind(val title: String) {
    USER_AGREEMENT("用户协议"),
    PRIVACY_POLICY("隐私政策"),
    ;

    val blocks: List<LegalBlock>
        get() = when (this) {
            USER_AGREEMENT -> LegalCopy.userAgreement
            PRIVACY_POLICY -> LegalCopy.privacyPolicy
        }
}

internal sealed interface LegalBlock {
    val text: String

    data class Heading(override val text: String) : LegalBlock
    data class Paragraph(override val text: String) : LegalBlock
}

internal object LegalCopy {
    val userAgreement: List<LegalBlock> = listOf(
        LegalBlock.Paragraph("欢迎使用寄灵。寄灵是一款人工智能陪伴产品。你孵化并相处的精灵，会记住你们的对话，并把这些相处表现在它的语言、房间和外形上。"),
        LegalBlock.Paragraph("本协议由你与寄灵的个人开发者订立。寄灵由个人独立开发，没有公司主体。你勾选「我已阅读并同意《用户协议》和《隐私政策》」并开始孵化，即表示你已阅读并同意本协议和《隐私政策》。"),
        LegalBlock.Heading("1. 它是人工智能"),
        LegalBlock.Paragraph("精灵不是真人，也不是你的朋友、医生、律师或理财顾问。它的回复由模型生成，可能过时、不完整或不正确。涉及健康、法律、投资或其他专业事项时，请向有资质的人求证。寄灵不会把这些回复写成可以照做的结论。"),
        LegalBlock.Heading("2. 账号"),
        LegalBlock.Paragraph("首次使用时，寄灵为你创建匿名账号，没有单独的登录页。未绑定邮箱或 Apple 账号时，卸掉 App 后无法找回这只精灵。设置中的绑定完成后，才可以用该身份找回。"),
        LegalBlock.Paragraph("每个账号同时只有一只精灵。蛋温选定后不能重选。"),
        LegalBlock.Heading("3. 服务内容"),
        LegalBlock.Paragraph("寄灵提供房间、文字和按住说话、记忆、投喂、共学、好友与串门、传艺、问艺、鉴定和设置。具体能力以当前版本实际提供的为准。"),
        LegalBlock.Paragraph("寄灵当前没有支付、商城或抽卡。成长不能购买。"),
        LegalBlock.Paragraph("精灵会在你离开后进入求知、串门或走丢等状态。这些状态不删除记忆。你可以用产品内的方式把它找回。"),
        LegalBlock.Heading("4. 你的内容"),
        LegalBlock.Paragraph("你输入的文字、语音转写、投喂的知识和意见箱内容，由你自行负责。你保留对自己内容的权利，并许可寄灵在提供本服务所必需的范围内存储、展示和处理这些内容，包括用来形成这只精灵的记忆、性格和回复。"),
        LegalBlock.Paragraph("你的私人房间对话和私人记忆不会交给问艺里的其他用户，也不会放进串门明信片。问艺只使用已公开的技艺。明信片只使用公开称号和形态。"),
        LegalBlock.Heading("5. 使用规范"),
        LegalBlock.Paragraph("你不得利用寄灵从事违法活动，不得输入或索取侵害他人、危害安全的内容。寄灵可以对这类内容拒绝回复、拒绝保存或拒绝提交。被拒绝时，界面提示「这句话不能发」。"),
        LegalBlock.Paragraph("你不得攻击服务、绕过限制，或把寄灵用于自动批量调用。"),
        LegalBlock.Heading("6. 记忆与删除"),
        LegalBlock.Paragraph("你可以在记忆中心查看、纠正、封存或删除记忆，也可以清除全部记忆。封存或删除后，该记忆不再用于生成回复。"),
        LegalBlock.Paragraph("你可以在设置中注销数据。注销会删除这只精灵的记忆、消息和关系，且不能恢复。匿名账号注销后无法找回。"),
        LegalBlock.Heading("7. 服务变更与中断"),
        LegalBlock.Paragraph("寄灵可以因维护、故障、模型或网络服务不可用而暂停部分功能。协议如有实质变更，会更新版本日期，并在你下次开始孵化或查看设置中的协议时展示新版本。继续使用即表示你同意新版本。若你不同意，请停止使用并注销数据。"),
        LegalBlock.Heading("8. 责任边界"),
        LegalBlock.Paragraph("在法律允许的范围内，寄灵对模型生成内容的准确性、精灵状态的连续在线，以及因你违反本协议造成的损失不承担责任。法律另有强制性规定的，从其规定。"),
        LegalBlock.Heading("9. 联系"),
        LegalBlock.Paragraph("对本协议有疑问，请在设置的「意见箱」里留言。"),
    )

    val privacyPolicy: List<LegalBlock> = listOf(
        LegalBlock.Paragraph("寄灵由个人开发者独立提供，没有公司名称和注册地址。本政策说明寄灵处理哪些信息、用来做什么，以及你可以如何管理。对本政策有疑问，请在设置的「意见箱」里留言。"),
        LegalBlock.Paragraph("寄灵面向 18 岁以上的人。未满 18 岁的人请不要使用。"),
        LegalBlock.Heading("1. 我们处理的信息"),
        LegalBlock.Paragraph("匿名账号标识。首次打开，用来恢复你的精灵和设置。"),
        LegalBlock.Paragraph("邮箱或 Apple 账号标识。仅在你主动绑定时，用来在换机后找回这只精灵。"),
        LegalBlock.Paragraph("精灵资料。选蛋、改名、成长时产生，用来显示房间、称号、邀请码和形态。"),
        LegalBlock.Paragraph("文字对话、问艺、传艺和意见。你发送时产生，用来生成回复、保存这场对话、接收意见。"),
        LegalBlock.Paragraph("语音。你按住说话时产生，转成文字后按文字对话处理。不把录音做成你的声纹库。"),
        LegalBlock.Paragraph("记忆。从对话和投喂中提取，让精灵记住称呼、偏好、知识和约定。"),
        LegalBlock.Paragraph("城市级位置与天气开关。你打开「定位天气」时产生，让精灵感知当前城市的天气。精确坐标不写入对话，也不交给其他用户。"),
        LegalBlock.Paragraph("相册写入。你保存鉴定图片时产生，把图片写入你的相册。寄灵不读取相册里的其他照片。"),
        LegalBlock.Paragraph("麦克风。你按住说话时使用，仅在这一次录音中使用。"),
        LegalBlock.Paragraph("设备与请求记录。调用接口时产生，用来排查故障。包含请求编号、接口结果和时间，不包含你的对话正文。"),
        LegalBlock.Paragraph("寄灵不读取通讯录。串门和问艺不传递私人对话、私人记忆、照片和精确位置。"),
        LegalBlock.Heading("2. 权限"),
        LegalBlock.Paragraph("麦克风、定位和相册都在你使用对应功能时向系统申请。拒绝后，对应功能不可用，其余功能仍可使用。你可以在系统设置里关闭这些权限，也可以在寄灵设置里关闭定位天气、联网查询、自动语音播报和允许来访。"),
        LegalBlock.Heading("3. 委托处理"),
        LegalBlock.Paragraph("为完成功能，寄灵会把必要信息交给以下处理者："),
        LegalBlock.Paragraph("Supabase。账号登录与会话。"),
        LegalBlock.Paragraph("阿里云百炼。对话生成、语音转文字、语音播报、联网查询。"),
        LegalBlock.Paragraph("Apple。你主动使用的系统分享、Apple 账号绑定和系统权限。"),
        LegalBlock.Paragraph("意见箱内容只发送给寄灵的服务端，不进入模型记忆，也不用于训练一只新的精灵。对话和语音会交给上面的模型服务，用于生成这一次的回复和这只精灵的记忆。"),
        LegalBlock.Heading("4. 保存与删除"),
        LegalBlock.Paragraph("信息保存在提供服务所需的期间。你可以在记忆中心纠正、封存、删除单条记忆，或清除全部记忆。也可以在设置中注销数据。注销开始后，这只精灵不再可用。"),
        LegalBlock.Paragraph("日志和备份的具体保留天数尚未最终确定。确定后更新本政策的版本日期。注销完成后，备份中的残留按该保留规则到期删除。"),
        LegalBlock.Heading("5. 你的权利"),
        LegalBlock.Paragraph("你可以通过产品内的记忆中心、设置和意见箱查看和更正精灵记忆，删除单条或清除全部记忆，注销当前数据，关闭定位、联网查询、语音播报和来访，并就本政策留言。"),
        LegalBlock.Paragraph("匿名账号在未绑定邮箱或 Apple 账号时，无法通过身份核验找回已删除的数据。"),
        LegalBlock.Heading("6. 政策变更"),
        LegalBlock.Paragraph("本政策变更时，会更新版本日期，并在启动页勾选处和设置页的「隐私政策」中展示新版本。"),
    )
}
