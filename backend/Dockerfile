# 构建上下文必须是仓库根目录：docker build -f backend/Dockerfile .
# 镜像使用 JDK 21。这里不安装 pi_agent_rust。
# 0.9.0 的二进制按操作系统和 CPU 架构区分，macOS arm64 包不能放进 Linux 镜像。
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml pom.xml
COPY backend backend
RUN mvn -pl backend/research-bootstrap -am -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/backend/research-bootstrap/target/airp-backend.jar /app/airp-backend.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/airp-backend.jar"]
