FROM gradle:8.14.2-jdk17 AS build
WORKDIR /workspace
COPY . .
RUN ./gradlew :backend:installDist --no-daemon

FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r mintara && useradd -r -g mintara mintara
WORKDIR /app
COPY --from=build /workspace/backend/build/install/backend/ /app/
RUN mkdir -p /var/lib/mintara/uploads && chown -R mintara:mintara /app /var/lib/mintara
USER mintara
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD curl -fsS http://127.0.0.1:8080/health || exit 1
ENTRYPOINT ["/app/bin/backend"]
