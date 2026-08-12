# 非 Root 访问方案

CallTest 的正式目标是：普通未 Root 的 Android 手机也能使用核心通话记录生成功能。

## 权限路线

现代 Android 中，`WRITE_CALL_LOG` 是 hard-restricted 权限，普通侧载 APK 不能把“直接弹权限框”当成可靠方案。

CallTest 采用 Android 官方的默认电话应用角色：

1. App 声明并实现 `ACTION_DIAL`。
2. App 提供 `InCallService` 和基本来电/通话中 UI。
3. 用户主动授予 `RoleManager.ROLE_DIALER`。
4. 获得 Dialer 角色后再确认/申请 Phone 与 Call Log 权限。
5. 只有权限实际可用时，才允许向 `CallLog.Calls` 写入。

## 项目硬约束

- Root 不是安装或使用前提。
- 不依赖 Magisk、KernelSU、LSPosed、Shizuku 或 ADB 常驻授权。
- 不通过直接篡改系统 SQLite 文件实现功能。
- 不尝试隐藏默认电话角色申请或绕过系统授权 UI。
- 不保证所有 OEM ROM 对角色和厂商扩展字段行为完全一致；必须通过实机探测和回读验证处理差异。

## 当前 Stage 2A

已加入：

- 默认电话角色申请入口
- `ACTION_DIAL` Activity
- 基本拨号能力
- `InCallService`
- 基本接听 / 拒接 / 挂断 UI
- 默认电话角色和 CallLog 权限状态检测
- GitHub Actions Debug APK 构建

下一阶段在此基础上实现正式的“单个生成”页面和真实 SIM/PhoneAccount 解析。
