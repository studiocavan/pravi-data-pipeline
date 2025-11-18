plugins {
    kotlin("jvm") version "1.9.20"
    id("com.github.johnrengelman.shadow") version "8.1.1"
    application
}

group = "com.pravi.flink"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repository.apache.org/content/repositories/snapshots/")
}

val flinkVersion = "1.18.0"
val kafkaVersion = "3.6.0"
val jacksonVersion = "2.15.3"

dependencies {
    // Kotlin
    implementation(kotlin("stdlib"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // Flink Core
    implementation("org.apache.flink:flink-streaming-java:$flinkVersion")
    implementation("org.apache.flink:flink-clients:$flinkVersion")

    // Flink Kotlin
    implementation("org.apache.flink:flink-kotlin:$flinkVersion")

    // Flink Kafka Connector
    implementation("org.apache.flink:flink-connector-kafka:3.0.1-1.18")

    // Flink State Backend
    implementation("org.apache.flink:flink-statebackend-rocksdb:$flinkVersion")

    // JSON Processing
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:$jacksonVersion")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:$jacksonVersion")

    // Logging
    implementation("org.slf4j:slf4j-api:2.0.9")
    implementation("org.apache.logging.log4j:log4j-slf4j2-impl:2.21.1")
    implementation("org.apache.logging.log4j:log4j-api:2.21.1")
    implementation("org.apache.logging.log4j:log4j-core:2.21.1")

    // Testing
    testImplementation("org.apache.flink:flink-test-utils:$flinkVersion")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("com.pravi.flink.StreamingJobKt")
}

tasks {
    shadowJar {
        archiveBaseName.set("pravi-flink-job")
        archiveClassifier.set("")
        archiveVersion.set(version.toString())

        // Exclude signed files to avoid security exceptions
        exclude("META-INF/*.SF")
        exclude("META-INF/*.DSA")
        exclude("META-INF/*.RSA")

        // Relocate to avoid conflicts
        relocate("com.google.protobuf", "shadow.com.google.protobuf")

        mergeServiceFiles()
    }

    build {
        dependsOn(shadowJar)
    }

    test {
        useJUnitPlatform()
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        kotlinOptions {
            jvmTarget = "11"
            freeCompilerArgs = listOf("-Xjsr305=strict")
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}
