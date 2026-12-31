# 番茄图工坊 · 安卓 APK + 网页全平台版

支持 **小番茄混淆图还原（Gilbert 曲线） / PicEncrypt / 方块混淆 / 幻影坦克预览**，全格式兼容 **HEIC / HEIF / WebP / AVIF / `.image` / 无后缀文件**，支持 **抖音水印条裁切 + 手指涂抹去水印**。

---

## 一、2 分钟云端免费打包出安卓 APK（免装 Android Studio）

1. 打开 [GitHub](https://github.com) 并登录账号，点击右上角 **`+` → `New repository`** 新建一个仓库（仓库名随便填，比如 `tomato-tool`，公开或私有都可以）。
2. 把本文件夹里的**全部文件**（特别注意包含隐藏目录 `.github/workflows/build-apk.yml`、根目录 `index.html` 和整个 `android/` 文件夹）上传到该仓库：
   - **方法 A（网页上传）**：在仓库页面点 `uploading an existing file`，把文件夹内容拖进去提交；注意如果网页拖拽漏掉 `.github` 隐藏目录，可以在仓库网页点 `Add file → Create new file`，输入路径 `.github/workflows/build-apk.yml` 并把本地文件内容粘贴进去。
   - **方法 B（Git 命令行，推荐，不会漏隐藏目录）**：在本文件夹打开终端执行 `git init && git add . && git commit -m "init"` 后推送到你的仓库。
3. 上传完成后，点击仓库顶部的 **`Actions`** 标签页：
   - 会看到 **`构建安卓 APK（番茄图工坊）`** 自动开始运行（约 1~2 分钟）。
   - 如果没自动触发，点左侧工作流名称 → 右侧 **`Run workflow`** 手动点一下运行。
4. 出现绿色对勾 ✅ 后，点进这次运行记录，拉到页面最底部的 **`Artifacts`**，点击 **`TomatoImageTool-APK`** 下载压缩包，解压得到 `TomatoImageTool-Release.apk`，发到手机直接安装即可！

---

## 二、安装成 APK 后的原生专属功能

- **完全离线硬解 HEIC**：Android 9 及以上直接调用系统原生 `ImageDecoder` 硬解 `.heic` / `.heif` / `.webp` / `.avif` / `.image`，断网也能秒开。
- **一键直接保存到手机相册**：点「保存」直接写入 `相册 / 番茄图工坊`（Android 10+ 免权限弹窗），支持批量直存。
- **接收系统分享**：在抖音、相册或文件管理器里选图片 → 点「分享」→ 选 **番茄图工坊**，直接打开自动解码还原。
- **体积超小**：零第三方臃肿库，打包后体积约 200~400 KB，全程本地运算不上传图片。

---

## 三、不用打包 APK，手机也能直接用

- **同一 Wi-Fi 手机直连**：电脑双击运行 [手机局域网启动.bat](./手机局域网启动.bat)，手机浏览器输入窗口显示的 `http://192.168.x.x:8765/` 即可。
- **直接发网页文件**：把根目录的 `index.html` 发到手机用浏览器打开。
