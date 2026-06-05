# FeiQ Android LAN

安卓手机加入现有飞Q局域网的原生 App。

## 第一版能力

- 手机作为第三个 FeiQ/IPMsg 节点加入局域网。
- 手机广播上线。
- 手机发现两台电脑上的飞Q。
- 手机和电脑飞Q互发文字消息。
- 手机选择文件并发送给电脑飞Q。
- 电脑飞Q发送文件给手机，App 自动下载到应用下载目录。

## 构建

```powershell
cd /d D:\codex-本机相关\feiq-android-lan
powershell -ExecutionPolicy Bypass -File .\tools\test-protocol.ps1
powershell -ExecutionPolicy Bypass -File .\tools\build-debug-apk.ps1
```

APK 输出：

```text
D:\codex-本机相关\feiq-android-lan\app\build\outputs\apk\debug\app-debug.apk
```

## 安装

如果手机开了 USB 调试：

```powershell
C:\Users\lige\AppData\Local\Android\Sdk\platform-tools\adb.exe install -r D:\codex-本机相关\feiq-android-lan\app\build\outputs\apk\debug\app-debug.apk
```

也可以把 APK 发到手机后手动安装。

## 测试

1. 两台电脑飞Q保持打开。
2. 安卓手机和两台电脑连接同一局域网/Wi-Fi。
3. 打开 App，点“广播上线/刷新电脑列表”。
4. 观察电脑飞Q联系人列表里是否出现 `Android手机`。
5. 在手机里点选电脑并发送文字。
6. 从电脑飞Q向手机发文字，App 的“消息/日志”区域应显示收到的消息。

## 文件互传测试

### 手机发给电脑

1. 在 App 里先发现并点选一台飞Q电脑。
2. 点“选择文件发送”。
3. 选择一个文件。
4. 电脑飞Q应收到文件消息，点击接收/保存。

### 电脑发给手机

1. 在电脑飞Q里选中 `Android手机`。
2. 给它发送文件。
3. App 会自动下载。
4. 保存路径会显示在“消息/日志”区域。

Android 端默认保存到应用专属下载目录，类似：

```text
/sdcard/Android/data/com.local.feiqandroid/files/Download/
```
