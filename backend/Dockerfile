# Build from the repository root: the image needs api/ and processes/ too.
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /src/backend
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
COPY api ../api
COPY processes/bpmn ../processes/bpmn
COPY processes/dmn ../processes/dmn
COPY backend/src src
# Tests run in CI and need Docker themselves, so the image build skips them.
RUN --mount=type=cache,target=/root/.m2 \
    sh mvnw -B -ntp -q package -Dmaven.test.skip=true \
    && java -Djarmode=tools -jar target/paper-trail-backend.jar extract --layers --launcher --destination layers

FROM eclipse-temurin:25.0.5.1_2-jre-noble
# Security fixes that are newer than the base image. Docker caches this step: build with --no-cache to get the latest.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*
RUN useradd --system --no-create-home app && mkdir -p /data/documents && chown app /data/documents
WORKDIR /app
COPY --from=build /src/backend/layers/dependencies/ ./
COPY --from=build /src/backend/layers/spring-boot-loader/ ./
COPY --from=build /src/backend/layers/snapshot-dependencies/ ./
COPY --from=build /src/backend/layers/application/ ./
USER app
ENV SERVER_PORT=8080 DOCUMENTS_DIRECTORY=/data/documents
EXPOSE 8080
HEALTHCHECK --interval=3s --timeout=5s --start-period=60s --retries=20 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/$SERVER_PORT && printf 'GET /actuator/health/readiness HTTP/1.0\r\n\r\n' >&3 && grep -q '\"UP\"' <&3"]
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
