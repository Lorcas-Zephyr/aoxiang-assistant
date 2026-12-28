# 空闲教室与课考提醒开发计划

以 v3.0.4 的 uniapp/ 为基线，优先验证 HarmonyOS NEXT，同步设计 Android。两项功能独立发布。以下交互、提前量和缓存时长为建议值。

## 一、空闲教室

首页「校园服务」中与校车并列，课表空白节次长按也可以带入日期和节次。打开后默认上次校区、今天、当前或下一节，末节后明确切到明天。教学周以学校返回的周历为准，按北京时间匹配，跨学期无覆盖时提示暂无周历。查询与个人课表的选中学期互不影响。

示例布局（示意数据）

    ‹ 空闲教室                          刷新
    友谊校区 ▾   诚字楼 ▾     12 月 22 日 周二
    第 1 节 至 第 4 节     08:00–12:00   更多筛选
    [连续空闲]   [按教室看全天]   [本周概览]
    仅显示所选时段全程空闲的教室
    教室名称     类型 · 容量              查看全天 ›
    数据更新于 07:45 · 实际开放情况以现场为准

### 数据与交互

1. 首版提供连续空闲列表和单楼全天视图。校区切换后重新读取楼宇、周历、节次、类型和容量选项，清空无效筛选。由用户确认查询，切换条件时丢弃过期响应。
2. 连续空闲用 detail，必传周几和起止节次，按 current 翻页，每页 10 条，按 pages 停止，以 roomKey 去重。保留类型、座位数和总数，允许按教室名筛选。空闲的实验室不代表允许自习。
3. 单楼全天用 classroom，按 dateMap 确认日期，再读 countMap 对应星期。把 unitList 转为数字集合，逐节检查所选范围，合并相邻节次。分开显示午休等实际时间间隔。isIdle 随查询范围而变，不能当作恒定的全天标记。友谊校区默认只显示 1–12 节，返回的第 13 节保留原值，不推算时间。长安按本校区作息显示。查询采用学校作息，避免个人自定义时间影响教室查询。
4. 第二版用 table 做教学周热力图，点击某格打开该日该节明细。每节空闲数量无法推导连续多节可用的教室数。
5. 字典按校区缓存一天，结果按账号、日期或周、筛选条件和页码缓存 5 分钟。缓存过期后离线只展示带时间戳的历史结果。区分无结果、认证失效、网络失败、响应异常。账号切换清缓存，不加入全量自动同步或备份。

### 实现位置

- 在 uniapp/src/components/HomeDashboard.vue、SchedulePage.vue 加入口，新建 IdleClassroomPage.vue。修改 pages/index/index.vue 中 pages、返回栈、onShow 和 Android tab 转换，避免复用 bus 的硬编码编号或发出 -1。返回时恢复课表周次和滚动位置。
- 在 uniapp/src/services/ 新建 idleClassroom.js 和 idleClassroomParsers.js，分离查询、归一化与显示。查询状态独立于 syncData 的全量队列。第一步在两端验证学校服务能否从已有登录窗口正常打开、授权并取得一页结果。教务已登录不保证此服务已授权。只使用正常授权会话，认证由官方页面完成，无法接入时提供官方页面入口。
- 鸿蒙检查 harmonyCampus.js、PortalAbility 和 ao-campus 的消息通道，Android 检查 CampusShell、MainActivity 和独立门户 WebView。只传递校验后的查询参数及业务结果，禁止给远端页面开放本地管理桥，禁止把 REA 凭据、会话或原始抓包打进应用。

### 离线验收

依据 REA 的《空闲教室查询分析与API.md》、诚字楼记录和 idle_classroom_evidence/idle_resp_classroom-building.json，构造最小匿名测试数据。2026-12-22 周二友谊校区诚字楼样本共 36 间，1–12 节连续空闲 23 间，部分空闲 13 间。另测中间缺一节、周日跨周、夏冬切换、同名跨楼、重复页、切校区后旧请求晚到和登录取消。

## 二、上课与考试提醒

设置页新增两个独立开关，首次默认关闭。建议上课前 15 分钟、考试前 60 分钟提醒，考试可选前一晚再提醒。支持单次静音和锁屏隐藏详情。无论是否具备实况权限，先确保普通提醒可用。

| 时点 | 普通提醒 | 用户开启实况且系统允许时 |
| --- | --- | --- |
| 考试前一晚或提前 60 分钟 | 时间、考场，点开考试详情 | 鸿蒙不创建考试实况窗 |
| 线下上课前 15 分钟 | 地点和开始时间，同一时点只提示一次 | 紧凑态「诚字楼 · 12 分」，展开显示科目、地点、起止时间 |
| 上课中 | 不再响铃 | 显示下课剩余时间，结束即撤下 |
| 开考时 | 不再响铃 | 不展示 |

### 鸿蒙实况窗权限调研（2026-12-28）

**首版先做课考普通提醒，实况窗只验证线下课程。** 华为 2026-12-26 更新的 [Live View Kit 简介](https://developer.huawei.com/consumer/cn/doc/HarmonyOS-Guides/liveview-introduction/) 将高校上课前、课中、课间切换列入 `SCHEDULE`。考试安排、线上课和作业提交不在适用范围内。`TIMER` 也明确排除课程和事项待办。课程类型不明时只发普通提醒。

**账号与分发。** 华为 [12 月 24 日 FAQ](https://developer.huawei.com/consumer/cn/doc/harmonyos-faqs/liveview-kit-faq-0003) 给出的手机端正式权益门槛为已上架且月活至少 1000，未达门槛可先用调试包。该页还写明推送实况窗需企业账号。[开发者论坛 11 月答复](https://developer.huawei.com/consumer/cn/forum/topic/0203230311128843398?fid=0109140870620153026) 允许个人提交申请，未承诺个人可正式推送。按较新的 FAQ 做发布决策，个人账号能否仅靠端侧获得正式权益需在 AGC 核实。当前仓库提供未签名 HAP，用户自行签名不能保证继承项目权益。未核验本应用 AGC 账号、上架状态或月活。

1. **项目准备。** 在 AppGallery Connect（AGC）核对应用 `com.valuelesser.aoxiangassistant.uniapp` 和签名身份。按[推送服务开通说明](https://developer.huawei.com/consumer/cn/doc/doccenter-capabilities/push-config-setting)在「增长 → 推送服务」开通项目级 Push Kit，配置数据处理位置。现有 `PUBLISH_AGENT_REMINDER` 只用于代理提醒。
2. **申请服务权益。** 从「项目设置 → 开放能力管理 → 实况窗服务」提交课程场景、说明和设计附件。获批后重新生成、下载并使用对应 Profile 签名。官方预计 3 个工作日内反馈。[开通实况窗服务权益](https://developer.huawei.com/consumer/cn/doc/harmonyos-guides/liveview-rights/)
3. **本地联调。** 在「增长 → 推送服务 → 配置 → 实况窗 → 调测设备管理」添加该应用的真机 Push Token。每应用最多 100 台，有效期随 Token，预留 24 小时。调测名单只覆盖本地构建。检查 `isLiveViewEnabled()`，分别处理设备开关关闭（1003500004）与场景权益未生效（1003500005）。[联调指南](https://developer.huawei.com/consumer/cn/doc/doccenter-capabilities/liveview-joint-commission-test) · [错误码](https://developer.huawei.com/consumer/cn/doc/harmonyos-references/liveview-error-code/)
4. **正式场景审批。** 达到条件后在「增长 → 推送服务 → 配置 → 实况窗 → 申请」选课程提醒。准备开课前、课中、下课及调课、取消的展示时机和真机效果，卡片、胶囊、锁屏及特殊情形合成一张 3 MB 以内的图，附自检结果及验收方式。官方预计 7 个工作日内反馈评审结果，全流程约 15 个工作日。[正式权限指南](https://developer.huawei.com/consumer/cn/doc/doccenter-capabilities/liveview-formal-authority)

**进程退出后的边界。** 本地创建依赖进程运行。调测先用模拟课程手动验证创建、更新和结束，分别测锁屏、进程退出、撤销和拒权。若将来需要在应用未运行时主动创建，华为允许 [Push Kit 云端创建 SCHEDULE](https://developer.huawei.com/consumer/cn/doc/HarmonyOS-references/liveview-api-map/)，但[仅添加调测设备不能验证云端推送](https://developer.huawei.com/consumer/cn/doc/HarmonyOS-Guides/push-update-liveview/)。需要另行评估正式权益、服务端调度和课表隐私。首版保留端侧数据处理，不上传课表。

### 共享事件计算

- 新建 academicReminders.js，复用 scheduleMath.js 的 entriesForDate 和 sectionTimes，按实际日期和生效学期展开未来 7 天。浏览历史学期不改变提醒。区分单双周、多时段、校区夏冬作息、手动课程和考试明确时间。时间缺失时提示补全，避免生成错误闹钟。连堂按同一教学安排合并，独立课程分别提醒。
- 每次事件使用账号分区、类型、来源 ID、日期、时段和提醒阶段作稳定标识。比较时间、标题和地点，调课、换考场、停课、退出账号、关闭开关均撤销旧任务。仅对可信完整数据执行删除。考试优先展示，其他提醒仍可正常送达。
- 同步、导入、编辑、启动、回前台和系统允许的后台调度时重算。考虑系统配额，优先近期考试和课程，保留已有清单、日程及校车提醒。显示已排期至哪天和失败原因。7 天窗口耗尽且无法后台续排时应明确提示，不能承诺无限期离线提醒。

### 平台实现与限制

- HarmonyOS 首先扩展 reminders.js 的 pendingReminders 和 reconcileReminders，复用 campus.ets 的 reminderAgentManager。检查登记失败、撤销失败和重复投递。实况窗另建原生适配器，按上节仅对已授权的线下课程启用。代理提醒送达不能视作应用已获后台执行机会。桌面卡片刷新不承担闹钟职责。
- Android 当前 compileSdk/targetSdk 均为 35。参照 ChecklistReminderScheduler、Receiver 和 BootReceiver 增加原生课考调度，后台同步后即使 WebView 未运行也要更新，用相同样本验证 Java 与 JS 结果一致。检查通知和精确闹钟授权，无法精确调度时说明可能延迟。先支持普通通知和系统倒计时。另行评估升级 SDK 接入 [Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update)，仅考虑用户主动发起且正在进行的时效性活动，常规未来日程使用普通通知，系统与厂商决定最终展示。
- iOS 后续如交付原生宿主，再使用 [ActivityKit 与 WidgetKit](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities) 实现灵动岛及锁屏布局。H5 只提供页面内预览。

## 三、交付顺序与验收门槛

1. 并行验证空教室授权查询、鸿蒙实况窗资格和后台启动条件。记录设备、系统版本与实际结果。两项验证互不阻塞。
2. 交付空教室列表与全天视图，使用匿名样本跑解析测试，真机比对同一时刻官方页面，检查取消登录和返回栈。
3. 交付普通课考提醒。测试跨天提前提醒、调课撤销、重启、应用退出、系统拒权、账号切换、连续 7 天未开启应用及与现有提醒共存。验收标准为每阶段至多提示一次，旧安排不再触发。
4. 在准入通过的平台交付实况展示，测试锁屏脱敏、点击跳转、活动冲突、用户手动关闭后不重开、到期清理和降级。最后补周热力图。每阶段运行 npm test --prefix uniapp、受影响的原生测试及对应平台构建，真机验证单独记录。
