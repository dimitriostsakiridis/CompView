package com.example.compview.util;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Εξαγωγή πινάκων σε CSV (UTF-8 με BOM, ώστε τα ελληνικά να ανοίγουν σωστά στο Excel).
 */
public final class CsvExporter {

    private CsvExporter() {
    }

    /**
     * Ζητά προορισμό από τον χρήστη και γράφει το αρχείο.
     *
     * @return {@code true} όταν το αρχείο γράφτηκε
     */
    public static boolean export(Window owner, String defaultFileName,
                                 List<String> headers, List<List<String>> rows) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Εξαγωγή σε CSV");
        chooser.setInitialFileName(defaultFileName);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV αρχείο", "*.csv"));
        File target = chooser.showSaveDialog(owner);
        if (target == null) {
            return false;
        }

        try (Writer writer = new BufferedWriter(new OutputStreamWriter(
                Files.newOutputStream(target.toPath()), StandardCharsets.UTF_8))) {
            writer.write('\uFEFF');
            writeRow(writer, headers);
            for (List<String> row : rows) {
                writeRow(writer, row);
            }
            writer.flush();
            FxDialogs.info("Εξαγωγή CSV", "Το αρχείο αποθηκεύτηκε:\n" + target.getAbsolutePath());
            return true;
        } catch (IOException error) {
            FxDialogs.error("Εξαγωγή CSV", "Δεν ήταν δυνατή η εγγραφή του αρχείου. Ελέγξτε τα δικαιώματα του φακέλου.");
            return false;
        }
    }

    private static void writeRow(Writer writer, List<String> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                writer.write(';');
            }
            writer.write(escape(values.get(i)));
        }
        writer.write("\r\n");
    }

    private static String escape(String value) {
        String text = value == null ? "" : value;
        boolean needsQuotes = text.indexOf(';') >= 0 || text.indexOf('"') >= 0
                || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0;
        String escaped = text.replace("\"", "\"\"");
        return needsQuotes ? '"' + escaped + '"' : escaped;
    }
}
