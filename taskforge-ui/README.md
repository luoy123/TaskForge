# taskforge-ui

TaskForge 前端工程，基于 **Vue 3 + Vite 8 + Pinia + Vue Router + Element Plus** 构建，采用 Apple / macOS HIG 极简专业视觉风格，支持浅色 / 深色主题无缝切换。

> 本目录与后端同仓并列于仓库根目录，**请勿**将其加入父 `pom.xml` 的 `<modules>`。

---

## 技术栈

| 类别 | 选型 |
| :--- | :--- |
| 核心框架 | Vue 3.5（`<script setup>`）、Vite 8.2 |
| UI 与样式 | Element Plus 2.14、`@element-plus/icons-vue`、Sass（CSS 变量主题体系） |
| 状态与路由 | Pinia 4.0、Vue Router 4.6（支持后端菜单动态路由） |
| 网络与通信 | Axios 1.20、原生 WebSocket（站内信实时推送） |

## 本地开发

```bash
# 1. 先启动后端服务（默认端口 1234）
# 2. 安装依赖并启动前端
cd taskforge-ui
npm install
npm run dev
```

启动后访问 `http://localhost:5173`。  
开发代理配置位于 [vite.config.js](./vite.config.js)：
- `/dev-api` → `http://localhost:1234`（已开启 `ws: true` 支持 WebSocket 代理）
- `/doc.html`、`/v3/api-docs`、`/webjars`、`/swagger-ui` → `http://localhost:1234`（支持内嵌 Knife4j 接口文档页）

## 常用脚本

| 命令 | 说明 |
| :--- | :--- |
| `npm run dev` | 启动 Vite 开发服务器（热更新） |
| `npm run build` | 生产环境构建，产物输出至 `dist/` |
| `npm run preview` | 本地预览生产构建产物 |

## 目录结构

```text
src/
├── api/            # 按业务域划分的后端接口封装（auth / system / project / workflow / oa / ...）
├── assets/         # 静态资源
├── components/     # 通用与业务组件（iFrame / 文件按钮 / 项目抽屉 / 审批组件 / 消息抽屉）
├── directive/      # 自定义指令（v-hasPermi 按钮级权限控制）
├── layout/         # 应用主布局（可折叠轻毛玻璃侧栏、面包屑顶栏、主题切换与消息入口）
├── router/         # 常量路由与全局前置守卫（动态路由注入）
├── stores/         # Pinia 状态管理（user / permission / theme）
├── styles/         # 全局样式底座（tokens / element-override / page-common / index）
├── utils/          # Axios 拦截器、Token、下载、权限辅助、树工具与 WebSocket 客户端
└── views/          # 页面视图（login / home / project / workflow / document / materials / public / system / monitor / tool / error）
```

## 主题与权限约定

- **浅色 / 深色主题**：由 `src/stores/theme.js` 管理，持久化至 `localStorage['taskforge-theme']`，通过切换 `html.dark` 与 Element Plus `dark/css-vars.css` 联动，所有页面样式统一使用 `--tf-*` / `--el-*` 语义变量。
- **权限控制**：路由级权限由 `src/stores/permission.js` 根据 `GET /getRouters` 动态生成，操作按钮级权限通过 `v-hasPermi` 指令控制。
