// Spielserver mit JavaFX-Oberfläche; mit --headless ohne Fenster startbar.
plugins {
    id("labyrinth.java-conventions")
    application
    alias(libs.plugins.javafx)
}

dependencies {
    implementation(project(":protocol"))
    implementation(project(":core"))
    implementation(libs.javalin)
    runtimeOnly(libs.logback.classic)
    testImplementation(libs.logback.classic)
}

// Projektversion aus gradle.properties als serverVersion in SERVER_INFO (A-46).
// Als Ressource statt im JAR-Manifest, damit sie auch bei run und in Tests verfügbar ist.
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("**/server-version.properties") {
        expand("version" to version)
    }
}

javafx {
    version = libs.versions.javafx.get()
    modules("javafx.controls")
}

application {
    mainClass = "edu.mci.labyrinth.server.ServerApp"
}

// Startklasse und JavaFX-Fenster werden nicht gemessen (Testplan 5.2).
val coverageExcludes = listOf(
    "edu/mci/labyrinth/server/ServerApp*",
    "edu/mci/labyrinth/server/ServerWindow*",
)

tasks.withType<JacocoReportBase>().configureEach {
    classDirectories.setFrom(
        sourceSets.main.get().output.classesDirs.asFileTree.matching {
            exclude(coverageExcludes)
        }
    )
}

// Mindestwert für die Testabdeckung (Testplan 5.1, NF-10).
// Teil von check: Ein Unterschreiten lässt den Build scheitern (AIP6-67).
tasks.jacocoTestCoverageVerification {
    violationRules {
        // server gesamt: mindestens 70 % Zeilenabdeckung
        rule {
            limit {
                counter = "LINE"
                minimum = "0.70".toBigDecimal()
            }
        }
        // Prüfklassen im Server: 100 % Zweigabdeckung (Testplan 5.1, 5.3; AIP6-65).
        // V-01, V-16, V-17 aus AIP6-33; V-02 bis V-04, V-13, V-14 folgen mit AIP6-34/35.
        rule {
            element = "CLASS"
            includes = listOf(
                "edu.mci.labyrinth.server.net.MessageValidator*",
                "edu.mci.labyrinth.server.lobby.LoginValidator*",
                "edu.mci.labyrinth.server.net.MessageRateLimiter*",
            )
            limit {
                counter = "BRANCH"
                minimum = "1.0".toBigDecimal()
            }
        }
    }
}
