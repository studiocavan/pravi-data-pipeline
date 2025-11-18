package com.pravi.spark

import org.apache.spark.sql.{DataFrame, SparkSession}
import org.apache.spark.sql.functions._
import org.apache.spark.sql.types._
import org.slf4j.LoggerFactory

object BatchProcessingJob {
  private val logger = LoggerFactory.getLogger(getClass)

  def main(args: Array[String]): Unit = {
    // Initialize Spark Session
    val spark = SparkSession.builder()
      .appName("Pravi Data Pipeline - Batch Processing")
      .config("spark.sql.extensions", "io.delta.sql.DeltaSparkSessionExtension")
      .config("spark.sql.catalog.spark_catalog", "org.apache.spark.sql.delta.catalog.DeltaCatalog")
      .getOrCreate()

    import spark.implicits._

    // Configuration
    val inputPath = sys.env.getOrElse("INPUT_PATH", "s3a://pravi-data/raw/")
    val outputPath = sys.env.getOrElse("OUTPUT_PATH", "s3a://pravi-data/processed/")
    val checkpointPath = sys.env.getOrElse("CHECKPOINT_PATH", "s3a://pravi-data/checkpoints/")

    logger.info(s"Starting batch processing job")
    logger.info(s"Input path: $inputPath")
    logger.info(s"Output path: $outputPath")

    try {
      // Read data from input
      val rawData: DataFrame = spark.read
        .option("inferSchema", "true")
        .option("header", "true")
        .parquet(inputPath)

      logger.info(s"Read ${rawData.count()} records from input")

      // Process data
      val processedData = processData(rawData)

      // Write results
      processedData
        .write
        .format("delta")
        .mode("overwrite")
        .option("overwriteSchema", "true")
        .save(outputPath)

      logger.info("Batch processing completed successfully")

      // Generate statistics
      generateStatistics(processedData)

    } catch {
      case e: Exception =>
        logger.error("Error during batch processing", e)
        throw e
    } finally {
      spark.stop()
    }
  }

  def processData(df: DataFrame): DataFrame = {
    logger.info("Processing data...")

    df
      // Add processing timestamp
      .withColumn("processing_timestamp", current_timestamp())

      // Add date partition columns
      .withColumn("year", year(col("processing_timestamp")))
      .withColumn("month", month(col("processing_timestamp")))
      .withColumn("day", dayofmonth(col("processing_timestamp")))

      // Clean and validate data
      .filter(col("id").isNotNull)

      // Add data quality flags
      .withColumn("data_quality_score",
        when(col("id").isNotNull && col("timestamp").isNotNull, 1.0)
        .otherwise(0.5)
      )
  }

  def generateStatistics(df: DataFrame): Unit = {
    logger.info("Generating statistics...")

    val stats = df.agg(
      count("*").as("total_records"),
      countDistinct("id").as("unique_ids"),
      avg("data_quality_score").as("avg_quality_score"),
      min("timestamp").as("min_timestamp"),
      max("timestamp").as("max_timestamp")
    )

    stats.show(false)
  }
}
