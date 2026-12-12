package tw.local.ailinksync;
import java.util.*;
final class DetailScan {
 private final Set<List<String>> seen=new HashSet<>();
 private final Map<String,String> values=new LinkedHashMap<>();
 private boolean repeated;
 void reset(){seen.clear();values.clear();repeated=false;}
 void accept(List<String> lines,Map<String,String> page){for(Map.Entry<String,String> e:page.entrySet())Parser.put(values,e.getKey(),e.getValue());repeated=!seen.add(new ArrayList<>(lines));}
 boolean repeated(){return repeated;}
 int pages(){return seen.size();}
 Map<String,String> values(){return Collections.unmodifiableMap(values);}
}
