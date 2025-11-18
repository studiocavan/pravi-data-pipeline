FROM bitnami/spark:3.5.0

USER root

# Copy the Spark job JAR
COPY target/scala-2.12/pravi-spark-jobs-*.jar /opt/bitnami/spark/jobs/

# Set permissions
RUN chmod -R 755 /opt/bitnami/spark/jobs/

# Switch back to spark user
USER 1001

# Set working directory
WORKDIR /opt/bitnami/spark

# Default command
CMD ["/opt/bitnami/scripts/spark/run.sh"]
