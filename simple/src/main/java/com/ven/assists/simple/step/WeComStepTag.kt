package com.ven.assists.simple.step

/**
 * 企业微信清理缓存自动化流程步骤标签
 */
object WeComStepTag {
    const val LAUNCH_WECOM        = 3001  // 启动企业微信
    const val NAVIGATE_TO_HOME    = 3002  // 确认/等待消息首页
    const val CLICK_AVATAR        = 3003  // 点击顶部左侧头像进入个人页
    const val CLICK_SETTINGS      = 3004  // 点击「设置」
    const val CLICK_GENERAL       = 3005  // 点击「通用」
    const val CLICK_STORAGE       = 3006  // 点击「存储空间」
    const val READ_SIZES_BEFORE   = 3007  // 读取清理前各项大小
    const val CLEAR_CACHE         = 3008  // 点击缓存行的「清理」
    const val CONFIRM_CLEAR_CACHE = 3009  // 处理清理缓存确认弹窗
    const val CLEAR_RESOURCES     = 3010  // 点击资源文件行的「清理」
    const val CONFIRM_CLEAR_RES   = 3011  // 处理清理资源确认弹窗
    const val READ_SIZES_AFTER    = 3012  // 读取清理后各项大小
    const val SHOW_RESULT         = 3013  // 展示清理结果
    const val FINISH              = 3099  // 流程完成
}
