#!/bin/bash

# Pravi Data Pipeline - Kubernetes Setup Script
# This script sets up the Kubernetes cluster with all necessary components

set -e

BLUE='\033[0;34m'
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

NAMESPACE=${NAMESPACE:-pravi-pipeline}
USE_STRIMZI=${USE_STRIMZI:-false}

echo -e "${BLUE}=== Pravi Data Pipeline - Kubernetes Setup ===${NC}\n"

# Check prerequisites
echo -e "${BLUE}Checking prerequisites...${NC}"

command -v kubectl >/dev/null 2>&1 || { echo -e "${RED}Error: kubectl is not installed${NC}" >&2; exit 1; }
command -v helm >/dev/null 2>&1 || { echo -e "${YELLOW}Warning: helm is not installed (optional)${NC}"; }

# Test cluster connection
kubectl cluster-info >/dev/null 2>&1 || { echo -e "${RED}Error: Cannot connect to Kubernetes cluster${NC}" >&2; exit 1; }

echo -e "${GREEN}✓ All prerequisites met${NC}\n"

# Create namespace
echo -e "${BLUE}Creating namespace...${NC}"
kubectl apply -f kubernetes/namespaces/pravi-namespace.yaml
echo -e "${GREEN}✓ Namespace created${NC}\n"

# Install Strimzi operator (optional)
if [ "$USE_STRIMZI" = true ]; then
    echo -e "${BLUE}Installing Strimzi Kafka Operator...${NC}"
    kubectl create namespace kafka || true
    kubectl apply -f 'https://strimzi.io/install/latest?namespace=kafka' -n kafka

    echo -e "${YELLOW}Waiting for Strimzi operator to be ready...${NC}"
    kubectl wait --for=condition=ready pod -l name=strimzi-cluster-operator -n kafka --timeout=300s

    echo -e "${BLUE}Deploying Kafka cluster with Strimzi...${NC}"
    kubectl apply -f kubernetes/kafka/kafka-cluster.yaml
    echo -e "${GREEN}✓ Kafka deployment initiated (this may take several minutes)${NC}\n"
else
    echo -e "${BLUE}Deploying Kafka (simple deployment)...${NC}"
    kubectl apply -f kubernetes/kafka/kafka-simple.yaml
    echo -e "${GREEN}✓ Kafka deployed${NC}\n"
fi

# Deploy Flink
echo -e "${BLUE}Deploying Flink cluster...${NC}"
kubectl apply -f kubernetes/flink/flink-configuration.yaml
echo -e "${GREEN}✓ Flink deployed${NC}\n"

# Deploy Spark
echo -e "${BLUE}Deploying Spark cluster...${NC}"
kubectl apply -f kubernetes/spark/spark-cluster.yaml
echo -e "${GREEN}✓ Spark deployed${NC}\n"

# Deploy Jenkins
read -p "Deploy Jenkins? (y/n) " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${BLUE}Deploying Jenkins...${NC}"
    kubectl apply -f kubernetes/jenkins/jenkins-deployment.yaml
    echo -e "${GREEN}✓ Jenkins deployed${NC}\n"
fi

# Install ArgoCD
read -p "Install ArgoCD? (y/n) " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${BLUE}Installing ArgoCD...${NC}"
    kubectl create namespace argocd || true
    kubectl apply -n argocd -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml

    echo -e "${YELLOW}Waiting for ArgoCD to be ready...${NC}"
    kubectl wait --for=condition=available --timeout=300s deployment/argocd-server -n argocd

    echo -e "${GREEN}✓ ArgoCD installed${NC}\n"

    # Get admin password
    ARGOCD_PASSWORD=$(kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d)
    echo -e "${BLUE}ArgoCD Admin Password:${NC} ${GREEN}${ARGOCD_PASSWORD}${NC}"
    echo -e "Access ArgoCD: ${YELLOW}kubectl port-forward svc/argocd-server -n argocd 8080:443${NC}\n"

    # Deploy Pravi applications
    read -p "Deploy Pravi applications with ArgoCD? (y/n) " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        echo -e "${BLUE}Deploying Pravi applications...${NC}"
        kubectl apply -f argocd/applications/
        echo -e "${GREEN}✓ Applications deployed${NC}\n"
    fi
fi

# Wait for deployments
echo -e "${BLUE}Waiting for deployments to be ready...${NC}"
kubectl wait --for=condition=available --timeout=300s deployment/flink-jobmanager -n $NAMESPACE || echo -e "${YELLOW}Flink may still be starting${NC}"
kubectl wait --for=condition=available --timeout=300s deployment/spark-master -n $NAMESPACE || echo -e "${YELLOW}Spark may still be starting${NC}"

echo -e "\n${GREEN}=== Setup Complete! ===${NC}\n"

# Get service URLs
echo -e "${BLUE}Service URLs:${NC}"
echo -e "Run the following commands to access services:\n"

echo -e "${YELLOW}Flink Dashboard:${NC}"
echo -e "  kubectl port-forward svc/flink-jobmanager-rest -n $NAMESPACE 8081:8081"
echo -e "  Then access: http://localhost:8081\n"

echo -e "${YELLOW}Spark Master UI:${NC}"
echo -e "  kubectl port-forward svc/spark-master -n $NAMESPACE 8082:8080"
echo -e "  Then access: http://localhost:8082\n"

if kubectl get svc jenkins -n $NAMESPACE >/dev/null 2>&1; then
    echo -e "${YELLOW}Jenkins:${NC}"
    echo -e "  kubectl port-forward svc/jenkins -n $NAMESPACE 8083:8080"
    echo -e "  Then access: http://localhost:8083\n"
fi

echo -e "${BLUE}To check status:${NC}"
echo -e "  kubectl get all -n $NAMESPACE\n"

echo -e "${BLUE}To view logs:${NC}"
echo -e "  kubectl logs -f deployment/flink-jobmanager -n $NAMESPACE"
echo -e "  kubectl logs -f deployment/spark-master -n $NAMESPACE\n"
