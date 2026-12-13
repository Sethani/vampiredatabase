FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw mvnw
COPY mvnw.cmd mvnw.cmd
COPY pom.xml pom.xml
COPY LICENSE NOTICE ./
COPY licenses licenses
COPY generated-sources generated-sources
COPY openapi openapi
COPY scripts/GenerateDevJwtKeys.java scripts/GenerateDevJwtKeys.java
COPY src src

RUN mvn -B -DskipTests package
RUN javac -d /key-tools scripts/GenerateDevJwtKeys.java

FROM python:3.13-alpine AS inspected
COPY --from=build /workspace/target/quarkus-app/ /quarkus-app/
COPY scripts/check-distribution.py /check-distribution.py
RUN python /check-distribution.py /quarkus-app

FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=inspected /quarkus-app/ /app/
COPY --from=build /key-tools/ /opt/key-tools/
COPY docker/api/entrypoint.sh /opt/api-entrypoint.sh
COPY LICENSE NOTICE /usr/share/licenses/vampiredatabase/
COPY licenses/ /usr/share/licenses/vampiredatabase/licenses/

EXPOSE 8080

ENTRYPOINT ["sh", "/opt/api-entrypoint.sh"]
