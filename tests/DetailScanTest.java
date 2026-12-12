package tw.local.ailinksync;
import java.util.*;
public class DetailScanTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){DetailScan s=new DetailScan();s.accept(List.of("first"),Map.of("體重","72.0"));check(s.pages()==1);check(!s.repeated());s.accept(List.of("second"),Map.of("肌肉率","70.0"));check(s.pages()==2);check(s.values().size()==2);s.accept(List.of("first"),Map.of("體重","72.0"));check(s.repeated());check(s.pages()==2);try{s.accept(List.of("third"),Map.of("體重","90"));throw new AssertionError();}catch(IllegalArgumentException expected){}s.reset();check(s.pages()==0&&s.values().isEmpty()&&!s.repeated());System.out.println("8 checks passed");}
}
