# Fragment v2.3.5 发布说明

## 布局优化：Data 页顶部对齐与整体呼吸感

只调整间距与容器留白，Data 页的业务逻辑（实时统计、导出格式、ZIP 导出、恢复备份）没有任何改动。

### 1. 与 Notes / Tasks 页顶部对齐
- 页面根容器顶部留白从 4dp 提升到 **28dp**，与 Notes、Tasks 页的 `contentPadding(top = 28.dp)` 完全一致，切换 Tab 时标题不再上跳。
- 标题仍是 34sp 加粗、副标题 14sp，Header 结构与另外两页保持同一套节奏。

### 2. 拉大模块间距
- 标题区 ↔ 数据统计区：22dp → **32dp**。
- 数据统计区 ↔ Export Notes Archive：30dp → **36dp**。
- Export Notes Archive ↔ Restore from Backup：30dp → **36dp**。
- 各区块内「标题 / 副标题」与下方按钮、下拉框、上传框之间：16dp → **20dp**。

### 3. 模块内部更有呼吸感
- 统计区上下各加内边距，图标 → 数字 8dp → 10dp，数字 → 标签 2dp → 3dp。
- 虚线上传框改为 **min-height 190dp** 并垂直居中内容，不再是贴顶的一小块，填满下方空间。
- 标题与副标题间距 4dp → 6dp。

### 4. 滚动与底部安全区
- 主体仍是可垂直滚动的 `LazyColumn`；底部 contentPadding 从 28dp 提升到 **110dp**，滑到底部时内容不会被底部 Tab 导航栏遮挡，小屏设备需要轻微上滑即可看全，不再为了「一屏塞下」压缩间距。

**版本号：** 2.3.5 (versionCode 19)  
**最低支持系统：** Android 7.0 (API 24)
