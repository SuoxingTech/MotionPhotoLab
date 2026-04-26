import org.gradle.api.publish.maven.MavenPublication
import java.io.FileInputStream
import java.util.Properties
import kotlin.apply

plugins {
    alias(libs.plugins.android.library)
    id("maven-publish")
}

group = "dev.suoxing"
version = "1.0.0-SNAPSHOT"

android {
    namespace = "dev.suoxing.motionphoto.library"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            consumerProguardFiles("consumer-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

dependencies {
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.muxer)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}

publishing {
    publications {
        create<MavenPublication>("release") {
            groupId = project.group.toString()
            artifactId = "motionphoto"
            version = project.version.toString()

            afterEvaluate {
                from(components["release"])
            }

            pom {
                name.set("MotionPhoto")
                description.set("Android Motion Photo compose and parse library.")
                url.set("https://github.com/SuoxingTech/MotionPhoto")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/license/mit")
                    }
                }
                developers {
                    developer {
                        id.set("suoxingtech")
                        name.set("Suoxing Tech")
                    }
                }
                scm {
                    url.set("https://github.com/SuoxingTech/MotionPhoto")
                    connection.set("scm:git:https://github.com/SuoxingTech/MotionPhoto.git")
                    developerConnection.set("scm:git:ssh://git@github.com/SuoxingTech/MotionPhoto.git")
                }
            }
        }
    }

    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/SuoxingTech/MotionPhotoLab")
            credentials {
                val prop = Properties().apply {
                    load(FileInputStream(File(rootProject.rootDir, "github.properties")))
                }
                val user: String? = prop.getProperty("gpr.user")
                val key: String? = prop.getProperty("gpr.key")

                username = user ?: System.getenv("GPR_USER")
                password = key ?: System.getenv("GPR_KEY")
            }
        }
    }
}
