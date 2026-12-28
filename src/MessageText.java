package local.selectpgp;

import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.*;

final class MessageText extends OutputStream {
    // Drain the pipe even on overflow. Never return truncated plaintext.
    private final ByteArrayOutputStream data = new ByteArrayOutputStream();
    private boolean overflow;
    private static final int LIMIT = 192000;

    static boolean complete(String text) {
        String begin = "-----BEGIN PGP MESSAGE-----";
        String end = "-----END PGP MESSAGE-----";
        return text.startsWith(begin) && text.endsWith(end)
            && text.lastIndexOf(begin)==0 && text.indexOf(end)==text.length()-end.length();
    }
    @Override public void write(int b) {
        if (data.size()>=LIMIT) overflow=true;
        else data.write(b);
    }
    @Override public void write(byte[] b,int offset,int length) {
        if (length>LIMIT-data.size()) overflow=true;
        else data.write(b,offset,length);
    }
    String decode() throws CharacterCodingException {
        if (overflow) return null;
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data.toByteArray())).toString();
    }
}
