/*
 * The MIT License
 *
 * Copyright (c) 2016 Steven G. Brown
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package hudson.plugins.timestamper.action;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.console.ConsoleNote;
import hudson.model.Run;
import hudson.plugins.timestamper.Timestamp;
import hudson.plugins.timestamper.accessor.TimestampLogFileLine;
import hudson.plugins.timestamper.accessor.TimestampLogFileLineAccessor;
import hudson.plugins.timestamper.action.TimestampsActionQuery.Delta;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TimeZone;
import java.util.function.Function;
import org.apache.commons.lang3.time.DurationFormatUtils;

/**
 * Generate a page of time-stamps on behalf of {@link TimestampsAction}.
 *
 * <p>Each line contains time-stamps for the equivalent line in the console log, and optionally
 * includes the console log text.
 *
 * <p>By default, the elapsed time will be displayed in seconds, with three places after the decimal
 * point. The output can be configured by providing the following query parameters. The output can
 * include multiple time-stamp formats by providing multiple parameters.
 *
 * <ul>
 *   <li>"precision": Display the elapsed time in seconds, with a certain number of places after the
 *       decimal point. Accepts a number of decimal places or values such as "seconds" and
 *       "milliseconds".
 *   <li>"time": Display the system clock time. Accepts the {@link SimpleDateFormat} format.
 *   <li>"timeZone": Time zone used when displaying the system clock time. Accepts the {@link
 *       TimeZone} ID format.
 *   <li>"elapsed": Display the elapsed time since the start of the build. Accepts the {@link
 *       DurationFormatUtils} format.
 *   <li>"delta": Use the interval to the next or previous line for elapsed time and precision.
 *   <li>"appendLog": Display the console log line after the time-stamp.
 *   <li>"startLine": Display the time-stamps starting from a certain line. Accepts a positive
 *       integer to start at that line, or a negative integer to start that many lines back from the
 *       end.
 *   <li>"endLine": Display the time-stamps ending at a certain line. Accepts a positive integer to
 *       finish at that line, or a negative integer to finish that many lines back from the end.
 *   <li>"locale": Select the locale to use when displaying the system clock time.
 *   <li>"currentTime": Display the current time instead of reading time-stamps from the build.
 *   <li>
 * </ul>
 *
 * @author Steven G. Brown
 */
public class TimestampsActionOutput {

    /**
     * Open a reader which provides the page of time-stamps.
     *
     * @return a {@link BufferedReader}
     */
    public static BufferedReader open(Run<?, ?> build, TimestampsActionQuery query) {
        long buildStartTime = build.getStartTimeInMillis();
        long millisSinceEpoch = System.currentTimeMillis();
        Timestamp currentTimestamp = new Timestamp(millisSinceEpoch - buildStartTime, millisSinceEpoch);

        return open(query, currentTimestamp, build);
    }

    static BufferedReader open(
            final TimestampsActionQuery query, final Timestamp currentTimestamp, final Run<?, ?> build) {
        if (query.currentTime) {
            List<String> parts = new ArrayList<>();
            for (Function<Timestamp, String> format : query.timestampFormats) {
                parts.add(format.apply(currentTimestamp));
            }
            String result = String.join(" ", parts) + "\n";
            return new BufferedReader(new StringReader(result));
        }

        final StringBuilder buffer = new StringBuilder();

        Reader reader = new Reader() {
            int linesRead;
            Optional<Integer> endLine = Optional.empty();
            boolean started;
            TimestampLogFileLineAccessor timestampLogFileLineAccessor;
            Optional<Timestamp> previous = Optional.empty();
            TimestampLogFileLine pending;

            @Override
            public int read(@NonNull char[] cbuf, int off, int len) throws IOException {
                if (!started) {
                    timestampLogFileLineAccessor = new TimestampLogFileLineAccessor(build);
                    linesRead = readToStartLine(query);
                    endLine = resolveEndLine(query);
                    started = true;
                }
                while (buffer.length() < len && (endLine.isEmpty() || linesRead < endLine.get())) {
                    Optional<String> nextLine = readNextLine(query);
                    if (nextLine.isEmpty()) {
                        break;
                    }
                    linesRead++;
                    buffer.append(nextLine.get());
                    buffer.append("\n");
                }
                int numRead = new StringReader(buffer.toString()).read(cbuf, off, len);
                buffer.delete(0, numRead >= 0 ? numRead : buffer.length());
                return numRead;
            }

            private int readToStartLine(TimestampsActionQuery query) throws IOException {
                int linesToSkip = Math.max(query.startLine - 1, 0);
                if (query.startLine < 0) {
                    linesToSkip = Math.max(timestampLogFileLineAccessor.getLineCount() + query.startLine, 0);
                }

                for (int line = 0; line < linesToSkip; line++) {
                    timestampLogFileLineAccessor.skipLine();
                }
                return linesToSkip;
            }

            private Optional<Integer> resolveEndLine(TimestampsActionQuery query) throws IOException {
                if (query.endLine.isPresent() && query.endLine.get() < 0) {
                    return Optional.of(timestampLogFileLineAccessor.getLineCount() + query.endLine.get() + 1);
                }
                return query.endLine;
            }

            private Optional<String> readNextLine(TimestampsActionQuery query) throws IOException {

                TimestampLogFileLine line = pending != null ? pending : timestampLogFileLineAccessor.readLine();
                pending = null;
                Optional<Timestamp> timestamp = line.getTimestamp();
                Optional<String> logFileLine = line.getLogFileLine();
                if (timestamp.isEmpty() && logFileLine.isEmpty()) {
                    return Optional.empty();
                }

                if (query.delta == Delta.PREVIOUS) {
                    Optional<Timestamp> current = timestamp;
                    timestamp = current.map(t -> new Timestamp(interval(previous.orElse(t), t), t.millisSinceEpoch));
                    previous = current;
                } else if (query.delta == Delta.NEXT && timestamp.isPresent()) {
                    Timestamp current = timestamp.get();
                    Timestamp next = current;
                    if (endLine.isEmpty() || linesRead + 1 < endLine.get()) {
                        pending = timestampLogFileLineAccessor.readLine();
                        next = pending.getTimestamp().orElse(current);
                    }
                    timestamp = Optional.of(new Timestamp(interval(current, next), current.millisSinceEpoch));
                }

                String result = "";
                if (timestamp.isPresent()) {
                    List<String> parts = new ArrayList<>();
                    for (Function<Timestamp, String> format : query.timestampFormats) {
                        parts.add(format.apply(timestamp.get()));
                    }
                    result = String.join(" ", parts);
                }
                if (query.appendLogLine) {
                    result += "  ";
                    if (logFileLine.isPresent()) {
                        result += ConsoleNote.removeNotes(logFileLine.get());
                    }
                }

                return Optional.of(result);
            }

            @Override
            public void close() throws IOException {
                if (timestampLogFileLineAccessor != null) {
                    timestampLogFileLineAccessor.close();
                }
            }
        };

        return new BufferedReader(reader);
    }

    private static long interval(Timestamp from, Timestamp to) {
        return from.elapsedMillisKnown && to.elapsedMillisKnown
                ? to.elapsedMillis - from.elapsedMillis
                : to.millisSinceEpoch - from.millisSinceEpoch;
    }

    private TimestampsActionOutput() {}
}
