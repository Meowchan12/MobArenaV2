package vn.meowchan12.mobarenav2.exceptions;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;

/**
 * [v8.4.7]: Enhanced Configuration Exception with YAML Line Number Discovery.
 * Pinpoints the exact file, section, and line number where invalid syntax or missing keys occur.
 */
public class InvalidConfigurationException extends Exception {

    private final String fileName;
    private final String section;
    private final int lineNumber;

    public InvalidConfigurationException(String message, String fileName, String section, int lineNumber) {
        super(message);
        this.fileName = fileName;
        this.section = section;
        this.lineNumber = lineNumber;
    }

    public InvalidConfigurationException(String message, String fileName, String section) {
        this(message, fileName, section, -1);
    }

    public String getFileName() {
        return fileName;
    }

    public String getSection() {
        return section;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getFormattedLocation() {
        if (lineNumber > 0) {
            return fileName + " (Line " + lineNumber + ")";
        }
        return fileName;
    }

    /**
     * Scans a YAML file directly to find the 1-based line number of a section and optional field.
     */
    public static int findLineNumber(File file, String section, String field) {
        if (file == null || !file.exists()) return -1;
        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            int currentLine = 0;
            boolean inTargetSection = (section == null || section.isEmpty() || section.equalsIgnoreCase("ROOT"));
            int sectionHeaderLine = -1;

            while ((line = reader.readLine()) != null) {
                currentLine++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;

                if (!inTargetSection && section != null) {
                    if (line.startsWith(section + ":") || trimmed.startsWith(section + ":")) {
                        inTargetSection = true;
                        sectionHeaderLine = currentLine;
                        if (field == null || field.isEmpty()) {
                            return currentLine;
                        }
                    }
                } else {
                    if (field != null && (trimmed.startsWith(field + ":") || trimmed.startsWith("- " + field))) {
                        return currentLine;
                    }
                    // Exit target section if another root key is encountered
                    if (section != null && !section.equalsIgnoreCase("ROOT") && !line.startsWith(" ") && !line.startsWith("\t") && trimmed.endsWith(":")) {
                        break;
                    }
                }
            }
            return sectionHeaderLine;
        } catch (Exception ignored) {
            return -1;
        }
    }
}
