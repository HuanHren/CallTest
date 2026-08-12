Exit code: 0
Wall time: 0.4 seconds
Output:
# 计算器 / CallLogGenerator

一款面向 Android 的本地工具：启动时提供可正常使用的计算器，通话记录生成、批量规划、系统通话记录写入和数据管理功能位于 PIN / 生物识别保护区域中。

> 本项目会读写 Android 系统通话记录。请仅在你拥有或获准管理的设备上使用，并在操作前备份重要数据。

## 主要功能

### 计算器与隐私保护

- 默认启动到计算器，支持四则运算、小数、百分比、正负数、连续计算和除零提示
- 6 位 PIN；只保存盐值和派生哈希，不明文保存 PIN
- 支持 Android 生物识别与设备凭据，能力不足时回退到 PIN
- 冷启动锁定、离开前台超时锁定、手动返回计算器立即锁定
- 受保护页面可选 `FLAG_SECURE` 截图保护
- 受保护路由具有会话校验，不能仅靠跳转路由绕过认证

### 通话记录工具

- 单条系统通话记录生成
- 最多 300 条的批量规划、脱敏预览和确认写入
- 呼入、呼出、未接、拒接类型映射
- 指定号码顺序/随机分配及整个任务内号码不重复
- 日期范围、周一至周五筛选、多时间段、随机时长和随机间隔
- SIM 1、SIM 2 或可用账户随机选择
- 系统通话记录读取、搜索及写入后回读验证
- 生成模板和 JSON 导入导出
- Room 本地数据库及非破坏性 Migration

## 批量生成规则

- **范围内随机**：通话会完整落在所选时间段内，并自动避免时间重叠。
- **开始间隔随机**：下一条记录从上一通结束后再等待随机间隔；当前时段放不下时顺延到下一个可用时段。
- **通话时长**：呼入和呼出在配置范围内随机；未接和拒接固定为 0 秒。
- **类型权重**：使用相对权重，无需合计为 100；权重为 0 的类型不会出现。
- **工作日**：当前只按周一至周五筛选，不包含中国法定节假日和调休。
- **归属地随机**：当前版本未内置可靠号段数据，因此暂不可用，请使用指定号码。

## 系统要求与权限

- Android 8.0（API 26）及以上
- `READ_CALL_LOG`
- `WRITE_CALL_LOG`
- `READ_PHONE_STATE`（SIM/电话账户识别）

部分系统会限制通话记录权限。授权成功也不代表厂商电话应用一定展示写入内容；应用会验证系统记录是否已写入，最终显示情况请在系统电话 App 中人工确认。

## 已验证设备

- Redmi 9A / `M2006C3LC`（dandelion）
- Android 11
- MIUI 12
- 32 位设备环境

项目不依赖厂商私有权限、Root 或仅支持 64 位的原生库。

## 构建

环境：JDK 17、Android SDK 36。

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

用于低端真机启动性能测试的优化构建：

```powershell
.\gradlew.bat assembleDevice
.\gradlew.bat installDevice
```

APK 输出：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/device/app-device.apk
```

## 技术栈

- Kotlin
- Jetpack Compose / Material 3
- MVVM / StateFlow / 单向数据流
- Room
- Android `CallLog.Calls` / `ContentResolver`
- Android Keystore / BiometricPrompt

## 安全说明

- 应用不会自动生成或自动写入系统通话记录。
- 批量任务先生成预览，只有再次确认后才逐条写入。
- 删除功能只应针对应用已跟踪的单条系统记录，不提供清空系统通话记录功能。
- 调试或发布前请使用测试号码，并确认系统通话记录已有备份。

## 许可证

除非仓库另有许可证文件说明，否则保留所有权利。

