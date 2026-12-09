plugins {
    kotlin("jvm") version "2.4.21"
}

group = "org.vorpal"
version = "1.0-SNAPSHOT"

val kotestVersion = project.property("kotestVersion") as String

repositories {
    mavenCentral()
}

dependencies {
    testImplementation("io.kotest:kotest-property:${kotestVersion}")
    testImplementation("io.kotest:kotest-runner-junit5:${kotestVersion}")
    testImplementation("io.kotest:kotest-assertions-core:${kotestVersion}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(25)
}

tasks.test {
    useJUnitPlatform()
}