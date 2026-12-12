package tw.local.ailinksync;
import java.time.*;import java.util.*;
public class ExpandedImportTest {
 public static void main(String[] args){var before=ImportPlan.cutoff("2025-12-15 09:00");var now=Instant.parse("2025-12-15T14:00:00Z");var a=ImportPlan.plan("2025-11-02 07:15",Map.of("體重","72.0","體脂率","25.0","骨重","2.8","水分重量","40.0","基礎代謝率","1500"),before,now,true);if(a.size()!=6)throw new AssertionError();if(Math.abs(a.get(5).value-54.0)>1e-8)throw new AssertionError();if(a.stream().map(e->e.id).distinct().count()!=6)throw new AssertionError();System.out.println("3 expanded import checks passed");}
}
