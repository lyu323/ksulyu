package me.weishu.kernelsu.ui.mvc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * MVC · View 侧的绑定入口。
 *
 * View（各 Compose 页面）从这里取得 Controller，只做两件事：
 * 1) 观察 controller.state 把模型数据画出来；
 * 2) 把点击 / 选择等输入包装成 AuroraMvcAction 上报给 controller.dispatch()。
 * View 不持有业务状态、不写持久化、不校验数据。
 */
@Composable
fun rememberAuroraMvcController(): AuroraMvcController = remember { AuroraMvcController() }
