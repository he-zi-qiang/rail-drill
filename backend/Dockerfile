# 后端运行镜像（规划文档 8.7：eclipse-temurin:21-jre，-Xmx768m）
# V1.0 未使用容器部署，本文件仅作后端镜像草稿：先在 backend/ 下执行 mvn -DskipTests package
# 生成 target/rail-drill-0.1.0.jar，再在 backend/ 下执行 docker build -t rail-drill .（数据库需另行提供）
FROM eclipse-temurin:21-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xmx768m"
COPY target/rail-drill-0.1.0.jar /app/rail-drill.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/rail-drill.jar"]
