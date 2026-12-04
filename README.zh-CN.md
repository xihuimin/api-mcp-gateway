# API MCP Gateway

[![CI 状态](https://github.com/xihuimin/api-mcp-gateway/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/xihuimin/api-mcp-gateway/actions/workflows/ci.yml)

[English](README.md) · **简体中文**

基于 Java 17 和 Spring Boot 的 OpenAPI 转 MCP 网关，附带 Vue 管理台。

## Petstore 实操演示

![Petstore 实操演示：导入 OpenAPI 规范，在 AI 工具调试中查看回答与调用明细](docs/media/petstore-demo.gif)

在管理台导入 Petstore 规范后，打开「AI 工具调试」，请 `deepseek-flash` 查询已售出的宠物。右侧的调用明细展示了模型如何用 `get_api_info` 找到 `findPetsByStatus`，再将返回的端点 ID 传给 `execute_api`。[下载 40 秒 MP4 原片](docs/media/petstore-demo.mp4?raw=true)。

## 功能

- **两个 MCP 工具覆盖整个 API 目录。** 无论发布多少个业务端点，`tools/list` 始终只返回两个工具定义，客户端按需读取端点的输入 Schema。

  - `get_api_info` 可列出可用的 API 来源，按来源、关键词或标签分页搜索端点，也可按 `endpoint_id` 查看该端点的输入 Schema 和参数绑定。
  - `execute_api` 接收字符串 `endpoint_id` 和 `arguments`，调用对应的已发布端点。已知端点 ID 和所需参数时，可以直接调用。

- 支持通过文件或 URL 导入 JSON 或 YAML 格式的 OpenAPI 3.0 和 3.1，将受支持的操作发布到端点目录，包括带标量数组查询参数的操作。
- 使用 MCP Streamable HTTP 发现工具并调用下游 API。每个 POST 请求只接受一个 JSON-RPC 对象。传入数组会返回错误码 `-32600`。
- 在管理台配置网关、管理导入来源、启停工具，并为 API Key 设置网关授权。Redis 保存 MCP 会话，并按 Key 执行小时配额。
- 在工具详情中查看 OpenAPI 原始操作和 MCP 输入 Schema。配置模型后可使用管理台的 AI 工具调试。
- 支持下游超时、重试与熔断，并把调用日志记录到 MySQL。

## 快速开始

### 本机启动

安装 JDK 17 和 Maven。启动本机的 MySQL 8.4 和 Redis 7。创建空的 `mcp_gateway` 数据库，再按版本顺序执行 [数据库迁移脚本](docker/migrations)。已有 V001 数据库在启动新版服务前执行 [V002](docker/migrations/V002__remove_tool_call_audit_duration.sql)，该迁移会删除历史审计耗时列。

在仓库根目录，将下面的示例凭据替换为实际的 MySQL 账号和要初始化的管理员凭据，再运行命令。Redis 默认连接 `localhost:6379`，可按需设置 `REDIS_HOST`、`REDIS_PORT` 或 `REDIS_PASSWORD`。

```sh
export DB_URL='jdbc:mysql://localhost:3306/mcp_gateway?serverTimezone=UTC'
export DB_USERNAME='your-mysql-user'
export DB_PASSWORD='your-mysql-password'
export GATEWAY_BOOTSTRAP_USERNAME='your-admin-user'
export GATEWAY_BOOTSTRAP_PASSWORD='your-admin-password'

mvn -DskipTests package && java -jar gateway-bootstrap/target/api-mcp-gateway.jar
```

在仓库根目录另开终端，使用 Node.js 22.12 或更高版本启动管理台。

```sh
cd gateway-web
npm ci && npm run dev
```

打开 Vite 显示的地址，默认为 `http://127.0.0.1:5173`。

### Docker Compose 启动

需要可运行 `docker compose` 命令的 Docker 环境。

1. 首次启动时，在仓库根目录将 `.env.example` 复制为 `.env`，设置 `MYSQL_ROOT_PASSWORD`、`DB_PASSWORD`、`GATEWAY_BOOTSTRAP_USERNAME` 和 `GATEWAY_BOOTSTRAP_PASSWORD`。
2. 在仓库根目录运行以下命令。

   ```sh
   docker compose up --build -d
   ```

   Compose 会启动管理台、网关、MySQL 和 Redis。MySQL 在使用新数据卷首次启动时初始化数据库。服务启动后，打开管理台 `http://127.0.0.1:5173`。

已有 Compose 项目若使用旧服务名 `gateway-server`，升级时运行一次 `docker compose up --build -d --remove-orphans`，以新服务 `gateway` 替换旧容器。

### 验证 MCP 调用

1. 打开管理台，使用已配置的管理员凭据登录。
2. 创建并启用网关。在导入窗口填写来源标识，例如 `petstore`，再上传 Petstore 示例 [`petstore-openapi.yaml`](examples/petstore-openapi.yaml)。该示例包含读写操作。创建只授权给该网关的 API Key。
3. 将鼠标悬停在网关工具栏最右侧的三点按钮上，选择「MCP 配置」，复制模板到 MCP 客户端，并将 `YOUR_API_KEY` 替换为刚创建的 Key。
4. `tools/list` 返回 `get_api_info` 和 `execute_api`。以 `{"source":"petstore","keyword":"findPetsByStatus"}` 调用 `get_api_info`，复制结果中的字符串 `endpoint_id`，再以 `{"endpoint_id":"<id>","arguments":{"status":"sold"}}` 调用 `execute_api`。结果取决于公开 Petstore 服务。

管理台的开发和部署见 [前端指南](gateway-web/README.zh-CN.md)。

## 使用范围

`get_api_info` 和 `execute_api` 共用 API Key 的小时调用额度。列来源、搜索、每次翻页和查详情各计一次。请求通过 MCP 工具调用格式校验后，网关先扣一次额度，再校验工具参数。端点 ID 无效或端点已不可用时，该次调用也计入额度。调用未知工具名也计一次。额度耗尽时，网关在读取目录或端点前返回限流结果。每次读取都在同一快照中检查 Key 授权和端点发布状态。

API Key 可访问获授权网关中的所有可用工具。导入会发布规范中所有受支持的操作。如需缩小开放范围，可导入仅包含所需操作的规范，或在管理台逐个停用工具。Compose 本地环境绑定回环地址，对其他用户部署前请限制网关可访问的下游服务。

## 许可证

[Apache License 2.0](LICENSE)。
