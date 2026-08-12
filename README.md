# CallTest — Stage 1 Core MVP

这是一个直接读写 Android 系统 `CallLog.Calls` Provider 的测试工程，不使用自建数据库伪造通话列表。

## 当前已实现

- 检测 `READ_CALL_LOG` / `WRITE_CALL_LOG`
- 读取系统最近 100 条真实通话记录
- 新增系统通话记录
- 点选已有记录并修改：号码 / 日期时间 / 时长 / 类型
- 删除已有系统通话记录
- 新增、修改后回读验证
- 所有写操作都显式由用户点击触发

## 当前没有实现

- Root / Shizuku / 默认拨号应用权限通道
- SIM1 / SIM2 与 `PHONE_ACCOUNT_*` 适配
- 小米 / vivo / OPPO / 华为 / 荣耀 / 三星厂商扩展字段
- 批量生成
- 备份 / 回滚
- 联系人缓存字段
- 商业级 UI

这些都放到后续阶段，先验证最关键的系统 CallLog 写入链路。

## 构建基线

- Android 16 / `compileSdk 36`
- `targetSdk 36`
- `minSdk 26`
- Android Gradle Plugin `9.2.1`
- Gradle `9.4.1`
- Java 17 bytecode target
- Kotlin 使用 AGP 9.x 内置 Kotlin 支持

## 打开工程

建议使用当前稳定版 Android Studio 打开项目根目录。

仓库中包含 `gradle/wrapper/gradle-wrapper.properties`，但本压缩包没有附带二进制 `gradle-wrapper.jar`。最简单做法是在 Android Studio 中打开项目并让 IDE 配置 Gradle 9.4.1，或者在已安装 Gradle 的机器执行：

```powershell
gradle wrapper --gradle-version 9.4.1
```

然后：

```powershell
.\gradlew.bat assembleDebug
```

## 首次测试

1. 安装 Debug APK。
2. 打开 App，点击“申请权限”。
3. 看页面顶部 `READ_CALL_LOG` 与 `WRITE_CALL_LOG` 状态。
4. 如果两者都成功：先点“刷新记录”，确认可以看到系统电话 App 的真实记录。
5. 输入一个测试号码，保留当前时间，设置时长和类型，点击“新增”。
6. 回到系统电话 App 的最近通话页面，确认是否出现该条记录。
7. 再回本 App 点选记录，测试“更新”和“删除”。

## 关于 WRITE_CALL_LOG

`WRITE_CALL_LOG` 在现代 Android 上属于受严格限制的通话记录权限。普通侧载 APK 即使声明了权限，也可能无法真正获得写权限。这不是代码按钮申请就一定能解决的问题。

因此 Stage 1 的目标是先确定你的设备当前安装方式能否直接获得权限。如果不能，Stage 2 会根据实际手机环境加入合适的 Root / 系统角色权限通道，而不是在代码里硬猜厂商字段。

## 数据安全

当前版本直接修改系统通话记录。请先只用测试号码验证，重要记录建议先备份。后续会增加 App 内备份与恢复。

## 仓库

正式仓库：`HuanHren/CallTest`。
