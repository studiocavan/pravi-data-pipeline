#!/usr/bin/env python3

"""
Pravi Data Pipeline - Test Data Generator
Generates test events and sends them to Kafka
"""

import json
import random
import time
import uuid
from datetime import datetime
from typing import Dict, Any
import argparse

try:
    from kafka import KafkaProducer
except ImportError:
    print("Please install kafka-python: pip install kafka-python")
    exit(1)


class EventGenerator:
    """Generate test events for the data pipeline"""

    EVENT_TYPES = ["user_action", "system_event", "metric", "transaction", "error"]

    def __init__(self, kafka_servers: str):
        self.producer = KafkaProducer(
            bootstrap_servers=kafka_servers.split(','),
            value_serializer=lambda v: json.dumps(v).encode('utf-8')
        )

    def generate_event(self) -> Dict[str, Any]:
        """Generate a random event"""
        event_type = random.choice(self.EVENT_TYPES)

        event = {
            "id": str(uuid.uuid4()),
            "type": event_type,
            "timestamp": int(time.time() * 1000),
            "data": self._generate_event_data(event_type)
        }

        return event

    def _generate_event_data(self, event_type: str) -> Dict[str, Any]:
        """Generate event-specific data"""
        if event_type == "user_action":
            return {
                "user_id": f"user_{random.randint(1, 1000)}",
                "action": random.choice(["click", "view", "purchase", "search"]),
                "page": random.choice(["/home", "/products", "/cart", "/checkout"]),
                "duration_ms": random.randint(100, 5000)
            }
        elif event_type == "system_event":
            return {
                "service": random.choice(["api", "web", "worker", "database"]),
                "status": random.choice(["healthy", "degraded", "down"]),
                "cpu_usage": random.uniform(0, 100),
                "memory_usage": random.uniform(0, 100)
            }
        elif event_type == "metric":
            return {
                "metric_name": random.choice(["response_time", "requests_per_second", "error_rate"]),
                "value": random.uniform(0, 100),
                "tags": {
                    "environment": random.choice(["prod", "staging", "dev"]),
                    "region": random.choice(["us-east", "us-west", "eu-west"])
                }
            }
        elif event_type == "transaction":
            return {
                "transaction_id": str(uuid.uuid4()),
                "amount": round(random.uniform(10, 1000), 2),
                "currency": random.choice(["USD", "EUR", "GBP"]),
                "status": random.choice(["pending", "completed", "failed"])
            }
        else:  # error
            return {
                "error_code": f"ERR_{random.randint(100, 999)}",
                "severity": random.choice(["low", "medium", "high", "critical"]),
                "message": "Sample error message",
                "stack_trace": "..."
            }

    def generate_metric_event(self, user_id: str, metric_name: str, value: float) -> Dict[str, Any]:
        """Generate a metric event for aggregation testing"""
        return {
            "userId": user_id,
            "metricName": metric_name,
            "value": value,
            "timestamp": int(time.time() * 1000)
        }

    def send_events(self, topic: str, count: int, delay: float = 0.1):
        """Send events to Kafka topic"""
        print(f"Sending {count} events to topic '{topic}'...")

        for i in range(count):
            event = self.generate_event()
            self.producer.send(topic, value=event)

            if (i + 1) % 100 == 0:
                print(f"Sent {i + 1} events...")

            time.sleep(delay)

        self.producer.flush()
        print(f"Successfully sent {count} events!")

    def send_metric_events(self, topic: str, count: int, delay: float = 0.1):
        """Send metric events for aggregation testing"""
        print(f"Sending {count} metric events to topic '{topic}'...")

        users = [f"user_{i}" for i in range(1, 11)]
        metrics = ["cpu_usage", "memory_usage", "disk_usage", "network_io"]

        for i in range(count):
            user = random.choice(users)
            metric = random.choice(metrics)
            value = random.uniform(0, 100)

            event = self.generate_metric_event(user, metric, value)
            self.producer.send(topic, value=event)

            if (i + 1) % 100 == 0:
                print(f"Sent {i + 1} metric events...")

            time.sleep(delay)

        self.producer.flush()
        print(f"Successfully sent {count} metric events!")

    def close(self):
        """Close the producer"""
        self.producer.close()


def main():
    parser = argparse.ArgumentParser(description='Generate test data for Pravi Data Pipeline')
    parser.add_argument('--kafka-servers', default='localhost:9092', help='Kafka bootstrap servers')
    parser.add_argument('--topic', default='pravi-events', help='Kafka topic to send events to')
    parser.add_argument('--count', type=int, default=1000, help='Number of events to generate')
    parser.add_argument('--delay', type=float, default=0.1, help='Delay between events in seconds')
    parser.add_argument('--type', choices=['events', 'metrics'], default='events', help='Type of data to generate')

    args = parser.parse_args()

    generator = EventGenerator(args.kafka_servers)

    try:
        if args.type == 'events':
            generator.send_events(args.topic, args.count, args.delay)
        else:
            generator.send_metric_events('pravi-metrics', args.count, args.delay)
    except KeyboardInterrupt:
        print("\nStopped by user")
    except Exception as e:
        print(f"Error: {e}")
    finally:
        generator.close()


if __name__ == "__main__":
    main()
