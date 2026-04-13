plugins {
  `java-library`
  id("io.papermc.paperweight.userdev") version "2.0.0-beta.19"
  id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "com.fatsan1975"
version = "1.0.0"
description = "robust Folia/Paper permissions plugin"

java {
  toolchain.languageVersion = JavaLanguageVersion.of(21)
  withSourcesJar()
  withJavadocJar()
}

repositories {
  mavenCentral()
  maven("https://jitpack.io")
  maven("https://repo.extendedclip.com/releases/")
}

dependencies {
  paperweight.paperDevBundle("1.21.11-R0.1-SNAPSHOT")
  compileOnly("com.github.MilkBowl:VaultAPI:1.7") {
    isTransitive = false
  }
  compileOnly("me.clip:placeholderapi:2.11.7")

  testImplementation(platform("org.junit:junit-bom:5.10.2"))
  testImplementation("org.junit.jupiter:junit-jupiter")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
  compileJava {
    options.release = 21
    options.encoding = Charsets.UTF_8.name()
  }

  processResources {
    filteringCharset = Charsets.UTF_8.name()
  }

  javadoc {
    options.encoding = Charsets.UTF_8.name()
  }

  test {
    useJUnitPlatform()
  }
}
