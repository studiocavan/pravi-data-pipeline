FROM flink:1.18-scala_2.12-java11

# Copy the Flink job JAR
COPY build/libs/pravi-flink-job-*.jar /opt/flink/usrlib/

# Set working directory
WORKDIR /opt/flink

# Expose ports
EXPOSE 6123 8081

# Default command (will be overridden by docker-compose or k8s)
CMD ["help"]
