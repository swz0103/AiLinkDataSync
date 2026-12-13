package tw.local.ailinksync;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExpandedImportTest {
    public static void main(String[] args) {
        var before = ImportPlan.cutoff("2025-12-15 09:00");
        var now = Instant.parse("2025-12-15T14:00:00Z");
        var date = "2025-11-02 07:15";
        var measurements = Map.of("體重", "72.0", "體脂率", "25.0", "骨重", "2.8",
                "水分重量", "40.0", "基礎代謝率", "1500");

        var measuredOnly = ImportPlan.plan(date, measurements, before, now, true);
        check(measuredOnly, List.of("weight", "fat", "bone", "water", "bmr"));

        var withLean = new HashMap<>(measurements);
        withLean.put("去脂體重", "53.2");
        var explicitlyMeasured = ImportPlan.plan(date, withLean, before, now, true);
        check(explicitlyMeasured, List.of("weight", "fat", "bone", "water", "bmr", "lean"));
        var lean = explicitlyMeasured.stream().filter(e -> e.kind.equals("lean")).findFirst().orElseThrow();
        if (Math.abs(lean.value - 53.2) > 1e-8) {
            throw new AssertionError("Lean mass must equal the supplied measurement: " + lean.value);
        }

        check(ImportPlan.plan(date, withLean, before, now, false), List.of("weight", "fat"));
        System.out.println("Expanded import checks passed (missing, explicit, and disabled lean)");
    }

    private static void check(List<ImportPlan.Entry> entries, List<String> expectedKinds) {
        var kinds = entries.stream().map(e -> e.kind).sorted().toList();
        if (!kinds.equals(expectedKinds.stream().sorted().toList())) {
            throw new AssertionError("Expected " + expectedKinds + ", got " + kinds);
        }
        if (entries.stream().map(e -> e.id).distinct().count() != expectedKinds.size()) {
            throw new AssertionError("Record identifiers are not unique");
        }
    }
}
