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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import hudson.plugins.timestamper.format.ElapsedTimestampFormat;
import hudson.plugins.timestamper.format.SystemTimestampFormat;
import hudson.plugins.timestamper.format.TimestampFormat;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import nl.jqno.equalsverifier.EqualsVerifier;
import nl.jqno.equalsverifier.Warning;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Unit test for the {@link TimestampsActionQuery} class.
 *
 * @author Steven G. Brown
 */
class TimestampsActionQueryTest {

    private static final Optional<Integer> NO_ENDLINE = Optional.empty();

    private static final Optional<String> NO_TIMEZONE = Optional.empty();

    private static final TimestampsActionQuery DEFAULT = new TimestampsActionQuery(
            0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(3)), false, false);

    /** @return the test data */
    static Stream<Object[]> data() {
        List<Object[]> testCases = new ArrayList<>();

        // No query
        testCases.add(new Object[] {"", DEFAULT});
        testCases.add(new Object[] {null, DEFAULT});

        // Precision format
        for (int precision = 0; precision <= 9; precision++) {
            testCases.add(new Object[] {
                "precision=" + precision,
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(precision)), false, false)
            });
        }
        List<String> precisionStrings = Arrays.asList("seconds", "milliseconds", "microseconds", "nanoseconds");
        for (int i = 0; i < precisionStrings.size(); i++) {
            testCases.add(new Object[] {
                "precision=" + precisionStrings.get(i),
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(i * 3)), false, false)
            });
        }
        testCases.addAll(Arrays.asList(new Object[][] {
            {"precision=-1", IllegalArgumentException.class},
            {"precision=invalid", NumberFormatException.class}
        }));

        // Time format
        testCases.add(new Object[] {
            "time=dd:HH:mm:ss",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Collections.singletonList(
                            new SystemTimestampFormat("dd:HH:mm:ss", NO_TIMEZONE, Locale.getDefault())),
                    false,
                    false)
        });
        testCases.add(new Object[] {
            "time=dd:HH:mm:ss&timeZone=GMT+10",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Collections.singletonList(
                            new SystemTimestampFormat("dd:HH:mm:ss", Optional.of("GMT+10"), Locale.getDefault())),
                    false,
                    false)
        });
        testCases.add(new Object[] {
            "time=dd:HH:mm:ss&timeZone=GMT-10",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Collections.singletonList(
                            new SystemTimestampFormat("dd:HH:mm:ss", Optional.of("GMT-10"), Locale.getDefault())),
                    false,
                    false)
        });
        testCases.add(new Object[] {
            "time=EEEE, d MMMM&locale=en",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Collections.singletonList(new SystemTimestampFormat("EEEE, d MMMM", NO_TIMEZONE, Locale.ENGLISH)),
                    false,
                    false)
        });
        testCases.add(new Object[] {
            "time=EEEE, d MMMM&locale=de",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Collections.singletonList(new SystemTimestampFormat("EEEE, d MMMM", NO_TIMEZONE, Locale.GERMAN)),
                    false,
                    false)
        });

        testCases.add(new Object[] {
            "time=EEEE&locale=fr_CA",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    List.of(new SystemTimestampFormat("EEEE", NO_TIMEZONE, Locale.CANADA_FRENCH)),
                    false,
                    false)
        });
        testCases.add(new Object[] {"time=EEEE&locale=en-US-", IllegalArgumentException.class});

        // Elapsed format
        testCases.add(new Object[] {
            "elapsed=s.SSS",
            new TimestampsActionQuery(
                    0, NO_ENDLINE, Collections.singletonList(new ElapsedTimestampFormat("s.SSS")), false, false)
        });

        // Multiple formats
        testCases.add(new Object[] {
            "precision=0&precision=1",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Arrays.asList(new PrecisionTimestampFormat(0), new PrecisionTimestampFormat(1)),
                    false,
                    false)
        });
        testCases.add(new Object[] {
            "time=dd:HH:mm:ss&elapsed=s.SSS",
            new TimestampsActionQuery(
                    0,
                    NO_ENDLINE,
                    Arrays.asList(
                            new SystemTimestampFormat("dd:HH:mm:ss", NO_TIMEZONE, Locale.getDefault()),
                            new ElapsedTimestampFormat("s.SSS")),
                    false,
                    false)
        });

        // Start line and end line
        List<Optional<Integer>> lineValues =
                Arrays.asList(Optional.of(-1), Optional.of(0), Optional.of(1), Optional.empty());
        for (Optional<Integer> startLine : lineValues) {
            for (Optional<Integer> endLine : lineValues) {
                List<String> params = new ArrayList<>();
                startLine.ifPresent(integer -> params.add("startLine=" + integer));
                endLine.ifPresent(integer -> params.add("endLine=" + integer));
                String query = String.join("&", params);

                if (!query.isEmpty()) {
                    testCases.add(new Object[] {
                        query,
                        new TimestampsActionQuery(startLine.orElse(0), endLine, DEFAULT.timestampFormats, false, false)
                    });
                }
            }
        }
        testCases.add(new Object[] {"startLine=invalid", NumberFormatException.class});
        testCases.add(new Object[] {"endLine=invalid", NumberFormatException.class});

        // Append log line
        Map<String, Boolean> appendLogParams = new HashMap<>();
        appendLogParams.put("appendLog", true);
        appendLogParams.put("appendLog=true", true);
        appendLogParams.put("appendLog=false", false);
        for (Map.Entry<String, Boolean> mapEntry : appendLogParams.entrySet()) {
            String appendLogParam = mapEntry.getKey();
            boolean appendLog = mapEntry.getValue();

            testCases.add(new Object[] {
                appendLogParam, new TimestampsActionQuery(0, NO_ENDLINE, DEFAULT.timestampFormats, appendLog, false)
            });
            testCases.add(new Object[] {
                "precision=0&" + appendLogParam,
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(0)), appendLog, false)
            });
            testCases.add(new Object[] {
                appendLogParam + "&precision=0",
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(0)), appendLog, false)
            });
        }

        // Current time
        Map<String, Boolean> currentTimeParams = new HashMap<>();
        currentTimeParams.put("currentTime", true);
        currentTimeParams.put("currentTime=true", true);
        currentTimeParams.put("currentTime=false", false);
        for (Map.Entry<String, Boolean> mapEntry : currentTimeParams.entrySet()) {
            String currentTimeParam = mapEntry.getKey();
            boolean currentTime = mapEntry.getValue();

            testCases.add(new Object[] {
                currentTimeParam, new TimestampsActionQuery(0, NO_ENDLINE, DEFAULT.timestampFormats, false, currentTime)
            });
            testCases.add(new Object[] {
                "precision=0&" + currentTimeParam,
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(0)), false, currentTime)
            });
            testCases.add(new Object[] {
                currentTimeParam + "&precision=0",
                new TimestampsActionQuery(
                        0, NO_ENDLINE, Collections.singletonList(new PrecisionTimestampFormat(0)), false, currentTime)
            });
        }

        return testCases.stream();
    }

    @ParameterizedTest
    @MethodSource("data")
    void testCreate(String queryString, Object expectedResult) {
        if (expectedResult instanceof Class<?>) {
            @SuppressWarnings("unchecked")
            Class<? extends Throwable> expectedThrowable = (Class<? extends Throwable>) expectedResult;
            assertThrows(expectedThrowable, () -> TimestampsActionQuery.create(queryString));
        } else {
            TimestampsActionQuery query = TimestampsActionQuery.create(queryString);
            assertThat(query, is(expectedResult));
        }
    }

    @ParameterizedTest
    @MethodSource("data")
    void testCreate_changeCaseOfQueryParameterNames(String queryString, Object expectedResult) {
        queryString = changeCaseOfQueryParameterNames(queryString);
        testCreate(queryString, expectedResult);
    }

    static Stream<TimestampFormat> plainTextFormats() {
        return Stream.of(
                new ElapsedTimestampFormat("'#'HH:mm:ss"),
                new SystemTimestampFormat("HH:mm:ss'%'", NO_TIMEZONE, Locale.GERMAN),
                new SystemTimestampFormat("HH:mm:ss", Optional.of("Etc/GMT+5"), Locale.ENGLISH),
                new SystemTimestampFormat("EEEE, d MMMM", NO_TIMEZONE, Locale.forLanguageTag("sr-Latn-RS")),
                new SystemTimestampFormat("HH:mm", NO_TIMEZONE, Locale.forLanguageTag("en-US-u-nu-latn")),
                new SystemTimestampFormat("EEEE", NO_TIMEZONE, Locale.ROOT),
                new SystemTimestampFormat("EEEE", NO_TIMEZONE, Locale.of("no", "NO", "NY")));
    }

    @ParameterizedTest
    @MethodSource("plainTextFormats")
    void plainTextLinkPreservesFormatAndLog(TimestampFormat format) {
        format.validate();
        URI link = URI.create(format.getPlainTextUrl());
        TimestampsActionQuery query = TimestampsActionQuery.create(link.getRawQuery());
        assertThat(query, is(new TimestampsActionQuery(0, NO_ENDLINE, List.of(format), true, false)));
    }

    @Test
    void testEqualsAndHashCode() {
        EqualsVerifier.forClass(TimestampsActionQuery.class)
                .suppress(Warning.NULL_FIELDS)
                .verify();
    }

    /**
     * Change the case of all query parameter names.
     *
     * @return the modified query
     */
    private String changeCaseOfQueryParameterNames(String query) {
        if (query == null || query.isEmpty()) {
            return query;
        }

        Pattern paramNamePattern = Pattern.compile("(^|&)(.+?)(=|&|$)");
        Matcher m = paramNamePattern.matcher(query);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group();
            name = name.toLowerCase().equals(name) ? name.toUpperCase() : name.toLowerCase();
            m.appendReplacement(sb, name);
        }
        m.appendTail(sb);
        String result = sb.toString();

        if (result.equals(query)) {
            throw new IllegalStateException("Invalid test. No changes made to query: " + query);
        }
        return result;
    }
}
