package local.selectpgp;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;

final class Release {
    static final String BASE="https://github.com/allan888/SelectToEncrypt/releases/";
    static final String LATEST=BASE+"latest";
    static final String PREFIX=BASE+"tag/v";

    static String version(String location) throws IOException {
        if (location==null || !location.startsWith(PREFIX)) throw new IOException();
        String v=location.substring(PREFIX.length());
        if (!v.matches("[0-9]{1,9}(\\.[0-9]{1,9}){1,2}")) throw new IOException();
        return v;
    }
    static boolean newer(String next,String installed) {
        String[] a=next.split("\\."), b=installed.split("\\.");
        for(int i=0;i<3;i++) {
            int x=i<a.length?Integer.parseInt(a[i]):0;
            int y=i<b.length?Integer.parseInt(b[i]):0;
            if(x!=y) return x>y;
        }
        return false;
    }
    private static HttpsURLConnection open(URL u) throws IOException {
        String host=u.getHost();
        if (!"https".equals(u.getProtocol()) || u.getUserInfo()!=null ||
                !(host.equals("github.com") || host.endsWith(".githubusercontent.com")))
            throw new IOException();
        HttpsURLConnection c=(HttpsURLConnection)u.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent","SelectToEncrypt-Update");
        return c;
    }
    static String latest() throws IOException {
        HttpsURLConnection c=open(new URL(LATEST));
        try {
            c.setRequestMethod("HEAD");
            int code=c.getResponseCode();
            if(code<300 || code>=400) throw new IOException();
            return version(c.getHeaderField("Location"));
        } finally { c.disconnect(); }
    }
    private static void get(String address,OutputStream out,int limit) throws IOException {
        URL url=new URL(address);
        for(int i=0;i<5;i++) {
            HttpsURLConnection c=open(url);
            try {
                int code=c.getResponseCode();
                if(code>=300 && code<400) {
                    url=new URL(url,c.getHeaderField("Location"));
                    continue;
                }
                if(code!=200) throw new IOException();
                try(InputStream in=c.getInputStream()) {
                    byte[] buf=new byte[8192];
                    int n;
                    while((n=in.read(buf))!=-1) {
                        limit-=n;
                        if(limit<0) throw new IOException();
                        out.write(buf,0,n);
                    }
                }
                return;
            } finally { c.disconnect(); }
        }
        throw new IOException();
    }
    static void download(String v,File target) throws Exception {
        String name="SelectToEncrypt-v"+v+".apk";
        String url=BASE+"download/v"+v+"/"+name;
        ByteArrayOutputStream check=new ByteArrayOutputStream();
        get(url+".sha256",check,512);
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(OutputStream stream=new java.security.DigestOutputStream(new FileOutputStream(target),digest)) {
            get(url,stream,32*1024*1024);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:digest.digest()) hex.append(String.format("%02x",b&255));
        if(!new String(check.toByteArray(),StandardCharsets.US_ASCII).trim().equals(hex+"  "+name))
            throw new SecurityException();
    }
}
