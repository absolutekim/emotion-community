FROM node:22-bookworm-slim AS build
WORKDIR /app
COPY myapp/package.json myapp/package-lock.json ./
RUN npm ci
COPY myapp/ ./
RUN npm run build

FROM nginx:1.27-alpine
COPY docker/web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html