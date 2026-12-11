# Etapa 1: compila o projeto com Maven
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Baixa as dependências primeiro (fica em cache se o pom.xml não mudar)
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

# Compila e gera o .jar (os testes rodam no CI/local, não no deploy)
COPY src src
RUN ./mvnw -B -q -DskipTests package

# Etapa 2: imagem final, só com o Java e o .jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Perfil de produção e limite de memória para o plano free do Render
ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
