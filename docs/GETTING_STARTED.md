# Getting Started with Pravi Data Pipeline

This guide will help you get Pravi Data Pipeline up and running in minutes.

## Prerequisites

### For Local Development (Docker Compose)

- Docker 20.10 or higher
- Docker Compose 2.0 or higher
- Make (optional but recommended)
- 8GB RAM minimum, 16GB recommended
- 20GB free disk space

### For Kubernetes Deployment

- kubectl 1.20 or higher
- Kubernetes cluster (1.20+)
  - Local: minikube, kind, k3d, or Docker Desktop
  - Cloud: EKS, GKE, AKS
- Helm 3.0 or higher (optional)
- 16GB RAM minimum across cluster
- 50GB storage

### For Development

- **Flink Jobs**:
  - JDK 11 or higher
  - Gradle 8.4 or higher (or use wrapper)

- **Spark Jobs**:
  - JDK 11 or higher
  - Scala 2.12
  - SBT 1.9 or higher

## Installation

### Step 1: Clone the Repository

```bash
git clone https://github.com/yourusername/pravi-data-pipeline.git
cd pravi-data-pipeline
```

### Step 2: Choose Your Deployment Method

#### Option A: Local Development (Recommended for First-Time Users)

```bash
# Quick start - starts all services
make quickstart

# Or manually
make docker-up
make create-topics
```

This will start:
- Kafka + Zookeeper
- Flink (JobManager + TaskManager)
- Spark (Master + Worker)
- Jenkins
- MinIO (S3-compatible storage)
- PostgreSQL
- Kafka UI

**Wait 2-3 minutes** for all services to start.

#### Option B: Minimal Dev Environment

If you have limited resources:

```bash
make docker-up-dev
```

This starts only Kafka, Zookeeper, and Flink.

#### Option C: Kubernetes Deployment

```bash
# Automated setup
./scripts/setup-k8s.sh

# Or manual
make k8s-deploy
```

### Step 3: Verify Installation

```bash
# Check service health
make health-check

# Or manually check services
curl http://localhost:8081/overview  # Flink
curl http://localhost:8082           # Spark
curl http://localhost:8080           # Kafka UI
```

### Step 4: Access the Web UIs

Open your browser and visit:

- **Kafka UI**: http://localhost:8080
  - View topics, messages, consumer groups

- **Flink Dashboard**: http://localhost:8081
  - Monitor running jobs, checkpoints, metrics

- **Spark Master UI**: http://localhost:8082
  - View worker nodes, running applications

- **Jenkins**: http://localhost:8083
  - CI/CD pipelines (initial setup required)

- **MinIO Console**: http://localhost:9001
  - Username: `minio`
  - Password: `minio123`

## Running Your First Job

### 1. Generate Test Data

```bash
# Install Python dependencies
pip install kafka-python

# Generate sample events
./scripts/generate-test-data.py --count 1000 --delay 0.05
```

### 2. Build and Deploy Flink Job

```bash
# Build the Flink job
cd flink-jobs
./gradlew shadowJar

# The job will be available at: build/libs/pravi-flink-job-1.0.0.jar
```

### 3. Submit to Flink

**Via Web UI**:
1. Go to http://localhost:8081
2. Click "Submit New Job"
3. Upload `flink-jobs/build/libs/pravi-flink-job-1.0.0.jar`
4. Set entry class: `com.pravi.flink.StreamingJobKt`
5. Click "Submit"

**Via Command Line**:
```bash
docker exec pravi-flink-jobmanager /opt/flink/bin/flink run \
  /opt/flink/usrlib/pravi-flink-job-1.0.0.jar \
  -c com.pravi.flink.StreamingJobKt
```

### 4. Monitor the Job

1. Go to Flink Dashboard: http://localhost:8081
2. Click on your running job
3. View metrics, checkpoints, and backpressure
4. Check the Kafka UI to see processed messages in `pravi-processed` topic

### 5. Verify Output

```bash
# Consume processed events
make consume-events

# Or manually
docker exec -it pravi-kafka kafka-console-consumer \
  --topic pravi-processed \
  --bootstrap-server localhost:9092 \
  --from-beginning
```

## Running a Spark Job

### 1. Build Spark Job

```bash
cd spark-jobs
sbt assembly
```

### 2. Submit to Spark

```bash
docker exec pravi-spark-master spark-submit \
  --class com.pravi.spark.BatchProcessingJob \
  --master spark://spark-master:7077 \
  /opt/bitnami/spark/jobs/pravi-spark-jobs-1.0.0.jar
```

### 3. Monitor in Spark UI

Visit http://localhost:8082 to see your application running.

## Understanding the Data Flow

### Streaming Pipeline (Flink)

```
Events → Kafka (pravi-events) → Flink Job → Kafka (pravi-processed)
```

1. **Events Generated**: Test data generator sends JSON events to Kafka
2. **Kafka Receives**: Events stored in `pravi-events` topic
3. **Flink Processes**: StreamingJob reads, enriches, and validates events
4. **Output Stored**: Processed events written to `pravi-processed` topic

### Batch Pipeline (Spark)

```
Data Files → Spark Job → Delta Lake (MinIO)
```

1. **Input Data**: Parquet files in MinIO/S3
2. **Spark Processes**: BatchProcessingJob reads and transforms data
3. **Output**: Results written to Delta Lake format

## Development Workflow

### 1. Make Changes

Edit Flink or Spark job code in your IDE.

### 2. Test Locally

```bash
# Run tests
make test-flink
make test-spark
```

### 3. Build

```bash
make build
```

### 4. Deploy

```bash
# Local
# Copy JAR to Docker volume and submit via UI

# Kubernetes
kubectl cp flink-jobs/build/libs/pravi-flink-job-1.0.0.jar \
  pravi-pipeline/flink-jobmanager-xxx:/opt/flink/usrlib/
```

### 5. Monitor

Check logs and metrics in the web UIs.

## Configuration

### Environment Variables

Create a `.env` file in the project root:

```env
# Kafka
KAFKA_BOOTSTRAP_SERVERS=kafka:29092

# Flink
FLINK_PARALLELISM=2
FLINK_CHECKPOINT_INTERVAL=60000

# Spark
SPARK_MASTER_URL=spark://spark-master:7077
SPARK_WORKER_MEMORY=2G

# Storage
S3_ENDPOINT=http://minio:9000
S3_ACCESS_KEY=minio
S3_SECRET_KEY=minio123
```

### Custom Topics

```bash
# Create custom topic
docker exec pravi-kafka kafka-topics \
  --create \
  --topic my-custom-topic \
  --bootstrap-server localhost:9092 \
  --partitions 10 \
  --replication-factor 1
```

## Next Steps

1. **Explore Examples**: Check out the example jobs in `flink-jobs/` and `spark-jobs/`
2. **Read Documentation**: See `docs/` for detailed guides
3. **Customize**: Modify jobs for your use case
4. **Deploy to Production**: Follow the Kubernetes deployment guide
5. **Set up CI/CD**: Configure Jenkins pipelines for automation

## Common Issues

### Services Won't Start

```bash
# Check Docker resources
docker stats

# Increase Docker memory limit to 8GB in Docker Desktop settings
```

### Port Already in Use

```bash
# Find process using port
lsof -i :8081

# Kill it or change port in docker-compose.yml
```

### Out of Disk Space

```bash
# Clean up Docker
docker system prune -a --volumes
```

### Kafka Connection Refused

```bash
# Restart Kafka
docker-compose -f docker/docker-compose.yml restart kafka

# Wait 30 seconds for it to be ready
```

## Getting Help

- Check the [Troubleshooting Guide](TROUBLESHOOTING.md)
- Search [GitHub Issues](https://github.com/yourusername/pravi-data-pipeline/issues)
- Ask in [GitHub Discussions](https://github.com/yourusername/pravi-data-pipeline/discussions)

## What's Next?

- [Architecture Guide](ARCHITECTURE.md)
- [Development Guide](DEVELOPMENT.md)
- [Deployment Guide](DEPLOYMENT.md)
- [API Reference](API.md)
