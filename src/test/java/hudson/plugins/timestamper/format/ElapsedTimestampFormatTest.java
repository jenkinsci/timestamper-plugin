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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import hudson.plugins.timestamper.Timestamp;
import nl.jqno.equalsverifier.EqualsVerifier;
import nl.jqno.equalsverifier.Warning;
import org.junit.jupiter.api.Test;

/**
 * Unit test for the {@link ElapsedTimestampFormat} class.
 *
 * @author Steven G. Brown
 */
class ElapsedTimestampFormatTest {

    @Test
    void testApply() {
        String elapsedTimeFormat = "ss.S";
        Timestamp timestamp = new Timestamp(123, 42000);
        assertThat(new ElapsedTimestampFormat(elapsedTimeFormat).apply(timestamp), is("00.123"));
    }

    @Test
    void testApply_beforeBuildStart() {
        Timestamp timestamp = new Timestamp(-1500, 42000);
        assertThat(new ElapsedTimestampFormat("ss.S").apply(timestamp), is("00.000"));
    }

    @Test
    void testApply_withInvalidHtml() {
        String elapsedTimeFormat = "'<b>'HH:mm:ss.S'</b><script>console.log(\"foo\")</script>'";
        Timestamp timestamp = new Timestamp(123, 42000);
        assertThat(new ElapsedTimestampFormat(elapsedTimeFormat).apply(timestamp), is("<b>00:00:00.123</b>"));
    }

    @Test
    void testValidate() {
        String elapsedTimeFormat = "'<b>'HH:mm:ss.S'</b>'";
        new ElapsedTimestampFormat(elapsedTimeFormat).validate();
    }

    @Test
    void testValidate_withFormatParseException() {
        String elapsedTimeFormat = "'yMdHms''S";
        assertThrows(FormatParseException.class, () -> new ElapsedTimestampFormat(elapsedTimeFormat).validate());
    }

    @Test
    void testValidate_withInvalidHtml() {
        String elapsedTimeFormat = "'<b>'HH:mm:ss.S'</b><script>console.log(\"foo\")</script>'";
        assertThrows(InvalidHtmlException.class, () -> new ElapsedTimestampFormat(elapsedTimeFormat).validate());
    }

    @Test
    void testGetPlainTextUrl() {
        ElapsedTimestampFormat format = new ElapsedTimestampFormat("'<b>'HH:mm:ss.S'</b> '");
        assertThat(format.getPlainTextUrl(), is("timestamps/?elapsed=HH%3Amm%3Ass.S&appendLog"));
    }

    @Test
    void testGetPlainTextUrl_excessWhitespace() {
        ElapsedTimestampFormat format = new ElapsedTimestampFormat(" ' <b> ' HH:mm:ss.S ' </b> ' ");
        assertThat(format.getPlainTextUrl(), is("timestamps/?elapsed=HH%3Amm%3Ass.S&appendLog"));
    }

    @Test
    void testEqualsAndHashCode() {
        EqualsVerifier.forClass(ElapsedTimestampFormat.class)
                .suppress(Warning.NULL_FIELDS)
                .verify();
    }
}
