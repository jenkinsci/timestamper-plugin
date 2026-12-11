package hudson.plugins.timestamper.action;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Run;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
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
}
