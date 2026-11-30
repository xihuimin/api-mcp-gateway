FROM node:24-bookworm-slim AS build
WORKDIR /app
COPY gateway-web/package.json gateway-web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY gateway-web/ ./
RUN npm run build

FROM nginx:1.30-alpine
COPY gateway-web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/ /usr/share/nginx/html/
