# ============================================================
# Nxin Frontend (web-ele) Dockerfile
# Multi-stage: pnpm build -> nginx serve
# ============================================================

# ── Stage 1: Build ──────────────────────────────────────────
FROM node:22-slim AS builder

ENV PNPM_HOME="/pnpm"
ENV PATH="$PNPM_HOME:$PATH"
ENV NODE_OPTIONS=--max-old-space-size=8192
ENV TZ=Asia/Shanghai

RUN corepack enable

WORKDIR /app

# Copy monorepo
COPY . /app

# Install dependencies and build web-ele
RUN --mount=type=cache,id=pnpm,target=/pnpm/store \
    pnpm install --frozen-lockfile && \
    pnpm run build --filter=@vben/web-ele

RUN echo "Frontend build success"

# ── Stage 2: Nginx ─────────────────────────────────────────
FROM nginx:stable-alpine AS production

RUN echo "types { application/javascript js mjs; }" > /etc/nginx/conf.d/mjs.conf

# Copy built dist
COPY --from=builder /app/apps/web-ele/dist /usr/share/nginx/html

# Copy nginx config (placed in build context root)
COPY nginx.conf /etc/nginx/nginx.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
