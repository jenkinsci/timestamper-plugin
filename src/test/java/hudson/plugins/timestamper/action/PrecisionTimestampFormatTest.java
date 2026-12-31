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

import static java.util.Arrays.asList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import hudson.plugins.timestamper.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Unit test for the {@link PrecisionTimestampFormat} class.
 *
 * @author Steven G. Brown
 */
class PrecisionTimestampFormatTest {

    private static final List<Timestamp> TIMESTAMPS = Arrays.asList(
            new Timestamp(0, TimeUnit.SECONDS.toMillis(1)),
            //
            new Timestamp(1, TimeUnit.MINUTES.toMillis(1)),
            //
            new Timestamp(10, TimeUnit.HOURS.toMillis(1)),
            //
            new Timestamp(100, TimeUnit.DAYS.toMillis(1)),
            //
            new Timestamp(1000, TimeUnit.DAYS.toMillis(2)),
            //
            new Timestamp(10000, TimeUnit.DAYS.toMillis(3)));

    /** @return the test data */
    static Stream<Object> data() {
        return Stream.of(new Object[][] {
            {0, asList("0", "0", "0", "0", "1", "10")},
            {1, asList("0.0", "0.0", "0.0", "0.1", "1.0", "10.0")},
            {2, asList("0.00", "0.00", "0.01", "0.10", "1.00", "10.00")},
            {3, asList("0.000", "0.001", "0.010", "0.100", "1.000", "10.000")},
            {4, asList("0.0000", "0.0010", "0.0100", "0.1000", "1.0000", "10.0000")},
            {5, asList("0.00000", "0.00100", "0.01000", "0.10000", "1.00000", "10.00000")},
            {6, asList("0.000000", "0.001000", "0.010000", "0.100000", "1.000000", "10.000000")},
            {7, asList("0.0000000", "0.0010000", "0.0100000", "0.1000000", "1.0000000", "10.0000000")},
            {8, asList("0.00000000", "0.00100000", "0.01000000", "0.10000000", "1.00000000", "10.00000000")},
            {9, asList("0.000000000", "0.001000000", "0.010000000", "0.100000000", "1.000000000", "10.000000000")}
        });
    }

    @ParameterizedTest
    @MethodSource("data")
    void testApply(int precision, List<String> expectedResult) {
        PrecisionTimestampFormat format = new PrecisionTimestampFormat(precision);

        List<String> result = new ArrayList<>();
        for (Timestamp timestamp : TIMESTAMPS) {
            result.add(format.apply(timestamp));
        }

        assertThat(result, is(expectedResult));
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    void usesAsciiDigitsRegardlessOfTheFormatLocale() {
        Locale previous = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG"));
            Timestamp timestamp = new Timestamp(1007, 42000);
            assertThat(new PrecisionTimestampFormat(3).apply(timestamp), is("1.007"));
            assertThat(new PrecisionTimestampFormat(6).apply(timestamp), is("1.007000"));
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous);
        }
    }

    @Test
    void testApply_beforeBuildStart() {
        Timestamp timestamp = new Timestamp(-1500, 42000);
        assertThat(new PrecisionTimestampFormat(3).apply(timestamp), is("0.000"));
    }

    @Test
    void testEqualsAndHashCode() {
        EqualsVerifier.forClass(PrecisionTimestampFormat.class).verify();
    }
}
