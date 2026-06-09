FROM eclipse-temurin:23-jdk-alpine

WORKDIR /app

COPY target/*.jar ./app.jar

ENV JAVA_OPTS=""
ENV SPRING_CONFIG_LOCATION=classpath:/application.properties

EXPOSE 8082

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
