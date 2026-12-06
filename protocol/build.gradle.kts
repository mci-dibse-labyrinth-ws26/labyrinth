// Nachrichtenklassen und JSON-Serialisierung für die Kommunikation über WebSocket.
plugins {
    id("labyrinth.java-conventions")
    `java-library`
}

dependencies {
    api(libs.jackson.databind)
}
