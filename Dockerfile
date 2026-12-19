FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/directory.jar app.jar
USER 10001
EXPOSE 8081
ENTRYPOINT ["java","-jar","app.jar","--spring.profiles.active=mysql"]
