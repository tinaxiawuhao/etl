FROM pgvector/pgvector:pg16

ENV TZ=Asia/Shanghai

EXPOSE 5432

HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
  CMD pg_isready -U nxin -d nxin || exit 1
