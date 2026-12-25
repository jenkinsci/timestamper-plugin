package hudson.plugins.timestamper.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Run;
import hudson.plugins.timestamper.io.TimestampsWriter;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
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
    }
}
