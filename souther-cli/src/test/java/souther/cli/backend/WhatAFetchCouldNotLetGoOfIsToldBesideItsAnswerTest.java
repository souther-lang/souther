package souther.cli.backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a fetch could not let go of — a file it downloaded into, the directory's lock — is told
 * with what it is and why, and letting go goes on, so the fetch answers what it would have.
 */
class WhatAFetchCouldNotLetGoOfIsToldBesideItsAnswerTest {

    @Test
    void whatCouldNotBeLetGoOfIsToldWithWhyAndDoesNotEndTheFetch() {
        Path part = Path.of("backends", ".fetching-1.part");
        List<Unavailable.Line> told = new ArrayList<>();

        BackendFetch.letGo(() -> {
            throw new IOException("the file is in use");
        }, "cli.backend.left.part", part, told::add);

        assertEquals(1, told.size());
        assertEquals("cli.backend.left.part", told.getFirst().key());
        assertEquals(part, told.getFirst().arguments().getFirst());
        assertTrue(told.getFirst().arguments().get(1).toString().contains("the file is in use"),
                told.toString());
    }
}
