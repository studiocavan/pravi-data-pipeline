package com.pravi.flink

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.apache.flink.api.common.eventtime.WatermarkStrategy
import org.apache.flink.api.common.functions.AggregateFunction
import org.apache.flink.api.common.serialization.SimpleStringSchema
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema
import org.apache.flink.connector.kafka.sink.KafkaSink
import org.apache.flink.connector.kafka.source.KafkaSource
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment
import org.apache.flink.streaming.api.windowing.assigners.TumblingProcessingTimeWindows
import org.apache.flink.streaming.api.windowing.time.Time
import org.slf4j.LoggerFactory
import java.time.Duration

data class MetricEvent(
    val userId: String,
    val metricName: String,
    val value: Double,
    val timestamp: Long
)

data class AggregatedMetric(
    val userId: String,
    val metricName: String,
    val count: Long,
    val sum: Double,
    val avg: Double,
    val min: Double,
    val max: Double,
    val windowStart: Long,
    val windowEnd: Long
)

data class MetricAccumulator(
    var count: Long = 0,
    var sum: Double = 0.0,
    var min: Double = Double.MAX_VALUE,
    var max: Double = Double.MIN_VALUE
)

class MetricAggregateFunction : AggregateFunction<MetricEvent, MetricAccumulator, MetricAccumulator> {
    override fun createAccumulator(): MetricAccumulator {
        return MetricAccumulator()
    }

    override fun add(value: MetricEvent, accumulator: MetricAccumulator): MetricAccumulator {
        accumulator.count++
        accumulator.sum += value.value
        accumulator.min = minOf(accumulator.min, value.value)
        accumulator.max = maxOf(accumulator.max, value.value)
        return accumulator
    }

    override fun getResult(accumulator: MetricAccumulator): MetricAccumulator {
        return accumulator
    }

    override fun merge(a: MetricAccumulator, b: MetricAccumulator): MetricAccumulator {
        return MetricAccumulator(
            count = a.count + b.count,
            sum = a.sum + b.sum,
            min = minOf(a.min, b.min),
            max = maxOf(a.max, b.max)
        )
    }
}

fun main(args: Array<String>) {
    val logger = LoggerFactory.getLogger("WindowedAggregationJob")
    val env = StreamExecutionEnvironment.getExecutionEnvironment()
    val mapper: ObjectMapper = jacksonObjectMapper()

    // Configuration
    val kafkaBootstrapServers = System.getenv("KAFKA_BOOTSTRAP_SERVERS") ?: "kafka:29092"
    val inputTopic = System.getenv("INPUT_TOPIC") ?: "pravi-metrics"
    val outputTopic = System.getenv("OUTPUT_TOPIC") ?: "pravi-aggregated-metrics"
    val consumerGroup = System.getenv("CONSUMER_GROUP") ?: "pravi-flink-aggregation"
    val windowSizeMinutes = System.getenv("WINDOW_SIZE_MINUTES")?.toLongOrNull() ?: 5L

    // Enable checkpointing
    env.enableCheckpointing(60000)

    // Configure Kafka Source
    val kafkaSource = KafkaSource.builder<String>()
        .setBootstrapServers(kafkaBootstrapServers)
        .setTopics(inputTopic)
        .setGroupId(consumerGroup)
        .setStartingOffsets(OffsetsInitializer.latest())
        .setValueOnlyDeserializer(SimpleStringSchema())
        .build()

    // Configure Kafka Sink
    val kafkaSink = KafkaSink.builder<String>()
        .setBootstrapServers(kafkaBootstrapServers)
        .setRecordSerializer(
            KafkaRecordSerializationSchema.builder<String>()
                .setTopic(outputTopic)
                .setValueSerializationSchema(SimpleStringSchema())
                .build()
        )
        .build()

    // Create and process the stream
    env.fromSource(
        kafkaSource,
        WatermarkStrategy.forBoundedOutOfOrderness(Duration.ofSeconds(20)),
        "Kafka Metrics Source"
    )
        .map { json ->
            try {
                mapper.readValue<MetricEvent>(json)
            } catch (e: Exception) {
                logger.error("Error parsing metric: ${e.message}", e)
                null
            }
        }
        .filter { it != null }
        .keyBy { "${it!!.userId}-${it.metricName}" }
        .window(TumblingProcessingTimeWindows.of(Time.minutes(windowSizeMinutes)))
        .aggregate(
            MetricAggregateFunction(),
            { key, window, accumulator, out: org.apache.flink.util.Collector<AggregatedMetric> ->
                val parts = key.split("-", limit = 2)
                val aggregated = AggregatedMetric(
                    userId = parts[0],
                    metricName = parts[1],
                    count = accumulator.count,
                    sum = accumulator.sum,
                    avg = if (accumulator.count > 0) accumulator.sum / accumulator.count else 0.0,
                    min = accumulator.min,
                    max = accumulator.max,
                    windowStart = window.start,
                    windowEnd = window.end
                )
                out.collect(aggregated)
            }
        )
        .map { mapper.writeValueAsString(it) }
        .sinkTo(kafkaSink)
        .name("Kafka Aggregated Metrics Sink")

    // Execute the job
    env.execute("Pravi Data Pipeline - Windowed Aggregation")
}
