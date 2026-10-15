FROM maven:4.0.0-rc-4-amazoncorretto-21 AS build

COPY src /app/src
COPY pom.xml /app

WORKDIR /app
RUN mvn clean install

FROM eclipse-temurin:21-jre-alpine

COPY --from=build /app/target/mdm-server-1.0-SNAPSHOT.jar /app/app.jar

WORKDIR /app

EXPOSE 9999

CMD ["java", "-jar", "app.jar"]