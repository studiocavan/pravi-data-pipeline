# Pravi Data Pipeline

A comprehensive, open-source data pipeline framework built for developing, testing, and deploying stream and batch processing applications locally and in the cloud.

## Overview

Pravi Data Pipeline is a production-ready framework that provides a complete data processing ecosystem with:

- **Apache Kafka** for distributed messaging and event streaming
- **Apache Flink** (Kotlin) for stateful stream processing
- **Apache Spark** (Scala) for batch and structured streaming
- **Jenkins** for CI/CD automation
- **ArgoCD** for GitOps-based Kubernetes deployments
- Support for both local Docker-based and cloud Kubernetes deployments

## Features

- 🚀 **Quick Start**: Get a full data pipeline running locally in minutes
- 🐳 **Docker Compose**: Pre-configured local development environment
- ☸️ **Kubernetes Ready**: Production-ready K8s manifests with auto-scaling
- 🔄 **CI/CD Integration**: Jenkins pipelines for automated builds and deployments
- 📊 **Monitoring**: Built-in dashboards for Kafka, Flink, and Spark
- 🧪 **Testing**: Example applications and test data generators
- 📦 **Modular**: Use only the components you need
- 🌐 **Cloud Agnostic**: Deploy to any Kubernetes cluster (AWS, GCP, Azure, on-prem)
- 💰 **Open Source**: MIT licensed with options for paid hosting

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     Data Sources                             │
└───────────────────────┬─────────────────────────────────────┘
                        │
                        ▼
┌─────────────────────────────────────────────────────────────┐
│                   Apache Kafka                               │
│              (Distributed Messaging)                         │
└──────────┬────────────────────────────┬─────────────────────┘
           │                            │
           ▼                            ▼
┌──────────────────────┐    ┌──────────────────────────┐
│   Apache Flink       │    │    Apache Spark          │
│  (Stream Processing) │    │  (Batch Processing)      │
│   - Kotlin Jobs      │    │   - Scala Jobs           │
│   - Stateful         │    │   - Delta Lake           │
│   - Real-time        │    │   - Aggregations         │
└──────────┬───────────┘    └────────────┬─────────────┘
           │                             │
           └──────────────┬──────────────┘
                         ▼
┌─────────────────────────────────────────────────────────────┐
│              Storage & Output                                │
│         (MinIO/S3, Delta Lake, Databases)                    │
└─────────────────────────────────────────────────────────────┘
```

## Quick Start

### Local Development (Docker Compose)

```bash
# Clone the repository
git clone https://github.com/yourusername/pravi-data-pipeline.git
cd pravi-data-pipeline

# Quick start (starts all services)
make quickstart

# Or run the setup script
./scripts/setup-local.sh
```

Access the UIs:
- **Kafka UI**: http://localhost:8080
- **Flink Dashboard**: http://localhost:8081
- **Spark Master**: http://localhost:8082
- **Jenkins**: http://localhost:8083
- **MinIO Console**: http://localhost:9001 (user: minio, pass: minio123)

### Kubernetes Deployment

```bash
# Setup Kubernetes cluster
./scripts/setup-k8s.sh

# Or use make
make k8s-deploy

# Port forward to access services
kubectl port-forward svc/flink-jobmanager-rest -n pravi-pipeline 8081:8081
kubectl port-forward svc/spark-master -n pravi-pipeline 8082:8080
```

## Project Structure

```
pravi-data-pipeline/
├── flink-jobs/                  # Flink Kotlin applications
│   ├── src/main/kotlin/
│   │   └── com/pravi/flink/
│   │       ├── StreamingJob.kt          # Main streaming job
│   │       └── WindowedAggregationJob.kt # Windowed aggregation
│   └── build.gradle.kts
├── spark-jobs/                  # Spark Scala applications
│   ├── src/main/scala/
│   │   └── com/pravi/spark/
│   │       ├── BatchProcessingJob.scala
│   │       └── StreamingJob.scala
│   └── build.sbt
├── docker/                      # Docker Compose configurations
│   ├── docker-compose.yml       # Full stack
│   └── docker-compose.dev.yml   # Minimal dev setup
├── kubernetes/                  # Kubernetes manifests
│   ├── kafka/
│   ├── flink/
│   ├── spark/
│   ├── jenkins/
│   └── argocd/
├── jenkins/                     # CI/CD pipelines
│   └── pipelines/
├── argocd/                      # GitOps applications
│   └── applications/
├── scripts/                     # Deployment utilities
│   ├── setup-local.sh
│   ├── setup-k8s.sh
│   └── generate-test-data.py
├── docs/                        # Documentation
├── Makefile                     # Common commands
└── README.md
```

## Components

### Apache Kafka

Event streaming platform for real-time data pipelines.

- **Broker**: High-throughput messaging
- **Zookeeper**: Coordination service
- **Kafka UI**: Web-based management interface

**Topics**:
- `pravi-events`: Raw input events
- `pravi-processed`: Processed events from Flink
- `pravi-metrics`: Metric events
- `pravi-aggregated-metrics`: Aggregated metrics

### Apache Flink (Kotlin)

Stateful stream processing with exactly-once semantics.

**Jobs**:
1. **StreamingJob**: Processes events from Kafka, enriches data, and writes back
2. **WindowedAggregationJob**: Performs time-windowed aggregations on metrics

**Features**:
- Checkpointing for fault tolerance
- RocksDB state backend
- Kafka source/sink connectors
- Watermark handling

### Apache Spark (Scala)

Unified analytics engine for batch and streaming.

**Jobs**:
1. **BatchProcessingJob**: Reads from S3/MinIO, processes, writes to Delta Lake
2. **StreamingJob**: Structured streaming from Kafka with micro-batch processing

**Features**:
- Delta Lake integration
- S3-compatible storage support
- Kubernetes-native execution
- Event-time processing

### Jenkins

CI/CD automation for building and deploying jobs.

**Pipelines**:
- `flink-build-deploy`: Build and deploy Flink jobs
- `spark-build-deploy`: Build and deploy Spark jobs
- Main `Jenkinsfile`: Orchestrates all builds

### ArgoCD

GitOps continuous delivery for Kubernetes.

**Applications**:
- Automated deployment from Git
- Self-healing capabilities
- Rollback support
- Multi-environment management

## Usage

### Building Jobs

```bash
# Build Flink jobs
make build-flink

# Build Spark jobs
make build-spark

# Build all
make build
```

### Running Tests

```bash
# Test Flink jobs
make test-flink

# Test Spark jobs
make test-spark

# Test all
make test
```

### Generating Test Data

```bash
# Install Python dependencies
pip install kafka-python

# Generate test events
./scripts/generate-test-data.py --count 10000 --topic pravi-events

# Generate metric events
./scripts/generate-test-data.py --type metrics --count 5000
```

### Monitoring

```bash
# Check service health
make health-check

# View logs (Docker)
make docker-logs

# View logs (Kubernetes)
kubectl logs -f deployment/flink-jobmanager -n pravi-pipeline
kubectl logs -f deployment/spark-master -n pravi-pipeline
```

### Deploying to Kubernetes

```bash
# Deploy everything
make k8s-deploy

# Deploy specific components
make k8s-deploy-kafka
make k8s-deploy-flink
make k8s-deploy-spark
make k8s-deploy-jenkins

# Check status
make k8s-status
```

## Configuration

### Environment Variables

**Flink Jobs**:
- `KAFKA_BOOTSTRAP_SERVERS`: Kafka broker addresses (default: kafka:29092)
- `INPUT_TOPIC`: Input Kafka topic (default: pravi-events)
- `OUTPUT_TOPIC`: Output Kafka topic (default: pravi-processed)
- `CONSUMER_GROUP`: Consumer group ID

**Spark Jobs**:
- `KAFKA_BOOTSTRAP_SERVERS`: Kafka broker addresses
- `INPUT_TOPIC`: Input Kafka topic
- `OUTPUT_PATH`: S3/MinIO output path
- `CHECKPOINT_PATH`: Checkpoint location

### Resource Requirements

**Minimum (Local Development)**:
- CPU: 4 cores
- RAM: 8 GB
- Disk: 20 GB

**Recommended (Production)**:
- CPU: 16+ cores
- RAM: 32+ GB
- Disk: 100+ GB SSD

## Development

### Adding a New Flink Job

1. Create a new Kotlin file in `flink-jobs/src/main/kotlin/com/pravi/flink/`
2. Implement your job logic
3. Update `build.gradle.kts` if needed
4. Build: `make build-flink`
5. Deploy: Update deployment configuration

### Adding a New Spark Job

1. Create a new Scala file in `spark-jobs/src/main/scala/com/pravi/spark/`
2. Implement your job logic
3. Update `build.sbt` if needed
4. Build: `make build-spark`
5. Deploy: Update deployment configuration

### Creating CI/CD Pipelines

1. Add a new Groovy file in `jenkins/pipelines/`
2. Define your pipeline stages
3. Configure Jenkins to use the pipeline
4. Test in dev environment first

## Deployment Strategies

### Local Development

Use Docker Compose for rapid development and testing:

```bash
make docker-up
```

### Staging/Production

Use Kubernetes with ArgoCD for production deployments:

```bash
# Deploy with ArgoCD
make argocd-install
make argocd-deploy

# Manual deployment
make k8s-deploy
```

### Cloud Providers

**AWS EKS**:
```bash
eksctl create cluster --name pravi-cluster --region us-west-2
kubectl apply -f kubernetes/
```

**GCP GKE**:
```bash
gcloud container clusters create pravi-cluster --zone us-central1-a
kubectl apply -f kubernetes/
```

**Azure AKS**:
```bash
az aks create --resource-group pravi-rg --name pravi-cluster
kubectl apply -f kubernetes/
```

## Monitoring & Observability

### Metrics

- **Flink**: Built-in metrics exposed via REST API
- **Spark**: History server for completed applications
- **Kafka**: JMX metrics and Kafka UI

### Logging

Logs are available via:
- Docker: `docker logs <container-name>`
- Kubernetes: `kubectl logs <pod-name> -n pravi-pipeline`

### Tracing

For distributed tracing, integrate with:
- Jaeger
- Zipkin
- OpenTelemetry

## Troubleshooting

### Services Not Starting

```bash
# Check Docker
docker ps
docker logs <container-name>

# Check Kubernetes
kubectl get pods -n pravi-pipeline
kubectl describe pod <pod-name> -n pravi-pipeline
```

### Kafka Connection Issues

```bash
# Test Kafka connectivity
docker exec -it pravi-kafka kafka-topics --list --bootstrap-server localhost:9092

# Check topics
make list-topics
```

### Flink Job Failures

```bash
# Check Flink logs
kubectl logs deployment/flink-jobmanager -n pravi-pipeline

# Access Flink UI for detailed error messages
kubectl port-forward svc/flink-jobmanager-rest -n pravi-pipeline 8081:8081
```

## Contributing

We welcome contributions! Please see [CONTRIBUTING.md](CONTRIBUTING.md) for details.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Paid Hosting Option

While Pravi Data Pipeline is open source and free to use, we offer a managed hosting option for teams that want:

- Managed infrastructure
- 24/7 support
- Automatic scaling
- Enhanced monitoring
- Professional services

Contact us at: hosting@pravi-pipeline.io

## Support

- **Issues**: [GitHub Issues](https://github.com/yourusername/pravi-data-pipeline/issues)
- **Discussions**: [GitHub Discussions](https://github.com/yourusername/pravi-data-pipeline/discussions)
- **Email**: support@pravi-pipeline.io

## Roadmap

- [ ] Add Kubernetes Operator for Flink/Spark
- [ ] Implement schema registry integration
- [ ] Add more example jobs (ML, CDC, etc.)
- [ ] Prometheus/Grafana integration
- [ ] Add data quality checks
- [ ] Implement data lineage tracking
- [ ] Add support for Pulsar
- [ ] Create Terraform modules for cloud deployment

## Acknowledgments

Built with:
- [Apache Kafka](https://kafka.apache.org/)
- [Apache Flink](https://flink.apache.org/)
- [Apache Spark](https://spark.apache.org/)
- [Jenkins](https://www.jenkins.io/)
- [ArgoCD](https://argoproj.github.io/cd/)
- [Kubernetes](https://kubernetes.io/)

---

Made with ❤️ by the Pravi team
