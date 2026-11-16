# Fragment v2.3.3 发布说明

## 重构：Markdown 阅读模式改用离线 KaTeX

原生 Compose 解析器无法完整排版矩阵、`aligned` 多行对齐、`cases`、`array` 以及 `\mathbb`/`\mathfrak`/`\mathcal` 等数学字体，因此阅读模式改为 **WebView + 内置 KaTeX**，编辑模式保持纯原生 Compose 不变。

### 1. 完全离线的公式渲染
- 所有前端资源随 APK 打包，位于 `assets/math/`：`markdown-it`、`markdown-it-texmath`、`katex`、`copy-tex` 以及 KaTeX 全套 20 个 `.woff2` 字体（含 `KaTeX_AMS`、`KaTeX_Fraktur`、`KaTeX_Caligraphic`），总大小约 0.7 MB，不依赖任何 CDN。
- KaTeX 配置 `throwOnError: false`、`output: 'html'`；分隔符同时支持 `$...$`、`$$...$$`、`\(...\)`、`\[...\]` 与 `\begin{...}` 环境。
- 超宽公式（大矩阵、长多行推导）在公式块内部横向滑动，不撑破屏幕。
- `\text{中文}` 在 KaTeX 字体缺字形时回退到系统中文字体，避免方块字。

### 2. Compose 集成与单层滚动
- 新增 `MarkdownWebView`：`AndroidView` + `WebViewAssetLoader`（`https://appassets.androidplatform.net/` 映射 `assets/`，规避 `file://` 的字体跨域限制）。
- 阅读模式只有一层滚动：标签、标题、正文全部在 WebView 内一并渲染，顶部 Save 栏和日期/撤销/搜索工具栏保持固定，不再出现 Compose 滚动套 WebView 滚动的双层卡顿。
- 安全与离线：`blockNetworkLoads = true`、关闭文件/内容访问、所有非本地资源请求直接返回空响应；WebView 销毁时 `destroy()` 释放内存。

### 3. 阅读态页内搜索
- 阅读模式下放大镜仍可用：输入关键词后由页面脚本遍历文本节点包裹 `<mark>` 高亮，并 `scrollIntoView` 到当前匹配。
- 高亮会跳过 KaTeX 公式内部节点，不会破坏公式结构；匹配计数改为页面内实际命中数，上/下一个按钮同样生效。

### 4. 视觉对齐
- `theme.css` 复刻暖白纸张风格：背景 `#F7F6F2`、正文 `#1E1D1B`、`line-height: 1.72`、暖金色引用块左边框与浅米色圆角代码块、行内代码底色，标签胶囊与标题配色与编辑态一致。

**版本号：** 2.3.3 (versionCode 17)  
**最低支持系统：** Android 7.0 (API 24)
