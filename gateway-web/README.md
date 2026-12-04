# MCP Gateway Console

**English** · [简体中文](README.zh-CN.md)

The Vue 3 console uses the gateway's admin REST API to manage gateways, OpenAPI sources, published tools, and API keys. Configure a model to use AI tool debugging.

## Run locally

1. Follow the project's [local startup steps](../README.md#run-locally) to start the backend and create the initial admin account. The backend defaults to `http://127.0.0.1:8080`.
2. In this directory, use Node.js 22.12 or newer and run the following commands.

   ```sh
   npm ci
   npm run dev
   ```

3. Open the URL printed by Vite, which defaults to `http://127.0.0.1:5173`, and sign in with the admin credentials.

During development and build previews, Vite proxies same-origin `/admin` and MCP requests to the backend. If the backend uses a different port, set `GATEWAY_API_TARGET=http://127.0.0.1:8081` in this directory's `.env.local`.

## Run with Docker Compose

Follow the project's [Docker Compose setup](../README.md#run-with-docker-compose) to configure `.env` in the repository root. From the root, run `docker compose up --build -d` to build and start the console alongside the gateway, MySQL, and Redis.

Open `http://127.0.0.1:5173` and sign in. Nginx serves the console's static files and forwards same-origin `/admin` and MCP requests to the gateway container.

## Import sources and manage tools

In the gateway workspace, select **Import OpenAPI** (`导入 OpenAPI`). Enter a source identifier, then upload a JSON or YAML file or enter the document URL. The gateway supports OpenAPI 3.0 and 3.1 and publishes every supported operation in the document. Reimporting with the same identifier updates the source and leaves manually disabled tools disabled.

Select a tool name to view the original OpenAPI operation, path-level parameters, and MCP `inputSchema`. You can enable, disable, or delete individual tools, or disable an entire source from the source list. Deleting a tool preserves the source document and call history. Reimport a document containing the operation to publish the tool again.

## MCP client configuration

Hover over the three-dot button at the right end of the gateway toolbar (tap it on a touchscreen), then select **MCP configuration** (`MCP 配置`). **Copy template** copies the displayed JSON. Replace `YOUR_API_KEY` in your client with a key authorized for this gateway. If the browser blocks clipboard access, the console selects the template for manual copying. The server name is the selected gateway ID. In **Gateway settings**, you can also select and copy the read-only gateway ID. The default URL uses the console's origin and `/mcp/{gatewayId}`.

Set `VITE_GATEWAY_MCP_PATH` before building to use a different public prefix, such as `/api/mcp` or `https://mcp.example.com/mcp`. Compose accepts this variable from the project's `.env`. For a same-origin path, the bundled proxy forwards it to the backend's `/mcp` endpoint. For an absolute URL, configure that host to serve MCP.

## API key management

The console uses `POST /admin/keys` to create keys and `GET /admin/keys` to list them. Read or replace gateway grants with `GET` or `PUT /admin/keys/{id}/gateways`. Read the default quota at `GET /admin/rate-limits/defaults` and change a key's quota with `PUT /admin/keys/{id}/rate-limit`.

**Delete** (`删除`) permanently deletes an active, expired, or previously revoked key and its gateway grants after confirmation. `DELETE /admin/keys/{id}` takes no body and returns 200 on success, 401 without an admin session, or 403 for a missing key or another user's key. The next MCP request with the deleted key returns 401. Historical call logs remain available.

## Rate limits

When creating an API key, select the gateways it can access and choose the default hourly quota or a custom one. The **Rate limit** (`限流配额`) column shows the effective quota. Select **Set quota** (`设置配额`) to change it, or check **Use default** (`使用默认值`) to restore the default. A quota of `0` prevents tool calls. Calls made with the same key share its hourly quota across all authorized gateways.

## AI tool debugging

Select an enabled gateway, select **AI tool debugging** (`AI 工具调试`) from its three-dot menu, and enter an MCP API key authorized for that gateway. Connection settings show the configured model. Type a question or select the API sources example, then send it. Select the tool calls beneath any reply to inspect its arguments, results, duration, and error codes. On narrow screens, switch between the conversation and tool calls. Clearing the conversation removes its messages, draft, and traces and keeps the entered key. The debugger discovers and calls published tools through the MCP endpoint using this key.

Configure the model name, service credential, and endpoint on the backend. The model service must support tool calling through Chat Completions. For Docker Compose, set the variables in the repository root's `.env`. When running the JAR directly or starting from an IDE, set them in the backend process environment.

| Environment variable | Purpose |
| --- | --- |
| `AI_DEBUG_MODEL` | Model name. Falls back to `OPENAI_MODEL` if unset. |
| `AI_DEBUG_API_KEY` | Model service credential. Falls back to `OPENAI_API_KEY` if unset. |
| `AI_DEBUG_BASE_URL` | Model API base URL. Falls back to `OPENAI_BASE_URL`. Compose defaults to `https://api.openai.com/v1`. When running the JAR directly or starting from an IDE, set one of these variables. |
| `AI_DEBUG_MCP_BASE_URL` | Optional MCP gateway base URL. Defaults to the backend's loopback address on its current listening port. |

The backend uses the model API key for model requests and the MCP API key entered in the console for MCP HTTP requests. Each chat turn opens and closes its own MCP session.

## Build and deploy

`npm run build` runs type checking and writes the production build to `dist/`. Serve those static files from a web server and proxy same-origin `/admin` and MCP requests to the gateway so that the browser sends the admin session cookie.
