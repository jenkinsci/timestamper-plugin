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
package hudson.plugins.timestamper.format;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.plugins.timestamper.Timestamp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.time.DurationFormatUtils;

/**
 * Converts a time-stamp to the elapsed time format.
 *
 * @author Steven G. Brown
 */
public final class ElapsedTimestampFormat extends TimestampFormat {

    private final String elapsedTimeFormat;

    public ElapsedTimestampFormat(String elapsedTimeFormat) {
        this.elapsedTimeFormat = Objects.requireNonNull(elapsedTimeFormat);
    }

    /** {@inheritDoc} */
    @Override
    public String apply(@NonNull Timestamp timestamp) {
        if (timestamp.elapsedMillisKnown) {
            // a line can carry a time from before the build started, shown as the start
            long elapsedMillis = Math.max(timestamp.elapsedMillis, 0);
            String result = DurationFormatUtils.formatDuration(elapsedMillis, elapsedTimeFormat);
            return TimestampFormatUtils.sanitize(result);
        }
        return "";
    }

    @Override
    public void validate() throws FormatParseException, InvalidHtmlException {
        String result;
        try {
            result = DurationFormatUtils.formatDuration(1000L, elapsedTimeFormat);
        } catch (IllegalArgumentException e) {
            throw new FormatParseException(e);
        }

        String sanitized = TimestampFormatUtils.sanitize(result);
        if (!sanitized.equals(result)) {
            throw new InvalidHtmlException();
        }
    }

    /** {@inheritDoc} */
    @Override
    public String getPlainTextUrl() {
        String elapsedParamValue = elapsedTimeFormat;
        elapsedParamValue = FormatStringUtils.stripHtmlTags(elapsedParamValue);
        elapsedParamValue = FormatStringUtils.trim(elapsedParamValue);

        return "timestamps/?elapsed=" + URLEncoder.encode(elapsedParamValue, StandardCharsets.UTF_8) + "&appendLog";
    }

    /** {@inheritDoc} */
    @Override
    public int hashCode() {
        return elapsedTimeFormat.hashCode();
    }

    /** {@inheritDoc} */
    @Override
    public boolean equals(Object obj) {
        if (obj instanceof ElapsedTimestampFormat other) {
            return elapsedTimeFormat.equals(other.elapsedTimeFormat);
        }
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public String toString() {
        return new ToStringBuilder(this).append("format", elapsedTimeFormat).toString();
    }
}
