FROM eclipse-temurin:27-jre

# Install only the runtime libraries required by the application
RUN apt-get update \
    && apt-get install -y --no-install-recommends liblmdb0 liblz4-1 \
    && rm -rf /var/lib/apt/lists/*

# Create a non-root user
RUN groupadd --system app \
    && useradd --system --gid app --create-home --home-dir /opt/app app

WORKDIR /opt/app
COPY --chown=app:app target/eelaa-*.jar eelaa.jar
USER app

EXPOSE 7178

ENTRYPOINT ["java"]
CMD [
    "-XX:+ExitOnOutOfMemoryError",
    "-Xms512m", "-Xmx16g",
    "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=95.0",
    "-XX:StartFlightRecording:dumponexit=true,maxage=10d,maxsize=10GB,name=eelaa",
    "-jar","eelaa.jar"]
