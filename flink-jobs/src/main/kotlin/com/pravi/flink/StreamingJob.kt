package com.pravi.flink

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.apache.flink.api.common.eventtime.WatermarkStrategy
import org.apache.flink.api.common.serialization.SimpleStringSchema
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema
import org.apache.flink.connector.kafka.sink.KafkaSink
import org.apache.flink.connector.kafka.source.KafkaSource
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer
import org.apache.flink.streaming.api.datastream.DataStream
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment
import org.apache.flink.streaming.api.functions.ProcessFunction
import org.apache.flink.util.Collector
import org.slf4j.LoggerFactory
import java.time.Instant

data class Event(
    val id: String,
    val type: String,
    val timestamp: Long,
    val data: Map<String, Any>
)

data class ProcessedEvent(
    val id: String,
    val type: String,
    val originalTimestamp: Long,
    val processedTimestamp: Long,
    val enrichedData: Map<String, Any>,
    val processingLatency: Long
)

class EventProcessor : ProcessFunction<String, String>() {
    private val logger = LoggerFactory.getLogger(EventProcessor::class.java)
    private val mapper: ObjectMapper = jacksonObjectMapper()

    override fun processElement(
        value: String,
        ctx: Context,
        out: Collector<String>
    ) {
        try {
            val event: Event = mapper.readValue(value)
            val processedTime = Instant.now().toEpochMilli()

            // Enrich the event with additional data
            val enrichedData = event.data.toMutableMap().apply {
                put("processed_by", "pravi-flink")
                put("processing_version", "1.0.0")
                put("watermark", ctx.timestamp())
            }

            val processedEvent = ProcessedEvent(
                id = event.id,
                type = event.type,
                originalTimestamp = event.timestamp,
                processedTimestamp = processedTime,
                enrichedData = enrichedData,
                processingLatency = processedTime - event.timestamp
            )

            out.collect(mapper.writeValueAsString(processedEvent))
            logger.debug("Processed event: ${event.id}")
        } catch (e: Exception) {
            logger.error("Error processing event: ${e.message}", e)
            // In production, you might want to send this to a dead letter queue
        }
    }
}

fun main(args: Array<String>) {
    val env = StreamExecutionEnvironment.getExecutionEnvironment()

    // Configuration
    val kafkaBootstrapServers = System.getenv("KAFKA_BOOTSTRAP_SERVERS") ?: "kafka:29092"
    val inputTopic = System.getenv("INPUT_TOPIC") ?: "pravi-events"
    val outputTopic = System.getenv("OUTPUT_TOPIC") ?: "pravi-processed"
    val consumerGroup = System.getenv("CONSUMER_GROUP") ?: "pravi-flink-consumer"

    // Enable checkpointing for fault tolerance
    env.enableCheckpointing(60000) // Checkpoint every 60 seconds

    // Configure Kafka Source
    val kafkaSource = KafkaSource.builder<String>()
        .setBootstrapServers(kafkaBootstrapServers)
        .setTopics(inputTopic)
        .setGroupId(consumerGroup)
        .setStartingOffsets(OffsetsInitializer.earliest())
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

    // Create the data stream
    val stream: DataStream<String> = env
        .fromSource(kafkaSource, WatermarkStrategy.noWatermarks(), "Kafka Source")

    // Process events
    stream
        .process(EventProcessor())
        .name("Event Processor")
        .sinkTo(kafkaSink)
        .name("Kafka Sink")

    // Execute the job
    env.execute("Pravi Data Pipeline - Event Processing")
}
