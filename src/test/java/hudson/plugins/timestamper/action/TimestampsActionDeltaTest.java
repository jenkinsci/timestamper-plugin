package hudson.plugins.timestamper.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Run;
import hudson.plugins.timestamper.io.TimestamperPaths;
import hudson.plugins.timestamper.io.TimestampsWriter;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.jvnet.hudson.test.Issue;

@Issue("JENKINS-17312")
class TimestampsActionDeltaTest {
    @TempDir
    private File folder;

    private Run<?, ?> build(String log) throws IOException {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(folder);
        when(build.getCharset()).thenReturn(StandardCharsets.UTF_8);
        when(build.getLogReader()).thenAnswer(invocation -> new StringReader(log));
        return build;
    }

    private List<String> lines(Run<?, ?> build, String query) throws IOException {
        try (var reader = TimestampsActionOutput.open(build, TimestampsActionQuery.create(query))) {
            return reader.lines().toList();
        }
    }

    @Test
    void attributesEachIntervalToTheLineThatStartedIt() throws IOException {
        var build = build("start\ncompile\ntest\npackage\ndone\n");
        try (var writer = new TimestampsWriter(build)) {
            writer.write(2000, 2);
            writer.write(3100, 1);
            writer.write(15500, 1);
            writer.write(20500, 1);
        }
        assertEquals(
                List.of("0.000  start", "1.100  compile", "12.400  test", "5.000  package", "0.000  done"),
                lines(build, "delta=next&appendLog"));
        assertEquals(List.of("0.000", "0.000", "1.100", "12.400", "5.000"), lines(build, "delta=previous"));
        assertEquals(List.of("2.000", "2.000", "3.100", "15.500", "20.500"), lines(build, ""));
    }

    @Test
    void keepsClockTimeAndLimitsTheComparisonToTheRequestedRange() throws IOException {
        var build = build("""
                [2026-01-01T00:01:01.000Z] first
                [2026-01-01T00:01:03.000Z] second
                [2026-01-01T00:01:08.125Z] third
                [2026-01-01T00:01:12.000Z] fourth
                """);
        String range = "startLine=2&endLine=-2&time=HH:mm:ss&timeZone=UTC&elapsed=s.SSS&appendLog";
        assertEquals(List.of("00:01:03 5.125  second", "00:01:08 0.000  third"), lines(build, range + "&DELTA=NEXT"));
        assertEquals(
                List.of("00:01:03 0.000  second", "00:01:08 5.125  third"), lines(build, range + "&delta=previous"));
        assertEquals(List.of("3.875", "0.000"), lines(build, "startLine=-2&delta=next"));
    }

    @Test
    void doesNotBridgeAnUnstampedLineOrReturnNegativeDurations() throws IOException {
        var build = build("""
                [2026-01-01T00:01:02.000Z] a
                no timestamp
                [2026-01-01T00:01:04.000Z] b
                [2026-01-01T00:01:03.000Z] c
                """);
        for (String direction : List.of("previous", "next")) {
            assertEquals(
                    List.of("0  a", "  no timestamp", "0  b", "0  c"),
                    lines(build, "delta=" + direction + "&precision=seconds&appendLog"));
        }
    }

    @Test
    void keepsLookaheadLocalToEachReaderAcrossBufferBoundaries() throws IOException {
        String longLine = "x".repeat(9000);
        var build = build("[2026-01-01T00:00:00.000Z] " + longLine
                + "\n[2026-01-01T00:00:02.000Z] second\n[2026-01-01T00:00:05.500Z] last");
        var query = TimestampsActionQuery.create("delta=next&appendLog");
        try (var first = TimestampsActionOutput.open(build, query);
                var second = TimestampsActionOutput.open(build, query)) {
            assertEquals("2.000  " + longLine, first.readLine());
            assertEquals("2.000  " + longLine, second.readLine());
            assertEquals(List.of("3.500  second", "0.000  last"), first.lines().toList());
            assertEquals(List.of("3.500  second", "0.000  last"), second.lines().toList());
        }
    }

    @Test
    void doesNotLookAheadPastEndLine() throws IOException {
        var build = build("valid\npartial\n");
        try (var writer = new TimestampsWriter(build)) {
            writer.write(42, 1);
        }
        Files.write(TimestamperPaths.timestampsFile(build), new byte[] {(byte) 0x80}, StandardOpenOption.APPEND);
        assertEquals(List.of("0.000"), lines(build, "delta=next&endLine=1"));
    }

    @Test
    void rejectsInvalidDirectionAndQueriesWithoutLogLines() {
        assertThrows(IllegalArgumentException.class, () -> TimestampsActionQuery.create("delta=other"));
        assertThrows(IllegalArgumentException.class, () -> TimestampsActionQuery.create("delta=next&currentTime"));
    }
}
