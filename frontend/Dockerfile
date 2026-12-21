# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# Frontend: React (Vite) build served by Nginx, which also reverse-proxies
# /api to the backend so the browser only ever talks to one origin.
# ---------------------------------------------------------------------------
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
# Leave empty to call /api on the same origin (via the Nginx proxy below)
ARG VITE_API_BASE_URL=""
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
RUN npm run build

FROM nginx:1.29-alpine
# Templates in /etc/nginx/templates are rendered with envsubst at container start
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

ENV PORT=80 \
    BACKEND_URL=http://backend:8080
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --retries=3 CMD wget -qO- http://127.0.0.1:${PORT}/ >/dev/null || exit 1
