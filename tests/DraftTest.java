package local.selectpgp;

public class DraftTest {
    public static void main(String[] args) {
        String s="前🔑文\n后";
        Draft part=new Draft("chat",42,1,2,s,4,1,false);
        assert part.selected().equals("🔑文");
        assert part.replaced("PGP").equals("前PGP\n后");
        Draft full=new Draft("chat",42,1,2,s,3,3,false);
        assert full.selected().equals(s);
        assert part.matches(full);
        assert new Draft("chat",42,1,2,s,1,3,true).selected().equals(s);
        assert !part.matches(new Draft("chat",42,1,2,s+"!",0,0,false));
        assert !part.matches(new Draft("other",42,1,2,s,0,0,false));
        assert !part.matches(new Draft("chat",43,1,2,s,0,0,false));
        assert !part.matches(new Draft("chat",42,2,2,s,0,0,false));
        assert !part.matches(new Draft("chat",42,1,3,s,0,0,false));
        for(int start:new int[]{-1,2,99}) {
            try { new Draft("chat",42,1,2,s,start,4,false); throw new AssertionError(); }
            catch(IllegalArgumentException expected) {}
        }
        System.out.println("Draft tests passed");
    }
}
