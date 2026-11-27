# 20 - 前端 UI 美化执行方案（Apple 极简专业风 · Cursor 版）

> **风格定位**：Apple / macOS HIG 极简专业风（Apple 浅灰画布 `#f5f5f7` + 纯白大圆角卡片 + 轻毛玻璃侧栏/顶栏 + Apple System Blue `#0071e3`），同步支持 **浅色 / 深色（macOS Dark `#0c0c0e` / `#1c1c1e`）主题切换**。
> **配合规则**：Cursor 编辑 `taskforge-ui/**` 时会自动加载 `.cursor/rules/ui-redesign.mdc`，无需每次重复贴红线。

---

## 快速模式：一把梭全站美化 Prompt（推荐直接复制）

先切分支保护现场：`git checkout -b feat/ui-redesign`，然后开一个 Cursor Agent 对话直接粘贴下面这段，让它一次性改完并跑通构建：

```text
请严格遵循 .cursor/rules/ui-redesign.mdc 和 plan/frontend/20-ui-redesign-cursor.md 中的 Apple HIG 规范与配色 Token，一次性完成整个 taskforge-ui 前端的「Apple / macOS 极简专业风 + 浅色/深色主题切换」全站美化。不要停下来问我，按下面 4 步连续做完直到 npm run build 通过：

1. 全局 Apple 设计底座与浅色/深色主题切换（让全站 39 个页面自动变高级）：
   - 新建 src/stores/theme.js，实现浅色/深色切换（默认 light，持久化到 localStorage['taskforge-theme']，切换 html.dark），并在 index.html 加防白屏闪烁内联脚本。
   - 在 src/main.js 中按顺序引入 element-plus/dist/index.css、element-plus/theme-chalk/dark/css-vars.css、./styles/index.scss。
   - 新建 src/styles/tokens.scss、src/styles/element-override.scss、src/styles/page-common.scss 并在 index.scss 引入：
     * 全局字体栈采用 Apple 体系（-apple-system, BlinkMacSystemFont, 'SF Pro Display', 'SF Pro Text', 'PingFang SC', sans-serif），开启字体平滑与 tabular-nums；
     * 定义完整的 Apple Light(:root) 与 Apple Dark(html.dark) --tf-* 变量及 Element Plus 主题覆盖：浅色画布 #f5f5f7 + 纯白卡片 #ffffff + 主色 #0071e3；深色画布 #0c0c0e + 卡片 #1c1c1e + 次级表面 #2c2c2e + 主色 #0a84ff；
     * 控件 Apple 化：卡片/弹窗温润大圆角(14px~16px)、按钮与输入框圆角(8px~10px)、极轻环境投影、表格去掉厚重网格感改为极细横向分隔线与舒适行高、流畅过渡动画；
     * 直接对全站现有通用类名（.page、.toolbar、.pager 等）在全局样式中自动赋予 Apple 风格卡片容器、内边距、边框与留白，让所有业务列表页自动统一质感，无须逐页重写复杂模板。

2. 重点精修外壳与门面页（Apple 质感拉满）：
   - 重做 src/layout/index.vue 与 SidebarItem.vue：
     * 侧边栏与顶栏采用 Apple 风格轻毛玻璃（backdrop-filter: saturate(180%) blur(20px)）+ 极细分隔线，菜单项采用圆角胶囊激活态，支持侧边栏平滑折叠/展开与极简品牌 Logo；
     * 顶栏左侧放折叠按钮 + 极简面包屑，右侧放「浅色/深色切换图标按钮」、站内消息铃铛、用户头像下拉菜单（更换头像 / 退出登录）；
     * 严格保留原有 WebSocket、未读计数、头像上传、退出登录与 SidebarItem.vue 的 resolvePath 逻辑。
   - 重做 src/views/login/index.vue：
     * Apple 官网/iCloud 登录页般的极简克制美学：柔和浅灰/微光渐变背景（深色下为沉稳深空灰黑）+ 居中精致大圆角卡片 + 充裕留白与大号清晰标题 + 右上角浅色/深色切换按钮；
     * 移除「Vue 3 + Vite + Element Plus · 对接 /login · Sprint 06 验证码」等开发占位文案，改为简洁产品副标题（如「专注协同的项目与任务工作台」）；
     * 严格保留登录、验证码刷新、redirect 跳转、注册弹窗全部脚本逻辑。
   - 重做 src/views/home/index.vue：
     * Apple 风格的干净仪表盘：顶部大字欢迎语（负字距 SF 风格）+ 4 个简洁大圆角 KPI 卡片（大号等宽数字 + 柔和系统色图标徽章 + 细腻悬停上浮）+ 常用快捷入口卡片 + 极简账号角色/权限卡片；
     * 严格保留 projectStatistics() 调用与错误处理。
   - 顺手统一美化 src/views/error/404.vue 和 src/views/error/building.vue。

3. 全站深色模式防破版扫描（src/views/** 与 src/components/**）：
   - 全局搜索 src/views/ 和 src/components/ 下所有 .vue 文件 <style> 中的硬编码颜色（如 #fff、#ffffff、#f8fafc、#e2e8f0、#64748b、#333、#0f172a 等），统一替换为 --tf-* 或 --el-* CSS 变量，确保切换深色模式时所有页面、弹窗、抽屉都没有刺眼白块或字看不清。
   - 顺手优化 src/views/project/list/index.vue 的超宽操作列（保留「任务」「编辑」「发起审批」外露，其余低频操作收进 el-dropdown「更多」菜单）。
   - 红线：严禁修改任何页面的 <script setup> 业务逻辑、API 字段、路由逻辑，严禁删除或破坏任何 v-hasPermi、v-if、:disabled。

4. 构建验证与交付汇总：
   - 在 taskforge-ui 目录执行 npm run build，如有任何 SCSS/Vite 报错立即修复直到构建完全通过。
   - 最后给我一份简短改动汇总，列出改了哪些核心文件以及我打开浏览器后快速抽查的 3 个页面即可。
```

---

## 1. Apple HIG 设计 Token 基线（浅色 / 深色对照）

| 语义用途 | CSS 变量 | Apple 浅色 (`:root`) | Apple 深色 (`html.dark`) |
| :--- | :--- | :--- | :--- |
| 品牌主色 | `--tf-primary` | `#0071e3` | `#0a84ff` |
| 主色 Hover | `--tf-primary-hover` | `#0077ed` | `#409cff` |
| 主色浅底（胶囊选中） | `--tf-primary-soft` | `rgba(0, 113, 227, 0.10)` | `rgba(10, 132, 255, 0.16)` |
| 成功 / 警告 / 危险 | `--tf-success/warning/danger` | `#34c759 / #ff9f0a / #ff3b30` | `#30d158 / #ff9f0a / #ff453a` |
| 页面画布底色 | `--tf-bg-page` | `#f5f5f7` | `#0c0c0e` |
| 卡片表面 | `--tf-bg-surface` | `#ffffff` | `#1c1c1e` |
| 表头 / 次级表面 | `--tf-bg-subtle` | `#f2f2f7` | `#2c2c2e` |
| 浮层 / 弹窗 / 下拉 | `--tf-bg-elevated` | `#ffffff` | `#2c2c2e` |
| 侧栏 / 顶栏毛玻璃 | `--tf-bg-glass` | `rgba(255, 255, 255, 0.78)` | `rgba(28, 28, 30, 0.78)` |
| 主文字 | `--tf-text-primary` | `#1d1d1f` | `#f5f5f7` |
| 次级文字 | `--tf-text-secondary` | `#6e6e73` | `#a1a1a6` |
| 弱提示文字 | `--tf-text-muted` | `#86868b` | `#6e6e73` |
| 极细边框 | `--tf-border` | `rgba(0, 0, 0, 0.08)` | `rgba(255, 255, 255, 0.10)` |
| 弱分隔线 | `--tf-border-subtle` | `rgba(0, 0, 0, 0.04)` | `rgba(255, 255, 255, 0.06)` |
| 小 / 中 / 大圆角 | `--tf-radius-sm/md/lg` | `8px / 14px / 18px` | 同左 |
| 轻环境投影 | `--tf-shadow-sm` | `0 2px 12px rgba(0, 0, 0, 0.04)` | `0 4px 16px rgba(0, 0, 0, 0.35)` |

---

## 2. 改完后如果发现局部细节不顺眼（截图微调话术）

跑完上面一把梭后，打开浏览器随便逛逛，哪里不顺眼截张图直接拖进 Cursor 对话框：

> 这是刚才改完后的实际页面截图（浅色 / 深色模式），请只调整样式细节，不动业务逻辑，继续保持 Apple 极简风格：
> 1. [具体问题，例如：深色模式下某弹窗文字偏暗]
> 2. [具体问题，例如：某表格操作列太宽或有换行]
> 改完后跑一次 `npm run build` 确认无报错。
