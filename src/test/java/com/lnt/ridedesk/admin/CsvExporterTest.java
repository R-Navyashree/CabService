package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvExporterTest {

    @Test
    void writesUtf8BomQuotesCellsAndGuardsFormulaPrefixes() {
        byte[] bytes = CsvExporter.toUtf8Csv(List.of(
                List.of("Reference", "Pickup", "Note"),
                List.of("RD-1", "Bengaluru, India", "  =1+1")));
        String csv = new String(bytes, StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("\"Bengaluru, India\""));
        assertTrue(csv.contains("\"'  =1+1\""));
        assertTrue(csv.endsWith("\r\n"));
    }

    @Test
    void escapesQuotesInsideCells() {
        String csv = new String(CsvExporter.toUtf8Csv(
                List.of(List.of("A \"quoted\" value"))), StandardCharsets.UTF_8);

        assertTrue(csv.contains("\"A \"\"quoted\"\" value\""));
    }
}
