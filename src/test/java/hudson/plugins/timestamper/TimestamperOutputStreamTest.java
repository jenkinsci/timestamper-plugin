/*
 * The MIT License
 *
 * Copyright (c) 2013 Steven G. Brown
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
package hudson.plugins.timestamper;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import hudson.plugins.timestamper.io.TimestampsWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit test for the TimestamperOutputStream class.
 *
 * @author Steven G. Brown
 */
class TimestamperOutputStreamTest {

    private static final char NEWLINE = 0x0A;
    private static final char CARRIAGE_RETURN = 0x0D;

    private OutputStream delegate;

    private TimestampsWriter writer;

    private OutputStream timestamperOutputStream;

    private byte[] data;

    private byte[] dataTwoLines;

    @BeforeEach
    void setUp() {
        delegate = mock(OutputStream.class);
        writer = mock(TimestampsWriter.class);
        timestamperOutputStream = new TimestamperOutputStream(delegate, writer);
        data = new byte[] {'a', (byte) NEWLINE};
        dataTwoLines = new byte[] {'a', (byte) NEWLINE, 'b', (byte) NEWLINE};
    }

    @AfterEach
    void tearDown() throws Exception {
        timestamperOutputStream.close();
    }

    @Test
    void testPassThroughWriteByteArray() throws Exception {
        timestamperOutputStream.write(data);
        verify(delegate).write(data);
    }

    @Test
    void testPassThroughWriteByteArrayWithOffset() throws Exception {
        timestamperOutputStream.write(data, 0, 1);
        verify(delegate).write(data, 0, 1);
    }

    @Test
    void testPassThroughWriteByte() throws Exception {
        timestamperOutputStream.write(42);
        verify(delegate).write(42);
    }

    @Test
    void testPassThroughFlush() throws Exception {
        timestamperOutputStream.flush();
        verify(delegate).flush();
    }

    @Test
    void testPassThroughClose() throws Exception {
        timestamperOutputStream.close();
        verify(delegate).close();
    }

    @Test
    void testWriteIntOneCharacter() throws Exception {
        timestamperOutputStream.write('a');
        verify(writer).write(anyLong(), eq(1));
    }

    @Test
    void testWriteIntOneLine() throws Exception {
        timestamperOutputStream.write('a');
        timestamperOutputStream.write(NEWLINE);
        verify(writer).write(anyLong(), eq(1));
    }

    @Test
    void testWriteIntTwoLines() throws Exception {
        timestamperOutputStream.write('a');
        timestamperOutputStream.write(NEWLINE);
        timestamperOutputStream.write('b');
        verify(writer, times(2)).write(anyLong(), eq(1));
    }

    @Test
    void unicode() throws Exception {
        String symbol = "Envoi d'une requˆte 'Ping'  127.0.0.1 avec 32 octets de donn‚esÿ:";
        timestamperOutputStream.write(symbol.getBytes(Charset.forName("Windows-1252")));
        timestamperOutputStream.write(NEWLINE);
        timestamperOutputStream.write('b');
        verify(writer, times(2)).write(anyLong(), eq(1));
    }

    @Test
    void testWriteByteArray() throws Exception {
        timestamperOutputStream.write(data);
        verify(writer).write(anyLong(), eq(1));
    }

    @Test
    void testWriteByteArrayTwoLines() throws Exception {
        timestamperOutputStream.write(dataTwoLines);
        verify(writer).write(anyLong(), eq(2));
    }

    @Test
    void testWriteByteArraySegment() throws Exception {
        timestamperOutputStream.write(dataTwoLines, 0, data.length);
        verify(writer).write(anyLong(), eq(1));
    }

    @Test
    void testWriteByteArraySegmentTwoLines() throws Exception {
        timestamperOutputStream.write(dataTwoLines, 0, dataTwoLines.length);
        verify(writer).write(anyLong(), eq(2));
    }

    @Test
    void testNoWritesAfterError() throws Exception {
        doThrow(new IOException()).when(writer).write(anyLong(), anyInt());
        timestamperOutputStream.write(data);
        timestamperOutputStream.write(data);
        verify(writer, times(1)).write(anyLong(), anyInt());
    }

    @Test
    void testWriteDigest() throws Exception {
        timestamperOutputStream.close();
        verify(writer).writeDigest();
    }

    @Test
    void testNoDigestAfterWriteError() throws Exception {
        doThrow(new IOException()).when(writer).write(anyLong(), anyInt());
        timestamperOutputStream.write(data);
        timestamperOutputStream.close();
        verify(writer, never()).writeDigest();
    }

    @Test
    void testNoDigestAfterCloseError() throws Exception {
        doThrow(new IOException()).when(writer).close();
        timestamperOutputStream.close();
        verify(writer, never()).writeDigest();
    }

    @Test
    void testWriteLoneCarriageReturns() throws Exception {
        byte[] crData = new byte[] {'a', (byte) CARRIAGE_RETURN, 'b', (byte) CARRIAGE_RETURN, 'c', (byte) NEWLINE};
        timestamperOutputStream.write(crData);
        verify(writer).write(anyLong(), eq(3));
    }

    @Test
    void testWriteCrLfCountsSingleLineAcrossCalls() throws Exception {
        timestamperOutputStream.write('a');
        timestamperOutputStream.write(CARRIAGE_RETURN);
        timestamperOutputStream.write(NEWLINE);
        timestamperOutputStream.write('b');
        timestamperOutputStream.write(CARRIAGE_RETURN);
        timestamperOutputStream.write(NEWLINE);
        verify(writer, times(2)).write(anyLong(), eq(1));
    }

    @Test
    void testWriteConsecutiveCarriageReturns() throws Exception {
        byte[] crData = new byte[] {'a', (byte) CARRIAGE_RETURN, (byte) CARRIAGE_RETURN, 'b', (byte) NEWLINE};
        timestamperOutputStream.write(crData);
        verify(writer).write(anyLong(), eq(3));
    }

    @Test
    void testWriteLeadingCrLfAndLeadingCr() throws Exception {
        byte[] crLfStart = new byte[] {(byte) CARRIAGE_RETURN, (byte) NEWLINE, 's', 't', 'a', 'r', 't', (byte) NEWLINE};
        timestamperOutputStream.write(crLfStart);
        verify(writer).writeLineEndings();
        verify(writer).write(anyLong(), eq(2));

        TimestamperOutputStream secondStream = new TimestamperOutputStream(delegate, writer);
        byte[] crStart = new byte[] {(byte) CARRIAGE_RETURN, 's', 't', 'a', 'r', 't', (byte) NEWLINE};
        secondStream.write(crStart);
        verify(writer, times(2)).write(anyLong(), eq(2));
    }

    @Test
    void testWritesLineEndingsMarkerOnce() throws Exception {
        timestamperOutputStream.write('a');
        timestamperOutputStream.write(NEWLINE);
        timestamperOutputStream.write('b');
        timestamperOutputStream.write(NEWLINE);
        verify(writer, times(1)).writeLineEndings();
    }
}
