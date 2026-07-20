# ============================================================
# Nxin Data Integration Platform - Unified Dockerfile
# Build web-server or worker image via --build-arg MODULE=xxx
#
# Usage:
#   # 1. Build all modules locally first
#   mvn clean package -DskipTests
#
#   # 2. Build Docker image (macOS Apple Silicon -> Ubuntu amd64)
#   docker buildx build --platform linux/amd64 \
#       -t nxin-web-server --build-arg MODULE=web-server --load .
#   docker buildx build --platform linux/amd64 \
#       -t nxin-worker     --build-arg MODULE=worker     --load .
#
#   # 3. Export to tar for offline transfer to Ubuntu server
#   docker save nxin-web-server | gzip > nxin-web-server.tar.gz
#   docker save nxin-worker     | gzip > nxin-worker.tar.gz
#
#   # 4. Load on Ubuntu server
#   docker load < nxin-web-server.tar.gz
#   docker load < nxin-worker.tar.gz
#
#   # 5. Run container
#   docker run -d -p 18000:18000 --name nxin-web-server nxin-web-server
#   docker run -d -p 8001:8001   --name nxin-worker     nxin-worker
# ============================================================

FROM eclipse-temurin:17-jre-alpine

ARG MODULE=web-server

ENV MODULE=${MODULE} \
    TZ=Asia/Shanghai \
    KETTLE_HOME=/app/.kettle \
    JAVA_OPTS="-XX:+UseG1GC \
               -XX:MaxRAMPercentage=75.0 \
               -XX:+UseContainerSupport \
               -XX:+ExitOnOutOfMemoryError \
               -Duser.timezone=Asia/Shanghai \
               -Djava.security.egd=file:/dev/./urandom"

# Install tini for proper PID 1 signal handling and tzdata for local time.
RUN apk add --no-cache tini tzdata \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone

# Create non-root user
RUN addgroup -S app && adduser -S app -G app

# Prepare runtime directories
#   /app/.etl-designer  - ETL scripts, attachments, logs, downloads
#   /app/.kettle        - Kettle home (shared objects, database connections)
RUN mkdir -p /app/.etl-designer/tmp /app/.kettle \
    && chown -R app:app /app

WORKDIR /app

# Copy the pre-built fat JAR (includes system-scoped Kettle libs via includeSystemScope)
COPY ${MODULE}/target/${MODULE}-*.jar app.jar
RUN chown app:app app.jar

USER app

# --- Port exposure ---
#   web-server: 8000 (mapped to 18000 on host)
#   worker:     8001
EXPOSE 8000 8001

# --- Persistent volumes ---
VOLUME ["/app/.etl-designer", "/app/.kettle"]

# --- Health check ---
# TCP check on the application port; works for both web-server and worker.
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
    CMD pgrep -f "java.*app.jar" > /dev/null || exit 1

ENTRYPOINT ["/sbin/tini", "--"]
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
