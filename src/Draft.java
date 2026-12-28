package local.selectpgp;

// UTF-16 offsets are the same offsets used by Android editors.
final class Draft {
    final String pkg,text;
    final int field,uid,pid,start,end;
    Draft(String pkg,int field,int uid,int pid,String text,int a,int b,boolean all) {
        if(pkg==null || text.isEmpty() || text.length()>160000 ||
                a<0 || b<0 || a>text.length() || b>text.length())
            throw new IllegalArgumentException();
        this.pkg=pkg;
        this.field=field;
        this.uid=uid;
        this.pid=pid;
        this.text=text;
        start=all || a==b ? 0 : Math.min(a,b);
        end=all || a==b ? text.length() : Math.max(a,b);
        if(split(start) || split(end)) throw new IllegalArgumentException();
    }
    private boolean split(int p) {
        return p>0 && p<text.length() && Character.isSurrogatePair(text.charAt(p-1),text.charAt(p));
    }
    String selected() { return text.substring(start,end); }
    String replaced(String result) { return text.substring(0,start)+result+text.substring(end); }
    boolean matches(Draft now) {
        return now!=null && pkg.equals(now.pkg) && uid==now.uid && pid==now.pid
            && field==now.field && text.equals(now.text);
    }
}
