#!/bin/bash

# Pravi Data Pipeline - Local Setup Script
# This script sets up the local development environment

set -e

BLUE='\033[0;34m'
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${BLUE}=== Pravi Data Pipeline - Local Setup ===${NC}\n"

# Check prerequisites
echo -e "${BLUE}Checking prerequisites...${NC}"

command -v docker >/dev/null 2>&1 || { echo -e "${RED}Error: docker is not installed${NC}" >&2; exit 1; }
command -v docker-compose >/dev/null 2>&1 || { echo -e "${RED}Error: docker-compose is not installed${NC}" >&2; exit 1; }
command -v make >/dev/null 2>&1 || { echo -e "${RED}Error: make is not installed${NC}" >&2; exit 1; }

echo -e "${GREEN}✓ All prerequisites met${NC}\n"

# Create necessary directories
echo -e "${BLUE}Creating directories...${NC}"
mkdir -p flink-jobs/build/libs
mkdir -p spark-jobs/target/scala-2.12
echo -e "${GREEN}✓ Directories created${NC}\n"

# Start Docker Compose
echo -e "${BLUE}Starting Docker Compose services...${NC}"
docker-compose -f docker/docker-compose.yml up -d

# Wait for services to be ready
echo -e "${YELLOW}Waiting for services to be ready...${NC}"
sleep 30

# Create Kafka topics
echo -e "${BLUE}Creating Kafka topics...${NC}"
docker exec pravi-kafka kafka-topics --create --topic pravi-events --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 2>/dev/null || echo "Topic already exists"
docker exec pravi-kafka kafka-topics --create --topic pravi-processed --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 2>/dev/null || echo "Topic already exists"
docker exec pravi-kafka kafka-topics --create --topic pravi-metrics --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 2>/dev/null || echo "Topic already exists"
docker exec pravi-kafka kafka-topics --create --topic pravi-aggregated-metrics --bootstrap-server localhost:9092 --partitions 10 --replication-factor 1 2>/dev/null || echo "Topic already exists"

echo -e "${GREEN}✓ Kafka topics created${NC}\n"

# Health check
echo -e "${BLUE}Performing health checks...${NC}"
curl -s http://localhost:8081/overview > /dev/null && echo -e "${GREEN}✓ Flink is healthy${NC}" || echo -e "${RED}✗ Flink is down${NC}"
curl -s http://localhost:8082 > /dev/null && echo -e "${GREEN}✓ Spark is healthy${NC}" || echo -e "${RED}✗ Spark is down${NC}"
curl -s http://localhost:8080 > /dev/null && echo -e "${GREEN}✓ Kafka UI is healthy${NC}" || echo -e "${RED}✗ Kafka UI is down${NC}"

echo -e "\n${GREEN}=== Setup Complete! ===${NC}\n"
echo -e "Access the following services:"
echo -e "  ${BLUE}Kafka UI:${NC}       http://localhost:8080"
echo -e "  ${BLUE}Flink Dashboard:${NC} http://localhost:8081"
echo -e "  ${BLUE}Spark Master:${NC}    http://localhost:8082"
echo -e "  ${BLUE}Jenkins:${NC}         http://localhost:8083"
echo -e "  ${BLUE}MinIO Console:${NC}   http://localhost:9001 (user: minio, pass: minio123)"
echo -e "\nTo stop all services, run: ${YELLOW}make docker-down${NC}"
