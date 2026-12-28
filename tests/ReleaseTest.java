package local.selectpgp;

import java.io.*;

public class ReleaseTest {
    public static void main(String[] args) throws Exception {
        assert Release.newer("1.10","1.9");
        assert Release.newer("1.4.1","1.4");
        assert !Release.newer("1.4","1.4.0");
        assert !Release.newer("1.9","2.0");
        assert Release.version(Release.PREFIX+"1.4").equals("1.4");
        for(String bad:new String[]{"https://example.org/tag/v3.0",Release.PREFIX+"1.4-beta",Release.PREFIX+"../"}) {
            try { Release.version(bad); throw new AssertionError(); }
            catch(IOException expected) {}
        }
        if(args.length==1) {
            String v=Release.latest();
            System.out.println("Latest v"+v);
            Release.download(v,new File(args[0]));
            System.out.println("SHA-256 OK");
        }
        System.out.println("Release tests passed");
    }
}
