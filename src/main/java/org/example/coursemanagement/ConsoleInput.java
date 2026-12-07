package org.example.coursemanagement;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Set;

/** Shared line input and navigation; business values retain their original whitespace. */
final class ConsoleInput {
    private final BufferedReader reader;
    private final PrintStream output;

    ConsoleInput(BufferedReader reader, PrintStream output) {
        this.reader = reader;
        this.output = output;
    }

    String read(String prompt) throws IOException {
        output.println(prompt);
        output.flush();
        var value = reader.readLine();
        if (value == null) throw new EndInput(true);
        var command = value.strip();
        if ("q".equalsIgnoreCase(command)) throw new EndInput(false);
        if ("c".equalsIgnoreCase(command)) throw new CancelOperation();
        return value;
    }

    String command(String prompt) throws IOException {
        return read(prompt).strip();
    }

    String choice(String prompt, Set<String> choices, String feedback) throws IOException {
        while (true) {
            var value = command(prompt);
            if (choices.contains(value)) return value;
            output.println(feedback);
        }
    }

    static final class EndInput extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final boolean eof;

        EndInput(boolean eof) { this.eof = eof; }
        boolean eof() { return eof; }
    }

    static final class CancelOperation extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
