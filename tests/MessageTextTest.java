package local.selectpgp;

import java.nio.charset.*;

public class MessageTextTest {
    public static void main(String[] args) throws Exception {
        String block="-----BEGIN PGP MESSAGE-----\r\n\r\nabc\r\n-----END PGP MESSAGE-----";
        assert MessageText.complete(block);
        assert block.equals(MessageText.clipboardBlock("微信消息\n"+block+"\n备注"));
        assert MessageText.clipboardBlock("普通文本")==null;
        assert MessageText.clipboardBlock(block+block)==null;
        assert MessageText.clipboardBlock(block.substring(1))==null;
        assert !MessageText.complete(block+block);
        assert !MessageText.complete(block.substring(2));
        assert !MessageText.complete(block+"!");
        String s="  多行\r\n🔑\n ";
        MessageText out=new MessageText();
        for (byte b:s.getBytes(StandardCharsets.UTF_8)) out.write(b);
        assert s.equals(out.decode());
        out.write(new byte[192000]);
        assert out.decode()==null;
        MessageText malformed=new MessageText();
        malformed.write(0xff);
        try {
            malformed.decode();
            throw new AssertionError();
        } catch(CharacterCodingException expected) {}
        System.out.println("MessageText tests passed");
    }
}
