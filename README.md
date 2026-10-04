# Fragments — 打包与发布说明

这个文件夹是一个 **Android 应用源码工程**，不是网页，也不能"另存为"成 APK。
APK 必须由 Gradle 编译产生。本文档说明两条已经搭好的路子。

## 速查表

| 我想做的事 | 怎么做 |
| --- | --- |
| 在自己电脑上编译出 APK | 双击 **`build-apk.cmd`**，产物在 `dist\` |
| 手机直接下载 APK | 浏览器打开 <https://github.com/BrT314/Fragment/releases/latest> |
| 改完代码同步到 GitHub | 双击 **`sync-github.cmd`** |
| 用数据线直接装到手机 | 双击 **`build-apk.cmd -Install`**（需开 USB 调试） |

---

## 一、项目与环境

| 项 | 值 |
| --- | --- |
| 仓库 | <https://github.com/BrT314/Fragment>（私有） |
| 包名 | `com.aistudio.fragments.kvpt` |
| 应用名 | Fragments |
| 版本 | versionCode 1 / versionName 1.0 |
| 最低系统 | Android 7.0（minSdk 24） |
| 目标系统 | Android 16（targetSdk 36） |
| APK 体积 | 约 15.2 MB |
| 签名证书 | `CN=Android Debug, O=Android, C=US`（SHA-256 `DF:88:BA:E9:…:95:2A`） |

工具链全部装在仓库**外面**，这样机器相关的东西不会被提交进 git：

```
D:\AndroidToolchain\
├── jdk21\                 Temurin JDK 21.0.12.1
├── sdk\                   Android SDK
│   ├── platform-tools\    adb / fastboot
│   ├── platforms\         android-36.1、android-36
│   └── build-tools\       36.1.0、36.0.0
├── gradle-dist\           Gradle 9.3.1
├── git\                   PortableGit 2.56.0
├── gh\                    GitHub CLI 2.102.0
├── templates\             重新导出后用来恢复工程文件的模板
├── keys\                  ★ 全部密钥，务必保留（见第五节）
│   ├── aistudio-release.jks       当前使用的签名密钥（别名 upload）
│   ├── keystore-credentials.txt   它的密码 + 密钥库路径
│   ├── keystore-base64.txt        供 GitHub Secrets 用的 base64 副本
│   ├── aistudio-key.pem / -cert.pem   同一身份的私钥与证书原件
│   ├── id_ed25519_fragments(.pub) 推送代码到 GitHub 用的 SSH 密钥
│   └── my-upload-key.jks          早期生成、现已弃用的密钥（见第五节）
└── prepare-repo.ps1       从 AI Studio 重新导出后的修复脚本
```

`build-apk.ps1` 默认从这个位置找工具链；搬到别处的话，设环境变量 `ANDROID_TOOLCHAIN` 指过去即可。

---

## 二、路线 A：在本机编译 APK

**双击 `build-apk.cmd`** 即可。它会用 `D:\AndroidToolchain` 里的 JDK/SDK/Gradle 编出**已签名**的 release APK：

```
dist\Fragments-1.0-release.apk
```

可选参数：

```
build-apk.cmd -Debug      编 debug 版（更快，但签名不同，不能覆盖安装 release 版）
build-apk.cmd -Install    编译后通过 adb 安装到已连接的手机
build-apk.cmd -Clean      先清掉上次的构建产物
```

传到手机的方式：数据线拷贝、微信/QQ 文件传输、网盘等都可以。手机上首次安装需要在弹出的提示里允许"安装未知来源应用"。

> ### 为什么是 `.cmd` 而不是直接右键运行 `.ps1`？
>
> 这个文件夹带一个 **"低完整性"（Low integrity）标签**，而 Windows 的 PowerShell 执行策略是 `RemoteSigned`。
> 该策略会把低完整性位置里的脚本当作"来自远程"，拒绝运行未数字签名的 `.ps1`，报错 `未对文件进行数字签名`。
>
> `.cmd` 批处理不受 PowerShell 执行策略约束，所以用它做包装器，内部再用 `-ExecutionPolicy Bypass`
> 只对这一次进程放开策略。这样既不用改系统策略，也不用去掉沙箱的完整性标签。
>
> 如果你更想手敲命令，等价写法是：
> ```powershell
> powershell -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1
> ```

---

## 三、路线 B：让手机直接从 GitHub 下载（推荐日常使用）

推送到 GitHub 后，**GitHub 会自动编译**，几分钟后 APK 就挂在一个固定网址上：

### <https://github.com/BrT314/Fragment/releases/latest>

手机浏览器打开这个链接 → 下载 `Fragments-*.apk` → 点击安装。

* 仓库是**私有**的，所以手机上需要先在浏览器里登录你的 GitHub 账号。
* 每次推送都会刷新这个 `latest` 发布，网址永远不变，不用记新链接。
* 如果给某次提交打上 `v*` 形式的 tag（例如 `v1.1`），还会额外生成一个**永久版本**的发布页。
* 工作流跑完也会把 APK 作为 artifact 附件保存，供调试用。

### 工作流做了什么

文件：`.github/workflows/build-apk.yml`

1. 装 JDK 21
2. 用 `sdkmanager` 装 Android SDK 的 `platforms/android-36.1` 与 `build-tools/36.1.0`
3. 从仓库 Secrets 里取出签名密钥（base64 解码）
4. `./gradlew assembleRelease`
5. 上传 artifact，并刷新 `latest` 发布

> 依赖的仓库 Secrets（已配置好）：
> `KEYSTORE_BASE64`、`STORE_PASSWORD`、`KEY_PASSWORD`。
> 想换密钥就重新设置这三个，见第七节。

---

## 四、路线 B 的前置：把改动同步到 GitHub

**双击 `sync-github.cmd`** 就行。带参数可以写提交说明：

```
sync-github.cmd "修复提醒时间偏差"
```

它做的事：`git add -A` → 提交 → `git push`。

如果喜欢自己敲命令：

```powershell
cd D:\Create\Fragments\Fragment-2026.10.4
D:\AndroidToolchain\git\cmd\git.exe add -A
D:\AndroidToolchain\git\cmd\git.exe commit -m "说明这次改了什么"
D:\AndroidToolchain\git\cmd\git.exe push
```

推送用的是一把专用 SSH 密钥（`D:\AndroidToolchain\keys\id_ed25519_fragments`），
已作为 **Deploy key（含写入权限）** 挂在仓库上，所以不需要输密码或 Token。

---

## 五、★ 签名密钥：丢了会有麻烦

| 文件 | 内容 |
| --- | --- |
| `D:\AndroidToolchain\keys\aistudio-release.jks` | **当前使用**的签名密钥（别名 `upload`，PKCS12） |
| `D:\AndroidToolchain\keys\keystore-credentials.txt` | 它的密码，以及密钥库路径（唯一一份） |
| `D:\AndroidToolchain\keys\aistudio-key.pem` | 同一身份的私钥原件（PEM，PKCS#8） |
| `D:\AndroidToolchain\keys\aistudio-cert.pem` | 同一身份的证书原件（从安装包中提取） |
| `D:\AndroidToolchain\keys\my-upload-key.jks` | **已弃用**，见下方说明 |

**请把整个 `keys` 文件夹另外备份一份**（比如加密压缩后存网盘）。

为什么重要：Android 只允许**同签名的同包名应用**互相覆盖升级。

* 密钥在 → 以后任何新版本都能直接覆盖安装，数据保留。
* 密钥丢了 → 新 APK 签名不同，手机必须先**卸载**旧版才能装，**本地数据库里的笔记和任务会全部丢失**。

安全说明：密钥文件放在仓库外，并且 `.gitignore` 里也排除了 `*.jks` / `*.keystore` / `debug.keystore`，
所以它不会、也不应该被提交到 GitHub。GitHub 那边只保存密码学意义上够用的 base64 副本，放在加密的 Secrets 里。

### 为什么用的是 AI Studio 的调试证书

手机上的 Fragments 最初是**在 Google AI Studio 里直接安装**的，它自带一个调试证书
（`CN=Android Debug, O=Android, C=US`，SHA-256 `DF:88:BA:E9:…:95:2A`）。

而这把证书对应的私钥**不在这个工程里**——它只在 AI Studio 的构建服务器上。当初我另生成了一把
`my-upload-key.jks`，结果签出来的 APK 与手机上的 App **身份不同**，Android 拒绝覆盖安装，
报「已安装了签名冲突的应用」。

后来从 AI Studio 取得了那把调试密钥的私钥与证书，重建成了 `aistudio-release.jks`，
用它签名后就能**直接覆盖升级、数据一条不丢**。所以：

* `aistudio-release.jks` 是**唯一**应该用来出包的密钥，本地和 CI 都用它。
* `my-upload-key.jks` 是那段弯路的产物，**不要再使用**（它的签名装不上你的手机）。
  留着只是为了万一需要追溯，确认无用了可以删。

如果哪天 AI Studio 又给你一份密钥材料，照着 `keys\aistudio-key.pem` + `aistudio-cert.pem`
用 openssl 重新组装即可（步骤见第九节）。

---

## 六、从 AI Studio 重新导出之后（重要）

如果以后你又在 AI Studio 里改代码，然后**重新导出整个工程**并覆盖这个文件夹，
那么下面这些**本工程自己加的、AI Studio 导出包里没有的东西会被抹掉**：

| 会被抹掉的东西 | 作用 |
| --- | --- |
| `gradlew`、`gradlew.bat`、`gradle/wrapper/gradle-wrapper.jar` | 导出包只有 `gradle-wrapper.properties`，缺这三个文件就没法编译 |
| `.github/workflows/build-apk.yml` | GitHub 自动打包 |
| `build-apk.cmd` / `build-apk.ps1` / `sync-github.cmd` | 本机打包与同步 |
| `.gitattributes` | 保证 `gradlew` 在 Windows 上也保持 LF，否则远程 CI 会报 `bad interpreter` |
| `.gitignore` 里新增的密钥排除规则 | 防止密钥被误提交 |
| `gradle/libs.versions.toml` + `app/build.gradle.kts` 里的 fragment 版本补丁 | 见下面第七节，缺了它 release 编译必失败 |
| `local.properties` | 指向本机 SDK 位置 |

**补救办法**：重新导出覆盖之后，在本机运行一次修复脚本：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File D:\AndroidToolchain\prepare-repo.ps1
```

它会把上面这些文件补回来、重新生成 wrapper、重打 fragment 补丁，并核对 `.gitignore`。
脚本是幂等的，重复跑没有副作用。

---

## 七、为什么要钉住 androidx.fragment 版本

`app/build.gradle.kts` 里有一行看起来莫名其妙的依赖：

```kotlin
implementation(libs.androidx.fragment)   // 1.8.9
```

原因：`com.google.android.gms:play-services-base`（经 Firebase AppCheck 依赖链）会传递引入
**`androidx.fragment:1.1.0`**。而 AGP 的 `lintVitalRelease` 有条检查
`InvalidFragmentVersionForActivityResult`：只要 classpath 上的 fragment 低于 1.3.0 就判为
fatal error，直接让 `assembleRelease` 失败。

本应用实际继承的是 `ComponentActivity`，代码里**完全没有用 Fragment**，所以这属于误报；
但该检查无法分辨。按 lint 自己的建议把版本显式抬到 1.8.9 是最干净的解法——
比关掉检查更稳妥，将来真用到 Fragment 也不会踩坑。

> 若哪天你彻底移除了 Firebase 相关依赖，这一行就可以删掉。

---

## 八、常见问题

**Q：手机上装不上，提示"应用未安装"？**
最可能是签名不一致（比如之前装的是 debug 版或别的 key 签的）。先卸载旧版再装。
如果旧版里有想保留的数据，先在应用内确认有没有导出/备份手段。

**Q：GitHub 自动构建失败怎么办？**
打开 <https://github.com/BrT314/Fragment/actions> 点进失败的那次运行看日志。
多数情况是依赖或 SDK 版本变动；也可以用 `gh run view --log-failed` 看失败步骤。

**Q：编译很慢？**
第一次要下载 Gradle 发行版和全部依赖（本机约 1 GB、十几分钟），之后有缓存，通常 3～4 分钟。

**Q：APK 里没有 AI 功能？**
当前源码确实没有任何 Firebase / Gemini 调用（全部 32 个 Kotlin 文件已核查过），
是个纯本地 Room 数据库的笔记 + 任务应用。依赖里虽然声明了 Firebase AI，但代码没用到。
`metadata.json` 里标注了 `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`，
说明将来可能会加；届时还需要补 `google-services.json` 和 `.env` 里的 `GEMINI_API_KEY`。

---

## 九、如何备份手机上的数据

数据在 `/data/data/com.aistudio.fragments.kvpt/databases/`，其中 **`fragments_database-wal` 里可能存着尚未写回主库的最新内容**——
实测中它比主库文件还大，只拷 `fragments_database` 会丢掉最近的改动。**三个文件必须一起拿。**

现在的正式版是 release 构建（`debuggable=false`），`adb run-as` 读不到它的私有目录。
为此工程里留了一个开关：编一个**可调试、但用同一把 release 密钥签名**的版本——它不引入新身份，
装上去之后 `run-as` 又能用了，而且之后还能被正式版直接覆盖升级。

```powershell
cd D:\Create\Fragments\Fragment-2026.10.4
# 依次设好 JAVA_HOME / ANDROID_HOME / PATH，以及 KEYSTORE_PATH、STORE_PASSWORD、KEY_PASSWORD，
# 然后：
.\gradlew.bat assembleDebug -PwithReleaseSigning
adb install -r app\build\outputs\apk\debug\app-debug.apk

# 关闭 App 避免写入竞争，再把三个文件一起抽出来（Start-Process 的重定向是二进制安全的）
$pkg='com.aistudio.fragments.kvpt'
adb shell am force-stop $pkg
foreach ($n in @('fragments_database','fragments_database-wal','fragments_database-shm')) {
  Start-Process adb -ArgumentList @('exec-out','run-as',$pkg,'cat',"databases/$n") `
    -RedirectStandardOutput "D:\Fragments-backup\$n" -NoNewWindow -Wait
}

# 用 Python 自带的 sqlite3 校验（会自动重放 WAL）
python -c "import sqlite3;c=sqlite3.connect(r'D:\Fragments-backup\fragments_database');print(c.execute('PRAGMA integrity_check').fetchone(), c.execute('select count(*) from notes').fetchone(), c.execute('select count(*) from tasks').fetchone())"

# 备份完再把正式版装回去
.\gradlew.bat assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

也可以导出成一个自包含的单文件（把 WAL 合并进去）：

```python
import sqlite3
con = sqlite3.connect(r'D:\Fragments-backup\fragments_database')
con.execute('PRAGMA wal_checkpoint(TRUNCATE)')
con.execute("VACUUM INTO 'D:\\Fragments-backup\\fragments_database_CLEAN.db'")
```

---

## 十、手工命令备忘

```powershell
# 本机编译
cd D:\Create\Fragments\Fragment-2026.10.4
powershell -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1

# 检查 APK 签名
D:\AndroidToolchain\sdk\build-tools\36.1.0\apksigner.bat verify --verbose --print-certs `
  app\build\outputs\apk\release\app-release.apk

# 从安装包里提取签名证书（APK 只用了 v2 签名时，keytool 读不了，需要解析签名块）
#   脚本：D:\AndroidToolchain\extract-cert.py

# 由私钥 + 证书重新组装密钥库
$ssl = 'D:\AndroidToolchain\git\usr\bin\openssl.exe'
$keys = 'D:\AndroidToolchain\keys'
& $ssl x509 -inform DER -in "$keys\aistudio-cert.der" -out "$keys\aistudio-cert.pem"
& $ssl pkcs12 -export -inkey "$keys\aistudio-key.pem" -in "$keys\aistudio-cert.pem" `
    -name upload -out "$keys\_tmp.p12" -passout pass:你的密码
D:\AndroidToolchain\jdk21\bin\keytool.exe -importkeystore -noprompt `
    -srckeystore "$keys\_tmp.p12" -srcstoretype PKCS12 -srcstorepass 你的密码 `
    -destkeystore "$keys\aistudio-release.jks" -deststoretype PKCS12 -deststorepass 你的密码
# 验证指纹必须是 DF:88:BA:E9:86:E3:85:E0:7A:60:F5:7D:24:67:93:A4:E9:E6:23:D6:BD:13:1F:34:31:A6:54:91:FA:63:95:2A
D:\AndroidToolchain\jdk21\bin\keytool.exe -list -v -keystore "$keys\aistudio-release.jks" -storepass 你的密码

# 查看 CI 运行
D:\AndroidToolchain\gh\bin\gh.exe run list --repo BrT314/Fragment
D:\AndroidToolchain\gh\bin\gh.exe run view --repo BrT314/Fragment --log-failed

# 重新设置签名 Secrets（密码在 keys\keystore-credentials.txt 里）
D:\AndroidToolchain\gh\bin\gh.exe secret set KEYSTORE_BASE64 --repo BrT314/Fragment --body (Get-Content D:\AndroidToolchain\keys\keystore-base64.txt -Raw)
```
