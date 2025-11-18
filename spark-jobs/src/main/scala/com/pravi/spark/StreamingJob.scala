package com.pravi.spark

import org.apache.spark.sql.{DataFrame, SparkSession}
import org.apache.spark.sql.functions._
import org.apache.spark.sql.streaming.Trigger
import org.apache.spark.sql.types._
import org.slf4j.LoggerFactory

object StreamingJob {
  private val logger = LoggerFactory.getLogger(getClass)

  // Schema for incoming events
  val eventSchema: StructType = StructType(Seq(
    StructField("id", StringType, nullable = false),
    StructField("type", StringType, nullable = false),
    StructField("timestamp", LongType, nullable = false),
    StructField("data", MapType(StringType, StringType), nullable = true)
  ))

  def main(args: Array[String]): Unit = {
    // Initialize Spark Session with Streaming
    val spark = SparkSession.builder()
      .appName("Pravi Data Pipeline - Streaming")
      .config("spark.sql.streaming.checkpointLocation.enabled", "true")
      .config("spark.sql.extensions", "io.delta.sql.DeltaSparkSessionExtension")
      .config("spark.sql.catalog.spark_catalog", "org.apache.spark.sql.delta.catalog.DeltaCatalog")
      .getOrCreate()

    import spark.implicits._

    // Configuration
    val kafkaBootstrapServers = sys.env.getOrElse("KAFKA_BOOTSTRAP_SERVERS", "kafka:29092")
    val inputTopic = sys.env.getOrElse("INPUT_TOPIC", "pravi-events")
    val outputPath = sys.env.getOrElse("OUTPUT_PATH", "s3a://pravi-data/streaming/")
    val checkpointPath = sys.env.getOrElse("CHECKPOINT_PATH", "s3a://pravi-data/checkpoints/streaming/")

    logger.info(s"Starting streaming job")
    logger.info(s"Kafka servers: $kafkaBootstrapServers")
    logger.info(s"Input topic: $inputTopic")
    logger.info(s"Output path: $outputPath")

    try {
      // Read from Kafka
      val kafkaStream = spark.readStream
        .format("kafka")
        .option("kafka.bootstrap.servers", kafkaBootstrapServers)
        .option("subscribe", inputTopic)
        .option("startingOffsets", "latest")
        .option("failOnDataLoss", "false")
        .load()

      // Parse JSON messages
      val parsedStream = kafkaStream
        .select(
          from_json(col("value").cast("string"), eventSchema).as("event"),
          col("timestamp").as("kafka_timestamp"),
          col("partition"),
          col("offset")
        )
        .select(
          col("event.*"),
          col("kafka_timestamp"),
          col("partition"),
          col("offset")
        )

      // Process the stream
      val processedStream = processStream(parsedStream)

      // Write to Delta Lake with micro-batch
      val query = processedStream
        .writeStream
        .format("delta")
        .outputMode("append")
        .option("checkpointLocation", checkpointPath)
        .trigger(Trigger.ProcessingTime("10 seconds"))
        .start(outputPath)

      logger.info("Streaming query started")

      // Start additional aggregation query
      startAggregationQuery(parsedStream, checkpointPath)

      // Wait for termination
      query.awaitTermination()

    } catch {
      case e: Exception =>
        logger.error("Error during streaming", e)
        throw e
    } finally {
      spark.stop()
    }
  }

  def processStream(df: DataFrame): DataFrame = {
    logger.info("Processing stream...")

    df
      // Add processing metadata
      .withColumn("processing_timestamp", current_timestamp())
      .withColumn("processing_date", to_date(col("processing_timestamp")))

      // Calculate latency
      .withColumn("latency_ms",
        unix_timestamp(col("processing_timestamp")) * 1000 - col("timestamp")
      )

      // Add partitioning columns
      .withColumn("year", year(col("processing_timestamp")))
      .withColumn("month", month(col("processing_timestamp")))
      .withColumn("day", dayofmonth(col("processing_timestamp")))
      .withColumn("hour", hour(col("processing_timestamp")))

      // Data quality checks
      .withColumn("is_valid",
        col("id").isNotNull &&
        col("type").isNotNull &&
        col("timestamp").isNotNull &&
        col("latency_ms") > 0
      )
  }

  def startAggregationQuery(df: DataFrame, checkpointPath: String): Unit = {
    logger.info("Starting aggregation query...")

    val aggregationCheckpointPath = s"$checkpointPath/aggregation"

    // Real-time aggregations
    val aggregations = df
      .withWatermark("kafka_timestamp", "1 minute")
      .groupBy(
        window(col("kafka_timestamp"), "1 minute"),
        col("type")
      )
      .agg(
        count("*").as("count"),
        approx_count_distinct("id").as("unique_ids")
      )

    // Write aggregations to console for monitoring
    aggregations
      .writeStream
      .outputMode("update")
      .format("console")
      .option("truncate", "false")
      .option("checkpointLocation", aggregationCheckpointPath)
      .trigger(Trigger.ProcessingTime("30 seconds"))
      .start()
  }
}
