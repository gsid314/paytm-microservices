FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S paytm && adduser -S paytm -G paytm
USER paytm
COPY target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
