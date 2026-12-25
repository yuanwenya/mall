ARG JAVA_BUILD_IMAGE=docker.io/library/eclipse-temurin:17-jdk-jammy@sha256:8fa8154a51eb54bcc7d2579576ed1003beeb81e1efd6b9b2e2bee92d3e42ece3
ARG JAVA_RUN_IMAGE=docker.io/library/eclipse-temurin:17-jre-jammy@sha256:fd8fcfc0a08450cb9989b780d5c2d4e62d10d94bb7a0624e41d5431dc09fbaf9
FROM ${JAVA_BUILD_IMAGE} AS probe
WORKDIR /probe
COPY deploy/r15/HealthProbe.java .
RUN javac --release 17 HealthProbe.java

FROM ${JAVA_RUN_IMAGE}
USER root
RUN mkdir -p /app/data/exports /app/logs && chown -R 10001:10001 /app
WORKDIR /app
ARG MODULE
COPY --chown=10001:10001 ${MODULE}/target/app.jar /app/app.jar
COPY --from=probe /probe/HealthProbe.class /app/probe/HealthProbe.class
USER 10001:10001
EXPOSE 8080 8081
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=12 CMD ["env","-u","JAVA_TOOL_OPTIONS","-u","JDK_JAVA_OPTIONS","java","-Xms8m","-Xmx32m","-cp","/app/probe","HealthProbe"]
ENTRYPOINT ["java","-jar","/app/app.jar"]
