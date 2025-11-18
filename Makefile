.PHONY: help build test clean deploy-local deploy-k8s stop

# Variables
DOCKER_COMPOSE := docker-compose -f docker/docker-compose.yml
DOCKER_COMPOSE_DEV := docker-compose -f docker/docker-compose.dev.yml
KUBECTL := kubectl
NAMESPACE := pravi-pipeline

# Colors for output
BLUE := \033[0;34m
GREEN := \033[0;32m
RED := \033[0;31m
NC := \033[0m # No Color

help: ## Show this help message
	@echo "$(BLUE)Pravi Data Pipeline - Available Commands$(NC)"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "  $(GREEN)%-20s$(NC) %s\n", $$1, $$2}'

# Local Development Commands

build-flink: ## Build Flink jobs
	@echo "$(BLUE)Building Flink jobs...$(NC)"
	cd flink-jobs && ./gradlew clean build shadowJar

build-spark: ## Build Spark jobs
	@echo "$(BLUE)Building Spark jobs...$(NC)"
	cd spark-jobs && sbt clean compile assembly

build: build-flink build-spark ## Build all jobs

test-flink: ## Test Flink jobs
	@echo "$(BLUE)Testing Flink jobs...$(NC)"
	cd flink-jobs && ./gradlew test

test-spark: ## Test Spark jobs
	@echo "$(BLUE)Testing Spark jobs...$(NC)"
	cd spark-jobs && sbt test

test: test-flink test-spark ## Run all tests

clean-flink: ## Clean Flink build artifacts
	cd flink-jobs && ./gradlew clean

clean-spark: ## Clean Spark build artifacts
	cd spark-jobs && sbt clean

clean: clean-flink clean-spark ## Clean all build artifacts

# Docker Commands

docker-build: ## Build all Docker images
	@echo "$(BLUE)Building Docker images...$(NC)"
	$(DOCKER_COMPOSE) build

docker-up: ## Start local environment with Docker Compose
	@echo "$(BLUE)Starting local environment...$(NC)"
	$(DOCKER_COMPOSE) up -d
	@echo "$(GREEN)Services started!$(NC)"
	@echo "Kafka UI: http://localhost:8080"
	@echo "Flink Dashboard: http://localhost:8081"
	@echo "Spark Master UI: http://localhost:8082"
	@echo "Jenkins: http://localhost:8083"
	@echo "MinIO Console: http://localhost:9001"

docker-up-dev: ## Start minimal dev environment
	@echo "$(BLUE)Starting dev environment...$(NC)"
	$(DOCKER_COMPOSE_DEV) up -d

docker-down: ## Stop local environment
	@echo "$(BLUE)Stopping local environment...$(NC)"
	$(DOCKER_COMPOSE) down

docker-down-dev: ## Stop dev environment
	$(DOCKER_COMPOSE_DEV) down

docker-logs: ## Show logs from all services
	$(DOCKER_COMPOSE) logs -f

docker-restart: docker-down docker-up ## Restart local environment

# Kubernetes Commands

k8s-create-namespace: ## Create Kubernetes namespace
	@echo "$(BLUE)Creating namespace...$(NC)"
	$(KUBECTL) apply -f kubernetes/namespaces/pravi-namespace.yaml

k8s-deploy-kafka: ## Deploy Kafka to Kubernetes
	@echo "$(BLUE)Deploying Kafka...$(NC)"
	$(KUBECTL) apply -f kubernetes/kafka/ -n $(NAMESPACE)

k8s-deploy-flink: ## Deploy Flink to Kubernetes
	@echo "$(BLUE)Deploying Flink...$(NC)"
	$(KUBECTL) apply -f kubernetes/flink/ -n $(NAMESPACE)

k8s-deploy-spark: ## Deploy Spark to Kubernetes
	@echo "$(BLUE)Deploying Spark...$(NC)"
	$(KUBECTL) apply -f kubernetes/spark/ -n $(NAMESPACE)

k8s-deploy-jenkins: ## Deploy Jenkins to Kubernetes
	@echo "$(BLUE)Deploying Jenkins...$(NC)"
	$(KUBECTL) apply -f kubernetes/jenkins/ -n $(NAMESPACE)

k8s-deploy: k8s-create-namespace k8s-deploy-kafka k8s-deploy-flink k8s-deploy-spark k8s-deploy-jenkins ## Deploy all components to Kubernetes
	@echo "$(GREEN)All components deployed!$(NC)"

k8s-delete: ## Delete all Kubernetes resources
	@echo "$(RED)Deleting all resources...$(NC)"
	$(KUBECTL) delete -f kubernetes/kafka/ -n $(NAMESPACE) --ignore-not-found
	$(KUBECTL) delete -f kubernetes/flink/ -n $(NAMESPACE) --ignore-not-found
	$(KUBECTL) delete -f kubernetes/spark/ -n $(NAMESPACE) --ignore-not-found
	$(KUBECTL) delete -f kubernetes/jenkins/ -n $(NAMESPACE) --ignore-not-found

k8s-status: ## Show status of all resources
	@echo "$(BLUE)Namespace status:$(NC)"
	$(KUBECTL) get all -n $(NAMESPACE)

k8s-logs-flink: ## Show Flink logs
	$(KUBECTL) logs -f deployment/flink-jobmanager -n $(NAMESPACE)

k8s-logs-spark: ## Show Spark logs
	$(KUBECTL) logs -f deployment/spark-master -n $(NAMESPACE)

# ArgoCD Commands

argocd-install: ## Install ArgoCD
	@echo "$(BLUE)Installing ArgoCD...$(NC)"
	$(KUBECTL) create namespace argocd || true
	$(KUBECTL) apply -n argocd -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml
	@echo "$(GREEN)ArgoCD installed!$(NC)"
	@echo "Wait for ArgoCD to be ready, then run: make argocd-password"

argocd-password: ## Get ArgoCD admin password
	@echo "$(BLUE)ArgoCD admin password:$(NC)"
	@$(KUBECTL) -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d
	@echo ""

argocd-port-forward: ## Port forward to ArgoCD UI
	@echo "$(BLUE)Port forwarding to ArgoCD...$(NC)"
	@echo "Access ArgoCD at: https://localhost:8080"
	$(KUBECTL) port-forward svc/argocd-server -n argocd 8080:443

argocd-deploy: ## Deploy Pravi applications with ArgoCD
	@echo "$(BLUE)Deploying Pravi applications with ArgoCD...$(NC)"
	$(KUBECTL) apply -f argocd/applications/

# Utility Commands

create-topics: ## Create Kafka topics
	@echo "$(BLUE)Creating Kafka topics...$(NC)"
	docker exec pravi-kafka kafka-topics --create --topic pravi-events --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 || true
	docker exec pravi-kafka kafka-topics --create --topic pravi-processed --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 || true
	docker exec pravi-kafka kafka-topics --create --topic pravi-metrics --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 || true
	docker exec pravi-kafka kafka-topics --create --topic pravi-aggregated-metrics --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 || true

list-topics: ## List Kafka topics
	docker exec pravi-kafka kafka-topics --list --bootstrap-server localhost:9092

produce-test-event: ## Produce a test event to Kafka
	@echo '{"id":"test-1","type":"test","timestamp":1234567890,"data":{"key":"value"}}' | \
	docker exec -i pravi-kafka kafka-console-producer --topic pravi-events --bootstrap-server localhost:9092

consume-events: ## Consume events from Kafka
	docker exec -it pravi-kafka kafka-console-consumer --topic pravi-processed --bootstrap-server localhost:9092 --from-beginning

health-check: ## Check health of all services
	@echo "$(BLUE)Checking service health...$(NC)"
	@curl -s http://localhost:8081/overview > /dev/null && echo "$(GREEN)✓ Flink is healthy$(NC)" || echo "$(RED)✗ Flink is down$(NC)"
	@curl -s http://localhost:8082 > /dev/null && echo "$(GREEN)✓ Spark is healthy$(NC)" || echo "$(RED)✗ Spark is down$(NC)"
	@curl -s http://localhost:8083 > /dev/null && echo "$(GREEN)✓ Jenkins is healthy$(NC)" || echo "$(RED)✗ Jenkins is down$(NC)"
	@curl -s http://localhost:8080 > /dev/null && echo "$(GREEN)✓ Kafka UI is healthy$(NC)" || echo "$(RED)✗ Kafka UI is down$(NC)"

# Quick Start Commands

quickstart: docker-up create-topics ## Quick start for development
	@echo "$(GREEN)Quick start complete!$(NC)"
	@echo "Run 'make health-check' to verify all services"

quickstart-k8s: k8s-deploy ## Quick start for Kubernetes
	@echo "$(GREEN)Kubernetes deployment started!$(NC)"
	@echo "Run 'make k8s-status' to check status"

# Default target
.DEFAULT_GOAL := help
