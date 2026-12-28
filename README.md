# 选文加密 1.4

适用于 Android 8.0 及以上。请在同一用户空间安装可信来源的 OpenKeychain，导入收件人公钥，并准备自己的签名密钥。

选中可编辑文字，在系统菜单或更多菜单中点「🔒 加密」。首次需允许 OpenKeychain 接受本应用请求。选择收件人、签名密钥，检查原文及密钥 ID 后确认。需要解锁时仅在 OpenKeychain 中操作。签名加密由 OpenKeychain 完成，其实现可能也将签名者加入收件人。

选中完整的 PGP MESSAGE（含 BEGIN 和 END 两行），点「🔓 解密」，或粘贴到应用里点「解密全文」。需要在 OpenKeychain 中持有对应私钥。解密后可查看明文及签名状态。可编辑选区需点「用明文替换选区」才会将明文交给原应用。只读选区仅供查看。仅支持单段 UTF-8 文本密文。未签名或缺少公钥时无法确认发件人。

原应用与输入法在加密之前就能看到输入的内容。对敏感文字可直接在选文加密中输入，点「加密全文」后手动复制密文。应用不自动读写剪贴板，不保存草稿。取消、进程被回收或失败时不会返回替换内容。自定义编辑器、只读区、单行框和长度限制可能导致入口缺失或密文损坏。发送前检查首尾标记与换行。

## 微信等应用的快捷解密

Android 13 及以上可在主页点「添加解密磁贴」并确认。也可下拉快捷设置，点编辑，把带开锁图标的「解密」拖到常用区域。

在微信中复制一条包含完整 PGP 密文的消息，下拉点「解密」。按 OpenKeychain 提示解锁后查看明文和签名状态，关闭弹窗返回。前台窗口仅在本次操作获得焦点时读取一次剪贴板，不后台监听，不把明文写回剪贴板。若消息含多段密文，请分开复制。

## 验收
在多行记事本输入「前缀 测试🔑 后缀」，仅选中中间内容。先取消验证原文保留，再选择自己的密钥完成操作。检查前后缀未变，把完整 PGP MESSAGE 交给 OpenKeychain 解密并验证签名和原文。再测试实际聊天应用。

## 构建
Windows 上设置 ANDROID_HOME，安装 Android SDK Platform 36、Build Tools 36.0.0、JDK 17+ 和 Python 3，执行 python build.py。构建生成的 private.p12 与 private.pass 仅用于签署 APK，请妥善保管，勿分享。源码包不含这两个文件，重新生成签名后无法覆盖不同签名的安装包。

lib 内为 https://github.com/open-keychain/openpgp-api 的接口源码子集，许可见 lib/LICENSE。

## 应用内更新

从 v1.4 起，打开或返回主页时会检查本仓库 GitHub Releases 的最新正式版，成功检查后 24 小时内使用缓存。也可以点主页底部的「检查更新」。发现新版可查看发布说明或选择下载，稍后可从主页继续。选文、磁贴和 OpenKeychain 加解密流程不会触发更新检查。更新请求不包含输入内容、剪贴板或密钥。

下载后核对 SHA-256、包名、版本和当前安装的签名。首次安装更新时，按系统提示允许此来源安装应用，返回后确认安装。更新会重启应用，请先保存输入内容。v1.3 及更早版本需手动安装一次新版。本地自行签名的安装包无法直接更新到官方签名版。

## GitHub 自动发布

[下载最新 APK](https://github.com/allan888/SelectToEncrypt/releases/latest) · [构建记录](https://github.com/allan888/SelectToEncrypt/actions/workflows/release.yml)

推送到 main 或在 Actions 中手动运行 Signed APK release 时，自动构建并核对发布证书。工作流按 AndroidManifest.xml 中的 versionName 创建 v版本号 Release，附 APK 与 SHA-256 校验文件。已发布的版本不会覆盖。发布新版前请同时递增 versionCode 和 versionName，例如 6 和 1.5。

发布签名独立于本地签名，首次由本地版切换时需先卸载旧版。发布证书 SHA-256 为 `D47F6587E036FDAC378942AB9376D9E98861350384F09E60A49B3818A7E48953`。

维护者需配置 Actions Secrets：APK_KEYSTORE_BASE64 为 PKCS12 文件的 Base64 编码，APK_KEYSTORE_PASSWORD 为密钥库和密钥共用的密码。请妥善备份。自行 fork 时需要替换工作流中的证书指纹。
