# MCP Gateway 管理台

[English](README.md) · **简体中文**

独立的 Vue 3 前端，通过管理 REST API 连接 MCP Gateway。可管理网关、OpenAPI 来源、已发布工具和 API Key，并在配置模型后使用 AI 工具调试。

## 本地启动

1. 按项目 README 的 [本机启动](../README.zh-CN.md#本机启动) 步骤启动后端并初始化管理账户。默认后端地址为 `http://127.0.0.1:8080`。
2. 在本目录使用 Node.js 22.12 或更高版本，运行以下命令。

   ```sh
   npm ci
   npm run dev
   ```

3. 打开 Vite 输出的地址（默认 `http://127.0.0.1:5173`），用管理账户登录。

开发和构建预览期间，Vite 将同源的 `/admin` 请求转发给后端。如果后端使用其他端口，在本目录的 `.env.local` 中设置 `GATEWAY_API_TARGET=http://127.0.0.1:8081`。

## Docker Compose 启动

按项目 README 的 [Docker Compose 启动](../README.zh-CN.md#docker-compose-启动) 步骤配置仓库根目录的 `.env`，再在根目录运行 `docker compose up --build -d`。Compose 会构建并启动管理台镜像，与网关、MySQL 和 Redis 一起运行。

打开 `http://127.0.0.1:5173` 并登录。管理台由 Nginx 提供静态文件，并通过同源的 `/admin` 和 MCP 路径将请求转发到网关容器。

## 导入来源与管理工具

在网关工作区选择「导入 OpenAPI」，填写来源标识，然后上传 JSON/YAML 文件或填写文档 URL。支持 OpenAPI 3.0 和 3.1。导入会发布规范中所有受支持的操作。使用同一来源标识重新导入会更新该来源，并保留已有工具的人工停用状态。

在工具列表点击工具名，可查看 OpenAPI 原始操作、路径级参数和 MCP `inputSchema`。可逐个启停或删除工具，也可在来源列表停用整个来源。删除工具会保留来源原文和调用历史，重新导入包含该操作的规范会重新发布工具。

## MCP 客户端配置

将鼠标悬停在网关工具栏最右侧的三点按钮上（触屏设备可轻点），选择「MCP 配置」，再点「复制模板」。将 JSON 粘贴到客户端，把 `YOUR_API_KEY` 替换为已获该网关授权的 Key。浏览器拒绝访问剪贴板时，页面会选中模板全文，供手动复制。「网关设置」中灰色的网关标识也可选中复制。模板服务名使用当前网关标识，默认地址使用管理台站点的协议、域名和端口，路径为 `/mcp/{gatewayId}`。

构建前可设置 `VITE_GATEWAY_MCP_PATH`，例如 `/api/mcp` 或 `https://mcp.example.com/mcp`。使用 Compose 时在根目录的 `.env` 中设置并重新构建。项目自带的代理会将同源前缀转发至后端的 `/mcp`。使用完整 URL 时，需在该域名提供 MCP 服务。

## API Key 管理

创建和列表分别使用 `POST /admin/keys` 和 `GET /admin/keys`。通过 `GET`、`PUT /admin/keys/{id}/gateways` 查询或替换授权范围。通过 `GET /admin/rate-limits/defaults` 查询默认额度，使用 `PUT /admin/keys/{id}/rate-limit` 修改单个 Key 的额度。

有效、已过期和历史已撤销的 Key 均可点击「删除」。确认后会永久删除该 Key 及其全部网关授权，并保留历史调用日志。`DELETE /admin/keys/{id}` 无需请求体，成功返回 200，未登录返回 401，Key 不存在或属于其他用户时返回 403。原 Key 的下一次 MCP 请求返回 401。

## 限流配额

创建 API Key 时选择要授权的网关，并可沿用后端默认值或自定义额度。列表的「限流配额」列显示实际生效的额度，点击操作列的「设置配额」可修改。勾选「使用默认值」可恢复默认，额度设为 `0` 时禁止调用。同一 Key 在所有获授权网关中的工具调用共享这份小时额度。

## AI 工具调试

在网关工作区选择已启用的网关，从三点菜单选择「AI 工具调试」，再输入已授权的 MCP API Key。在「连接配置」中可查看模型。输入问题，或点选 API 来源示例后发送。从任一回答选择「查看工具调用」可回看该轮的参数、结果、耗时和错误码。窄屏可在「调试对话」与「工具调用」间切换。「清空会话」会清除对话、草稿和调用明细，保留已输入的 Key。调试会话通过 MCP 端点发现和调用当前 API Key 可访问的已发布工具。

在后端配置模型名、服务凭据和模型接口地址。模型服务需要支持 Chat Completions 的工具调用。使用 Docker Compose 时，可在仓库根目录的 `.env` 中配置。直接运行 JAR 或从 IDE 启动时，通过后端进程的环境变量配置。

| 环境变量 | 用途 |
| --- | --- |
| `AI_DEBUG_MODEL` | 模型名，未设置时读取 `OPENAI_MODEL` |
| `AI_DEBUG_API_KEY` | 模型服务凭据，未设置时读取 `OPENAI_API_KEY` |
| `AI_DEBUG_BASE_URL` | 模型接口根地址，可回退到 `OPENAI_BASE_URL`。Compose 默认使用 `https://api.openai.com/v1`。直接运行 JAR 或从 IDE 启动时需提供其中一个变量 |
| `AI_DEBUG_MCP_BASE_URL` | 可选的 MCP 网关根地址，默认使用后端当前监听端口的本机回环地址 |

模型 API Key 由后端用于模型请求。页面输入的 MCP API Key 用于实际 MCP HTTP 请求，每个对话回合建立并结束一个 MCP 会话。

## 构建

`npm run build` 执行类型检查，并将前端构建到 `dist/`。部署时由 Web 服务器提供这些静态文件，并将同源的 `/admin` 和 MCP 路径转发到后端。
