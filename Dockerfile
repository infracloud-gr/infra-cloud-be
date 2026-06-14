FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]

sudo gluster volume create cloud-image replica 2 \
storage1:/data/brick2 \
storage2:/data/brick2 \
force