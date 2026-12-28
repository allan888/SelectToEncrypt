# 选文加密 1.1

适用于 Android 8.0 及以上。请在同一用户空间安装可信来源的 OpenKeychain，导入收件人公钥，并准备自己的签名密钥。

选中可编辑文字，在系统菜单或更多菜单中点「🔒 加密」。首次需允许 OpenKeychain 接受本应用请求。选择收件人、签名密钥，检查原文及密钥 ID 后确认。需要解锁时仅在 OpenKeychain 中操作。签名加密由 OpenKeychain 完成，其实现可能也将签名者加入收件人。

原应用与输入法在加密之前就能看到输入的内容。对敏感文字可直接在选文加密中输入，点「加密全文」后手动复制密文。应用不自动读写剪贴板，不保存草稿。取消、进程被回收或失败时不会返回替换内容。自定义编辑器、只读区、单行框和长度限制可能导致入口缺失或密文损坏。发送前检查首尾标记与换行。

## 验收
在多行记事本输入「前缀 测试🔑 后缀」，仅选中中间内容。先取消验证原文保留，再选择自己的密钥完成操作。检查前后缀未变，把完整 PGP MESSAGE 交给 OpenKeychain 解密并验证签名和原文。再测试实际聊天应用。

## 构建
Windows 上设置 ANDROID_HOME，安装 Android SDK Platform 36、Build Tools 36.0.0、JDK 17+ 和 Python 3，执行 python build.py。构建生成的 private.p12 与 private.pass 仅用于签署 APK，请妥善保管，勿分享。源码包不含这两个文件，重新生成签名后无法覆盖不同签名的安装包。

lib 内为 https://github.com/open-keychain/openpgp-api 的接口源码子集，许可见 lib/LICENSE。

