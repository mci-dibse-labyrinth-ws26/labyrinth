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
    // Compile-Abhängigkeit, weil der eigene Appender für das Serverfenster Logback-Klassen erweitert (4.3).
    implementation(libs.logback.classic)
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
    modules("javafx.controls", "javafx.fxml")
}

application {
    mainClass = "edu.mci.labyrinth.server.ServerApp"
}

// Startklasse, JavaFX-Fenster und FXML-Controller werden nicht gemessen (Testplan 5.2).
// Die Logik dahinter (ViewModels, Konfiguration) liegt in eigenen Klassen und wird getestet.
val coverageExcludes = listOf(
    "edu/mci/labyrinth/server/ServerApp*",
    "edu/mci/labyrinth/server/ServerWindow*",
    "edu/mci/labyrinth/server/ui/*Controller*",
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
    }
}
