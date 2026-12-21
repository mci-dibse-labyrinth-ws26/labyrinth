package edu.mci.labyrinth.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ServerEntryTest {

    @Test
    @Tag("F-302")
    void namesDirectServersByTheirAddress() {
        ServerEntry server = ServerEntry.direct("192.168.0.5", 9000);

        assertEquals("192.168.0.5:9000", server.name());
        assertEquals(server.name(), server.address());
        assertEquals(ServerEntry.DIRECT_STATUS, server.status());
    }

    @Test
    @Tag("F-302")
    void rejectsPortsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> ServerEntry.direct("localhost", 0));
        assertThrows(IllegalArgumentException.class, () -> ServerEntry.direct("localhost", 65_536));
    }
}
