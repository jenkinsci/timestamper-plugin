package hudson.plugins.timestamper.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Run;
import hudson.plugins.timestamper.io.TimestamperPaths;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimestampsActionOutputRangeTest {

    @TempDir
    private File folder;

    private Run<?, ?> buildWithPartialLastTimestamp() throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getLogReader()).thenAnswer(invocation -> new StringReader("first\nsecond\n"));
        Path timestamps = TimestamperPaths.timestampsFile(build);
        Files.createDirectories(timestamps.getParent());
        // A complete 42 ms timestamp followed by an incomplete varint.
        Files.write(timestamps, new byte[] {42, (byte) 0x80});
        return build;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, -2})
    void stopsBeforeIncompleteTimestampAfterEndLine(int endLine) throws IOException {
        Run<?, ?> build = buildWithPartialLastTimestamp();
        TimestampsActionQuery query = TimestampsActionQuery.create("appendLog&endLine=" + endLine);
        try (BufferedReader reader = TimestampsActionOutput.open(build, query)) {
            assertEquals("0.042  first", reader.readLine());
            assertNull(reader.readLine());
        }
    }

    @Test
    void emptyRangeDoesNotSkipPastEndLine() throws IOException {
        Run<?, ?> build = buildWithPartialLastTimestamp();
        TimestampsActionQuery query = TimestampsActionQuery.create("startLine=3&endLine=1");
        try (BufferedReader reader = TimestampsActionOutput.open(build, query)) {
            assertNull(reader.readLine());
        }
    }

    @Test
    void reportsIncompleteTimestampWithinRange() throws IOException {
        Run<?, ?> build = buildWithPartialLastTimestamp();
        TimestampsActionQuery query = TimestampsActionQuery.create("startLine=2&endLine=2");
        try (BufferedReader reader = TimestampsActionOutput.open(build, query)) {
            assertThrows(EOFException.class, reader::readLine);
        }
    }
}
