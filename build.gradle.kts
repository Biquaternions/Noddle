plugins {
    java
    id("org.springframework.boot") version "4.2.1"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.google.protobuf") version "0.10.1"
    id("io.freefair.lombok") version "9.8.3"
}

group = "io.canvasmc"
version = "0.0.1-SNAPSHOT"
description = "Noodle"

val awsVersion = "2.55.11"
val protobufVersion = "4.30.1"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Spring
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")

    // Database
    runtimeOnly("org.postgresql:postgresql")

    // Storage
    implementation("software.amazon.awssdk:s3:$awsVersion")
    implementation("software.amazon.awssdk:url-connection-client:$awsVersion")

    // Misc
    implementation("com.google.protobuf:protobuf-java:$protobufVersion")
    implementation("com.github.ben-manes.caffeine:caffeine")
    implementation("org.bouncycastle:bcprov-jdk18on:1.84")
    implementation("com.bucket4j:bucket4j_jdk17-core:8.24.0")
    implementation("com.github.seancfoley:ipaddress:5.6.2")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    compileOnly("org.jetbrains:annotations:26.0.2")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:$protobufVersion"
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
