package com.lnt.ridedesk.admin;

import java.nio.charset.StandardCharsets;
import java.util.List;

public final class CsvExporter {

    private CsvExporter() {}

    public static byte[] toUtf8Csv(List<List<String>> rows) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        for (List<String> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) csv.append(',');
                csv.append(quote(guardFormula(row.get(i))));
            }
            csv.append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String guardFormula(String value) {
        String cell = value == null ? "" : value;
        int firstNonWhitespace = 0;
        while (firstNonWhitespace < cell.length()
                && Character.isWhitespace(cell.charAt(firstNonWhitespace))) {
            firstNonWhitespace++;
        }
        if (firstNonWhitespace < cell.length()
                && "=+-@".indexOf(cell.charAt(firstNonWhitespace)) >= 0) {
            return "'" + cell;
        }
        return cell;
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
