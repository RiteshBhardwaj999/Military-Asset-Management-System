# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# Backend: Spring Boot 4 on Java 27
#   stage 1 builds the jar with the Maven wrapper (dependency cache mounted)
#   stage 2 runs it on a slim JRE as a non-root user
# ---------------------------------------------------------------------------
FROM eclipse-temurin:27-jdk AS build
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline || true

COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
 && cp target/*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:27-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app

# Copy layers least-to-most frequently changed for better image caching
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD wget -qO- http://127.0.0.1:${PORT:-8080}/actuator/health | grep -q UP || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
