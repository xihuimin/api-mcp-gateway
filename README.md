# API MCP Gateway

[![CI status](https://github.com/xihuimin/api-mcp-gateway/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/xihuimin/api-mcp-gateway/actions/workflows/ci.yml)

**English** · [简体中文](README.zh-CN.md)

An OpenAPI-to-MCP gateway built with Java 17 and Spring Boot, with a Vue management console.

## Petstore demo

![Petstore demo showing the import, the AI debugger and its MCP tool calls](docs/media/petstore-demo.gif)

After importing the Petstore OpenAPI file, open the console’s AI tool debugger and ask `deepseek-flash` to list sold pets. The call details show how the model finds `findPetsByStatus` with `get_api_info` and passes the returned endpoint ID to `execute_api`. [Download the 40-second MP4](docs/media/petstore-demo.mp4?raw=true).

## Features

- **Two MCP tools for the entire API catalog.** As you publish more endpoints, `tools/list` still returns just two tool definitions. Clients fetch endpoint schemas on demand.

  - `get_api_info` lists available API sources, searches endpoints by source, keyword, or tag, and pages through matches. Pass an `endpoint_id` to inspect that endpoint’s input schema and parameter bindings.
  - `execute_api` calls a published endpoint with its string `endpoint_id` and `arguments`. Clients that already know the ID and inputs can call it directly.

- Import OpenAPI 3.0 or 3.1 in JSON or YAML from a file or URL. Publish supported operations in the endpoint catalog, including operations with scalar array query parameters.
- Use MCP Streamable HTTP to discover tools and call downstream APIs. Each POST accepts one JSON-RPC object. A top-level array returns JSON-RPC error `-32600`.
- Manage gateways, imported sources, tool availability, and gateway-scoped API keys in the console. Redis stores MCP sessions and enforces hourly quotas per key.
- Inspect the original OpenAPI operation and MCP input schema for each tool. Configure a model to use the console’s AI tool debugger.
- Configure downstream timeouts and retries. The gateway also supports circuit breaking and records calls in MySQL.

## Quick start

### Run locally

Use JDK 17 and Maven. Start a local MySQL 8.4 instance and Redis 7. Create an empty `mcp_gateway` database and run the scripts in [docker/migrations](docker/migrations) in version order. For an existing V001 database, apply [V002](docker/migrations/V002__remove_tool_call_audit_duration.sql) before starting the updated server. This drops the historical audit duration column.

From the repository root, replace the example credentials with your MySQL account and the credentials you want for the initial admin account. Redis defaults to `localhost:6379`. Set `REDIS_HOST`, `REDIS_PORT`, or `REDIS_PASSWORD` as needed.

```sh
export DB_URL='jdbc:mysql://localhost:3306/mcp_gateway?serverTimezone=UTC'
export DB_USERNAME='your-mysql-user'
export DB_PASSWORD='your-mysql-password'
export GATEWAY_BOOTSTRAP_USERNAME='your-admin-user'
export GATEWAY_BOOTSTRAP_PASSWORD='your-admin-password'

mvn -DskipTests package && java -jar gateway-bootstrap/target/api-mcp-gateway.jar
```

In a second terminal at the repository root, use Node.js 22.12 or newer to start the console.

```sh
cd gateway-web
npm ci && npm run dev
```

Open the URL printed by Vite, which defaults to `http://127.0.0.1:5173`.

### Run with Docker Compose

Use Docker with the `docker compose` command available.

1. For the first run, copy `.env.example` to `.env` in the repository root. Set `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `GATEWAY_BOOTSTRAP_USERNAME`, and `GATEWAY_BOOTSTRAP_PASSWORD`.
2. Run this command from the repository root.

   ```sh
   docker compose up --build -d
   ```

   Compose starts the console, gateway, MySQL, and Redis. MySQL initializes the database on the first start with a new data volume. Once the services are running, open the console at `http://127.0.0.1:5173`.

When upgrading a Compose project that used the `gateway-server` service name, run `docker compose up --build -d --remove-orphans` once to replace it with `gateway`.

### Try an MCP tool

1. Open the console and sign in with the admin credentials you configured.
2. Create a gateway and leave it enabled. In the import dialog, enter a source identifier such as `petstore` and upload the Petstore example [`petstore-openapi.yaml`](examples/petstore-openapi.yaml). The example includes read and write operations. Issue an API key scoped to that gateway.
3. Hover over the three-dot menu at the right end of the gateway toolbar and select **MCP configuration** (`MCP 配置`). Copy the template into your MCP client and replace `YOUR_API_KEY` with the key you just issued.
4. `tools/list` returns `get_api_info` and `execute_api`. Call `get_api_info` with `{"source":"petstore","keyword":"findPetsByStatus"}` and copy the returned string `endpoint_id`. Call `execute_api` with `{"endpoint_id":"<id>","arguments":{"status":"sold"}}`. The result depends on the public Petstore service.

For console development and deployment, see the [frontend guide](gateway-web/README.md).

## Scope

`get_api_info` and `execute_api` share the API key’s hourly quota. Listing sources, searching, fetching another page, and looking up endpoint details each use one call. Once a request passes the MCP tool-call format check, the gateway charges one call before validating the tool arguments. An invalid endpoint ID or an unavailable endpoint still counts. An unknown tool name also uses one call. When the quota is exhausted, the gateway returns a rate-limit error before reading the catalog or endpoint. Each read checks the current key grant and endpoint publication in the same snapshot.

An API key can access all available tools in its authorized gateways. Import publishes every supported operation in the document. To limit exposure, import a document containing only the intended operations or disable individual tools in the console. Keep the local Compose deployment bound to loopback, and restrict which services it can reach before deploying it for other users.

## License

[Apache License 2.0](LICENSE).
