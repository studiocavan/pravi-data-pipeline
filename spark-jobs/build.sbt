name := "pravi-spark-jobs"
version := "1.0.0"
scalaVersion := "2.12.18"

val sparkVersion = "3.5.0"
val kafkaVersion = "3.6.0"

libraryDependencies ++= Seq(
  // Spark Core
  "org.apache.spark" %% "spark-core" % sparkVersion % "provided",
  "org.apache.spark" %% "spark-sql" % sparkVersion % "provided",
  "org.apache.spark" %% "spark-streaming" % sparkVersion % "provided",

  // Spark Kafka Integration
  "org.apache.spark" %% "spark-sql-kafka-0-10" % sparkVersion,
  "org.apache.spark" %% "spark-streaming-kafka-0-10" % sparkVersion,

  // AWS S3 Support
  "org.apache.hadoop" % "hadoop-aws" % "3.3.4",
  "com.amazonaws" % "aws-java-sdk-bundle" % "1.12.565",

  // Delta Lake
  "io.delta" %% "delta-core" % "2.4.0",

  // JSON Processing
  "com.fasterxml.jackson.module" %% "jackson-module-scala" % "2.15.3",

  // Logging
  "org.slf4j" % "slf4j-api" % "2.0.9",
  "org.apache.logging.log4j" % "log4j-slf4j2-impl" % "2.21.1",

  // Testing
  "org.scalatest" %% "scalatest" % "3.2.17" % Test
)

assembly / assemblyMergeStrategy := {
  case PathList("META-INF", xs @ _*) => MergeStrategy.discard
  case "reference.conf" => MergeStrategy.concat
  case x if x.endsWith(".proto") => MergeStrategy.rename
  case x if x.contains("hadoop") => MergeStrategy.first
  case _ => MergeStrategy.first
}

assembly / assemblyJarName := s"${name.value}-${version.value}.jar"

// Exclude Scala library from the assembly JAR (provided by Spark)
assembly / assemblyOption := (assembly / assemblyOption).value.copy(includeScala = false)
