# Fragment v2.3.4 发布说明

## 界面重构：Data 页对齐新的暖白极简设计

只改视觉表现，业务逻辑一行未动：Notes / Tags / Untagged 数字仍实时来自数据库（`notes.size`、`tags.size`、`noteTagsMap` 统计的未打标签数），导出格式下拉、Export ZIP（含附件清单的备份逻辑）、点击选择文件恢复备份、解析与恢复的确认弹窗、成功/失败提示全部保留。

### 1. 标题区
- 大标题改为 `Data`，右侧跟随三柱递增的浅灰统计小图标（Canvas 矢量绘制），下方副标题 `View and manage your data`。

### 2. 三栏数据概览
- 横向均分三列，列间以极细浅灰竖线分隔；每列为「暖金色图标 → 加粗大号数字 → 浅灰小字标签」。
- Notes 用线框文档图标，Untagged 用线框文件夹图标，Tags 图标按参考图重新绘制（见下）。

### 3. Tags 图标（矢量）
- 未使用位图：以 Compose `Canvas` 按参考图绘制——旋转 -45° 的标签轮廓（右上角圆角、左下为尖角），内部右上角一个实心圆点，线条粗细与另外两个统计图标一致，任意分辨率下清晰。

### 4. Export Notes Archive
- 左侧暖金色上传托盘图标 + 主标题 + 副标题 `Export your notes, tags and tasks`。
- 两个并排胶囊按钮：左边是浅米白底的下拉框（文档图标 + 当前格式 + 下拉箭头，菜单里仍是原有的 Plain Text (.txt) / Markdown (.md)），右边是暖杏色 `Export ZIP` 按钮（下载图标），点击仍走原来的导出确认弹窗。

### 5. Restore from Backup
- 左侧暖金色下载托盘图标 + 主标题 + 副标题 `Bring back your archive`。
- 大号圆角虚线卡片，居中显示带向上箭头的文档图标与 `Tap to select a file or drop it here`，点击仍打开系统文件选择器；选中文件后的摘要与 `Restore Data` 按钮保持原样。

### 6. 底栏
- 选中的 Tab 下方新增 16dp 暖金色短横线指示器，与参考图一致。

**版本号：** 2.3.4 (versionCode 18)  
**最低支持系统：** Android 7.0 (API 24)
