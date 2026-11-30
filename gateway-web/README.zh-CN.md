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

开发和构建预览期间，Vite 将同源的 `/admin` 请求转发给后端。如果后端使用其他端口，在本目录的 `.env.local` 中设置 `GATEWAY_API_TARGET=http://127.0.0.1:8081`。如果后端自定义了 MCP 路径前缀，可设置 `VITE_GATEWAY_MCP_PATH` 来同步页面显示的地址。

## Docker Compose 启动

按项目 README 的 [Docker Compose 启动](../README.zh-CN.md#docker-compose-启动) 步骤配置仓库根目录的 `.env`，再在根目录运行 `docker compose up --build -d`。Compose 会构建并启动管理台镜像，与网关、MySQL 和 Redis 一起运行。

打开 `http://127.0.0.1:5173` 并登录。管理台由 Nginx 提供静态文件，并通过同源的 `/admin` 路径将管理请求转发到网关容器。

## 导入来源与管理工具

在网关工作区选择「导入 OpenAPI」，填写来源标识，然后上传 JSON/YAML 文件或填写文档 URL。支持 OpenAPI 3.0 和 3.1。导入会发布规范中所有受支持的操作。使用同一来源标识重新导入会更新该来源，并保留已有工具的人工停用状态。

在工具列表点击工具名，可查看 OpenAPI 原始操作、路径级参数和 MCP `inputSchema`。可逐个启停或删除工具，也可在来源列表停用整个来源。删除工具会保留来源原文和调用历史，重新导入包含该操作的规范会重新发布工具。

## 限流配额

创建 API Key 时选择要授权的网关，并可沿用后端默认值或自定义额度。列表的「限流配额」列显示实际生效的额度，点击操作列的「设置配额」可修改。勾选「使用默认值」可恢复默认，额度设为 `0` 时禁止调用。同一 Key 在所有获授权网关中的工具调用共享这份小时额度。

## AI 工具调试

在网关工作区选择已启用的网关，打开「AI 工具调试」并输入已授权的 MCP API Key。管理台会自动显示后端配置的模型，回答旁边会列出本轮工具调用的参数、结果和耗时。调试会话通过 MCP 端点发现和调用当前 API Key 可访问的已发布工具。

在后端配置模型名、服务凭据和模型接口地址。模型服务需要支持 Chat Completions 的工具调用。使用 Docker Compose 时，可在仓库根目录的 `.env` 中配置。直接运行 JAR 或从 IDE 启动时，通过后端进程的环境变量配置。

| 环境变量 | 用途 |
| --- | --- |
| `AI_DEBUG_MODEL` | 模型名，未设置时读取 `OPENAI_MODEL` |
| `AI_DEBUG_API_KEY` | 模型服务凭据，未设置时读取 `OPENAI_API_KEY` |
| `AI_DEBUG_BASE_URL` | 模型接口根地址，可回退到 `OPENAI_BASE_URL`。Compose 默认使用 `https://api.openai.com/v1`。直接运行 JAR 或从 IDE 启动时需提供其中一个变量 |
| `AI_DEBUG_MCP_BASE_URL` | 可选的 MCP 网关根地址，默认使用后端当前监听端口的本机回环地址 |

模型 API Key 由后端用于模型请求。页面输入的 MCP API Key 用于实际 MCP HTTP 请求，每个对话回合建立并结束一个 MCP 会话。

## 构建

`npm run build` 执行类型检查，并将前端构建到 `dist/`。部署时由 Web 服务器提供这些静态文件，并将同一站点的 `/admin` 转发到网关后端，以便浏览器发送管理会话 Cookie。
