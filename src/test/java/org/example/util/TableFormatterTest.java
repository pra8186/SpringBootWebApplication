package org.example.util;

import org.example.util.TableFormatter.Column;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link TableFormatter}.
 */
class TableFormatterTest {

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream captured;

    @BeforeEach
    void captureStdout() {
        captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured));
    }

    @AfterEach
    void restoreStdout() {
        System.setOut(originalOut);
    }

    private String output() {
        return captured.toString();
    }

    record Item(String name, String desc) {}

    private static final List<Column<Item>> COLUMNS = List.of(
            new Column<>("NAME", 10, Item::name),
            new Column<>("DESC", 15, Item::desc)
    );

    @Test
    void print_emptyList_printsNoRecords() {
        TableFormatter.print(List.of(), COLUMNS);
        assertEquals("(no records)" + System.lineSeparator(), output());
    }

    @Test
    void print_singleRow_printsHeaderSeparatorAndData() {
        TableFormatter.print(List.of(new Item("Pen", "A tool")), COLUMNS);

        String[] lines = output().split(System.lineSeparator());
        assertEquals(3, lines.length);
        assertTrue(lines[0].contains("NAME"));
        assertTrue(lines[1].contains("-+-"));
        assertTrue(lines[2].contains("Pen"));
    }

    @Test
    void print_multipleRows() {
        TableFormatter.print(List.of(
                new Item("A", "1"), new Item("B", "2"), new Item("C", "3")
        ), COLUMNS);

        String[] lines = output().split(System.lineSeparator());
        assertEquals(5, lines.length);
    }

    @Test
    void print_longValue_truncatedWithEllipsis() {
        TableFormatter.print(List.of(new Item("LongItemName", "short")), COLUMNS);

        String[] lines = output().split(System.lineSeparator());
        assertTrue(lines[2].contains("LongItemN\u2026"));
    }

    @Test
    void print_exactWidth_noTruncation() {
        TableFormatter.print(List.of(new Item("ExactlyTen", "desc")), COLUMNS);

        String[] lines = output().split(System.lineSeparator());
        assertTrue(lines[2].contains("ExactlyTen"));
        assertFalse(lines[2].contains("\u2026"));
    }

    @Test
    void print_shortValue_paddedWithSpaces() {
        TableFormatter.print(List.of(new Item("Hi", "Yo")), COLUMNS);

        String[] lines = output().split(System.lineSeparator());
        assertTrue(lines[2].startsWith("Hi        "));
    }

    @Test
    void print_nullValue_treatedAsEmpty() {
        record Nullable(String val) {}
        List<Column<Nullable>> cols = List.of(new Column<>("VAL", 10, Nullable::val));
        TableFormatter.print(List.of(new Nullable(null)), cols);

        String[] lines = output().split(System.lineSeparator());
        assertEquals(3, lines.length);
    }

    @Test
    void print_headerTruncatedWhenWiderThanColumn() {
        List<Column<Item>> narrow = List.of(new Column<>("VERY_LONG", 5, Item::name));
        TableFormatter.print(List.of(new Item("Hi", "x")), narrow);

        String[] lines = output().split(System.lineSeparator());
        assertEquals("VERY_", lines[0].trim());
    }
}
