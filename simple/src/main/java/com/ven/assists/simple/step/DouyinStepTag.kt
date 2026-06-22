package com.ven.assists.simple.step

/**
 * 抖音自动化流程步骤标签
 */
object DouyinStepTag {
    // 初始化
    const val INIT_CONFIG = 1000     // 初始化配置（从配置后台同步）
    
    // 启动与基础操作
    const val START = 1001           // 开始流程
    const val LAUNCH_DOUYIN = 1002  // 启动抖音
    const val CHECK_HOME = 1003      // 检查是否在首页

    // ==================== V2.0 关键词搜索流程 ====================

    // 搜索相关
    const val SEARCH_START = 1301     // 开始搜索（输入关键词）
    const val INPUT_KEYWORD = 1302    // 输入关键词
    const val CONFIRM_SEARCH = 1303   // 确认搜索

    // 找帖子
    const val FIND_POSTS = 1310       // 查找相关帖子
    const val SELECT_POST = 1311      // 选择目标帖子
    const val SWIPE_NEXT_POST = 1330  // 刷下一个帖子

    // 找评论/点赞用户（蓝色节点）
    const val FIND_COMMENT_USERS = 1320  // 查找评论用户
    const val FIND_LIKE_USERS = 1321    // 查找点赞用户
    const val SELECT_TARGET_USER = 1322 // 选择目标用户

    // 私信后回到评论区的决策节点
    const val REVIEW_COMMENT_PANEL = 1325  // 私信后回评论区：重新扫高意向/点赞/换视频
    const val LIKE_PANEL_COMMENTS = 1326   // 对评论区点赞 3-10 条（互动暖场）

    // ==================== V2.0 原有流程 ====================

    // 风险评估与控制
    const val RISK_ASSESSMENT = 1201  // 账号风险评估
    const val RISK_CONTROL = 1299     // 风险控制统计

    // AI 冷启动
    const val AI_COLD_START = 1202     // AI冷启动（评论点赞）

    // ==================== 原有用发布内容流程 ====================
    
    // 发布内容
    const val PUBLISH_START = 1010   // 开始发布
    const val CLICK_PUBLISH = 1011  // 点击发布按钮
    const val SELECT_CONTENT = 1012  // 选择内容（相册/拍摄）
    const val INPUT_TEXT = 1013     // 输入文案
    const val CONFIRM_PUBLISH = 1014 // 确认发布

    // AI 自动评论点赞
    const val AI_COMMENT_START = 1020 // 开始AI评论点赞
    const val FIND_NOTIFICATIONS = 1021 // 查找消息通知
    const val LIKE_COMMENT = 1022    // 点赞/评论

    // 互动用户识别
    const val FIND_INTERACTIVE_USER = 1030 // 查找互动用户

    // 进入主页
    const val ENTER_PROFILE = 1040   // 进入用户主页

    // 浏览作品
    const val BROWSE_WORKS = 1050   // 浏览用户作品

    // 私信
    const val SEND_DM_START = 1060   // 开始发送私信
    const val OPEN_DM = 1061        // 打开私信窗口
    const val INPUT_DM = 1062       // 输入私信内容
    const val SEND_DM = 1063        // 发送私信
    const val RESUME_FROM_DM = 1064 // 从私信页面断点续跑（停止后再开始）

    // 聊天
    const val CHAT_START = 1070     // 开始聊天
    const val WAIT_REPLY = 1071     // 等待回复
    const val SEND_FOLLOWUP = 1072  // 发送后续消息

    // 联系方式
    const val INTRODUCE_CONTACT = 1080 // 介绍联系方式

    // 引导加微信
    const val GUIDE_WECHAT = 1090   // 引导加微信

    // 结束
    const val FINISH = 1100         // 流程结束

    // ==================== 评论自动化流程 (DouyinCommentFlowV2 专用) ====================
    const val POST_COMMENT = 2001           // 发布顶层评论（开场互动）
    const val FIND_COMMENT_TARGETS = 2002   // 扫描高意向用户评论（准备回复）
    const val REPLY_COMMENT = 2003          // 回复高意向用户的评论
    const val REVIEW_COMMENT_REPLIES = 2004 // 回复后复查：是否还有更多可回复用户
}
