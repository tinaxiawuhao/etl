FROM pgvector/pgvector:pg16

ENV TZ=Asia/Shanghai

# 将初始化脚本打包进镜像，避免 Linux 宿主机文件缺失导致自动创建目录的问题
COPY docker/postgres/00-create-extension.sql /docker-entrypoint-initdb.d/00-create-extension.sql
COPY init.sql /docker-entrypoint-initdb.d/01-init.sql
COPY quartz.sql /docker-entrypoint-initdb.d/02-quartz.sql
RUN chmod 644 /docker-entrypoint-initdb.d/*.sql

EXPOSE 5432

HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
  CMD pg_isready -U nxin -d nxin || exit 1
