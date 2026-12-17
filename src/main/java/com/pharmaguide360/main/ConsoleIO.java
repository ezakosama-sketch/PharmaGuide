package com.pharmaguide360.main;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Small input/output helper for the console menus. Every read uses nextLine() only, which avoids
 * the classic Scanner "left-over newline" problem. When the input stream ends, Scanner throws
 * NoSuchElementException, which the menu catches to exit cleanly.
 */
public class ConsoleIO {
    private final Scanner scanner;
    private final PrintStream out;

    public ConsoleIO(Scanner scanner, PrintStream out) {
        this.scanner = scanner;
        this.out = out;
    }

    public void println(String text) {
        out.println(text);
    }

    public void print(String text) {
        out.print(text);
        out.flush();
    }

    /** Reads one trimmed line (may be empty). */
    public String readLine(String prompt) {
        print(prompt);
        return scanner.nextLine().trim();
    }

    /** Reads a non-empty line, asking again until the user types something. */
    public String readRequired(String prompt) {
        while (true) {
            String line = readLine(prompt);
            if (!line.isEmpty()) {
                return line;
            }
            println("This value is required.");
        }
    }

    /** Reads a whole number, asking again after invalid input. */
    public int readInt(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return InputValidator.parseInt("Input", line);
            } catch (ValidationException e) {
                println(e.getMessage());
            }
        }
    }

    public int readIntInRange(String prompt, int min, int max) {
        while (true) {
            int value = readInt(prompt);
            if (value >= min && value <= max) {
                return value;
            }
            println("Please enter a number between " + min + " and " + max + ".");
        }
    }

    public LocalDate readDate(String prompt) {
        while (true) {
            try {
                return InputValidator.parseDate(readLine(prompt));
            } catch (ValidationException e) {
                println(e.getMessage());
            }
        }
    }

    public LocalTime readTime(String prompt) {
        while (true) {
            try {
                return InputValidator.parseTime(readLine(prompt));
            } catch (ValidationException e) {
                println(e.getMessage());
            }
        }
    }

    public BigDecimal readMoney(String prompt) {
        while (true) {
            try {
                return InputValidator.parseMoney("Amount", readLine(prompt));
            } catch (ValidationException e) {
                println(e.getMessage());
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String line = readLine(prompt + " (y/n): ").toLowerCase();
            if (line.equals("y") || line.equals("yes")) {
                return true;
            }
            if (line.equals("n") || line.equals("no")) {
                return false;
            }
            println("Please answer y or n.");
        }
    }

    /** Reads a comma separated list of whole numbers, e.g. "1, 3, 4". */
    public List<Integer> readIntList(String prompt) {
        while (true) {
            String line = readRequired(prompt);
            List<Integer> values = new ArrayList<>();
            try {
                for (String part : line.split(",")) {
                    values.add(InputValidator.parseInt("List entry", part));
                }
                return values;
            } catch (ValidationException e) {
                println(e.getMessage() + " Example: 1, 2, 3");
            }
        }
    }
}
