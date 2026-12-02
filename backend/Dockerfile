# 后端运行镜像（规划文档 8.7：eclipse-temurin:21-jre，-Xmx768m）
# 先在 backend/ 下执行 mvn -DskipTests package 生成 target/rail-drill.jar，再由 deploy/docker-compose.yml 构建
FROM eclipse-temurin:21-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xmx768m"
COPY target/rail-drill.jar /app/rail-drill.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/rail-drill.jar"]
