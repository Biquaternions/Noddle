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
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-webclient")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-r2dbc")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    // starts deploy/test/compose.yml for bootRun with the dev profile, never part of the built jar
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    // Database
    implementation("org.jooq:jooq")
    implementation("io.r2dbc:r2dbc-pool")
    implementation("org.postgresql:r2dbc-postgresql")

    // Storage
    implementation("software.amazon.awssdk:s3:$awsVersion")
    implementation("software.amazon.awssdk:netty-nio-client:$awsVersion")

    // Misc
    implementation("com.google.protobuf:protobuf-java:$protobufVersion")
    implementation("com.github.ben-manes.caffeine:caffeine")
    implementation("org.bouncycastle:bcprov-jdk18on:1.84")
    implementation("com.bucket4j:bucket4j_jdk17-core:8.24.0")
    implementation("com.github.seancfoley:ipaddress:5.6.2")

    testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webclient-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-r2dbc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-r2dbc")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:$protobufVersion"
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
