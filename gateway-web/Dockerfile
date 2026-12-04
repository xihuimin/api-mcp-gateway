FROM node:24-bookworm-slim AS build
WORKDIR /app
COPY gateway-web/package.json gateway-web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY gateway-web/ ./
ARG VITE_GATEWAY_MCP_PATH=/mcp
RUN npm run build

FROM nginx:1.30-alpine
COPY gateway-web/nginx.conf /etc/nginx/conf.d/default.conf
# Route a custom same-origin prefix to the backend's MCP endpoint.
ARG VITE_GATEWAY_MCP_PATH=/mcp
RUN case "$VITE_GATEWAY_MCP_PATH" in \
      /*) prefix=$(printf '%s' "$VITE_GATEWAY_MCP_PATH" | sed 's:/*$::'); \
          case "$prefix" in ""|*[!A-Za-z0-9._~/-]*) exit 1 ;; esac; \
          sed -i "s|location /mcp/|location $prefix/|" /etc/nginx/conf.d/default.conf ;; \
    esac
COPY --from=build /app/dist/ /usr/share/nginx/html/
