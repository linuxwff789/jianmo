# 简墨（JianMo）

原生 Android Markdown 写作应用：扁平化界面（参考纯纯写作的布局风格）、自研 Markdown 所见即所得编辑器、本地 `.md` 文件存储、WebDAV 云同步。

## 功能（v0.3.1.1）

- 原生 Compose UI（无 WebView），灰底白卡 + 圆角卡片 + 白色圆钮/胶囊按钮；编辑器内置霞鹜文楷 Lite（OFL-1.1）
- 文章默认纯文本（text）模式，点击底部 Markdown 按钮切换所见即所得编辑
- 自研 Markdown 所见即所得编辑器（不依赖 Compose Rich Editor）：标题 H1–H6、粗体、斜体、删除线、行内代码、有序/无序/任务列表、引用、代码块（语言标记）、表格（实线边框，按光标单元格插入/删除行列）、分割线、公式块、图片、链接、撤销/重做
- 篇章抽屉、搜索、摘要、新建/删除文章、废纸篓（可恢复）
- 自动保存（700ms 防抖 + 原子写入，内容未变不写盘）、字数统计
- 复制与分享：复制标题、复制正文内容（可选段落间加空行）、显示 Markdown 源码、分享正文
- 设置：主题（跟随系统/浅色/深色）、编辑字号、自动同步开关
- 云同步（WebDAV）：manifest + 内容哈希三向合并、冲突副本不覆盖、手动/自动同步

## 构建

CI：GitHub Actions `.github/workflows/android.yml`（JDK 21 + Android SDK 37）。

本地：Android Studio / JDK 17+ / Android SDK 37，运行 `./gradlew :app:assembleDebug`。

## 数据位置

`Android/data/com.linuxwff.jianmo/files/workspace/`：

- `articles/<id>.md` — 文章正文（Markdown 源码）
- `library.json` — 文章元数据（标题、时间、删除标记等）
- `.sync.json` — 上次同步的内容哈希基线

## 依赖

- [LXGW WenKai Lite](https://github.com/lxgw/LxgwWenKai-Lite) v1.530（SIL OFL 1.1，见 `LICENSE-LXGWWenKaiLite.txt`）
- Compose Multiplatform 1.12.1 / Material3
- OkHttp 4.12.0
