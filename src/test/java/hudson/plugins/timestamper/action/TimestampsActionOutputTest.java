package hudson.plugins.timestamper.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Run;
import hudson.plugins.timestamper.accessor.TimestampLogFileLineAccessor;
import hudson.plugins.timestamper.io.TimestampsWriter;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TimestampsActionOutputTest {

    @TempDir
    private File folder;

    @Test
    void closeWithoutReading() throws IOException {
        Run<?, ?> build = mock(Run.class);
        try (BufferedReader reader = TimestampsActionOutput.open(build, TimestampsActionQuery.create(""))) {
            // Closing without calling read() must not throw NullPointerException
        }
    }

    @Test
    void closeCurrentTimeWithoutReading() throws IOException {
        Run<?, ?> build = mock(Run.class);
        try (BufferedReader reader = TimestampsActionOutput.open(build, TimestampsActionQuery.create("currentTime"))) {
            // Sibling query.currentTime branch closes cleanly without reading
        }
    }

    @Test
    void closeAfterReading() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getLogReader()).thenReturn(new StringReader(""));

        try (BufferedReader reader = TimestampsActionOutput.open(build, TimestampsActionQuery.create(""))) {
            assertNull(reader.readLine());
        }
    }

    @Test
    void carriageReturnSegmentsMatchTimestamps() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getStartTimeInMillis()).thenReturn(0L);
        String logContent = "line1\rprogress 50%\rprogress 100%\r\nline2\n";
        when(build.getLogReader()).thenAnswer(inv -> new StringReader(logContent));

        try (TimestampsWriter writer = new TimestampsWriter(build)) {
            writer.writeLineEndings();
            writer.write(1000L, 1);
            writer.write(2000L, 1);
            writer.write(3000L, 1);
            writer.write(4000L, 1);
        }

        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog"))) {
            assertEquals(
                    List.of("1  line1", "2  progress 50%", "3  progress 100%", "4  line2"),
                    reader.lines().toList());
        }

        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-2"))) {
            assertEquals(List.of("3  progress 100%", "4  line2"), reader.lines().toList());
        }
    }

    @Test
    void leadingCrlfPreservesInitialEmptyLine() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getStartTimeInMillis()).thenReturn(0L);
        String logContent = "\r\nstart\n";
        when(build.getLogReader()).thenAnswer(inv -> new StringReader(logContent));

        try (TimestampsWriter writer = new TimestampsWriter(build)) {
            writer.writeLineEndings();
            writer.write(1000L, 1);
            writer.write(2000L, 1);
        }

        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog"))) {
            assertEquals(List.of("1  ", "2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-2"))) {
            assertEquals(List.of("1  ", "2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-1"))) {
            assertEquals(List.of("2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=2"))) {
            assertEquals(List.of("2  start"), reader.lines().toList());
        }
    }

    @Test
    void leadingCrPreservesInitialEmptyLine() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getStartTimeInMillis()).thenReturn(0L);
        String logContent = "\rstart\n";
        when(build.getLogReader()).thenAnswer(inv -> new StringReader(logContent));

        try (TimestampsWriter writer = new TimestampsWriter(build)) {
            writer.writeLineEndings();
            writer.write(1000L, 1);
            writer.write(2000L, 1);
        }

        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog"))) {
            assertEquals(List.of("1  ", "2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-2"))) {
            assertEquals(List.of("1  ", "2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-1"))) {
            assertEquals(List.of("2  start"), reader.lines().toList());
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=2"))) {
            assertEquals(List.of("2  start"), reader.lines().toList());
        }
    }

    @Test
    void accessorWithoutTimestampsFilePreservesLeadingCrAndCrLf() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getCharset()).thenReturn(StandardCharsets.UTF_8);
        when(build.getLogReader()).thenAnswer(inv -> new StringReader("\r\nstart\n"));

        try (TimestampLogFileLineAccessor accessor = new TimestampLogFileLineAccessor(build)) {
            assertEquals(2, accessor.getLineCount());
            assertEquals("", accessor.readLine().getLogFileLine().orElse(null));
            assertEquals("start", accessor.readLine().getLogFileLine().orElse(null));
            assertNull(accessor.readLine().getLogFileLine().orElse(null));
        }

        when(build.getLogReader()).thenAnswer(inv -> new StringReader("\rstart\n"));
        try (TimestampLogFileLineAccessor accessor = new TimestampLogFileLineAccessor(build)) {
            assertEquals(2, accessor.getLineCount());
            assertEquals("", accessor.readLine().getLogFileLine().orElse(null));
            assertEquals("start", accessor.readLine().getLogFileLine().orElse(null));
            assertNull(accessor.readLine().getLogFileLine().orElse(null));
        }
    }

    @Test
    void legacyTimestampsWithoutLineEndingsDoNotSplitOnCarriageReturn() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getStartTimeInMillis()).thenReturn(0L);
        String logContent = "a\rb\nc\n";
        when(build.getLogReader()).thenAnswer(inv -> new StringReader(logContent));

        try (TimestampsWriter writer = new TimestampsWriter(build)) {
            writer.write(1000L, 1);
            writer.write(2000L, 1);
        }

        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog"))) {
            assertEquals("1  a\rb\n2  c\n", readAll(reader));
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=-1"))) {
            assertEquals("2  c\n", readAll(reader));
        }
        try (BufferedReader reader =
                TimestampsActionOutput.open(build, TimestampsActionQuery.create("elapsed=s&appendLog&startLine=2"))) {
            assertEquals("2  c\n", readAll(reader));
        }
    }

    private static String readAll(Reader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        int ch;
        while ((ch = reader.read()) != -1) {
            sb.append((char) ch);
        }
        return sb.toString();
    }
}
