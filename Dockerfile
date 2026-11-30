FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn --batch-mode --no-transfer-progress clean verify

FROM eclipse-temurin:21-jre-jammy
LABEL org.opencontainers.image.source="https://github.com/muhammadwali0/atlas" \
      org.opencontainers.image.title="ATLAS" \
      org.opencontainers.image.description="Terminal-based workload scheduling simulator" \
      org.opencontainers.image.licenses="GPL-3.0-only"
WORKDIR /app
RUN groupadd --gid 10001 atlas && useradd --uid 10001 --gid atlas --no-create-home atlas \
    && mkdir -p /app/data && chown atlas:atlas /app/data
COPY --from=build /build/target/atlas-terminal-jar-with-dependencies.jar /app/atlas.jar
COPY LICENSE /app/LICENSE
USER 10001:10001
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "/app/atlas.jar"]
