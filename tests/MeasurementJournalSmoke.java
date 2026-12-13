package tw.local.ailinksync;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
public class MeasurementJournalSmoke {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("journal-test").toFile();
        String s="SESSION kg=70.0 singleFrequencyReady=true";
        try{
            if(MeasurementJournal.count(root)!=0)throw new AssertionError("initial");
            Files.write(new File(root,"ble-measurements.txt").toPath(),"legacy".getBytes(StandardCharsets.UTF_8));
            Instant t=Instant.parse("2025-01-01T00:00:00Z");
            String first=MeasurementJournal.append(root,t,"foreground",s);
            String second=MeasurementJournal.append(root,t.plusSeconds(1),"background",s);
            if(first.equals(second)||MeasurementJournal.count(root)!=2)throw new AssertionError("distinct sessions");
            Files.write(new File(new File(root,"ble-journal-v1"),"pending-crash.tmp").toPath(),"partial".getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            MeasurementJournal.export(root,out);
            String export=out.toString("UTF-8");
            if(!export.startsWith("legacy\n")||export.contains("partial")||!export.contains("recordId="+first+" source=foreground")||
               !export.contains("recordId="+second+" source=background")||export.indexOf(first)>=export.indexOf(second))
                throw new AssertionError("export order/compatibility");
            for(String invalid:new String[]{"SESSION singleFrequencyReady=false",s+"\nextra","not a session"}){
                try{MeasurementJournal.append(root,t,"background",invalid);throw new AssertionError("accepted invalid");}
                catch(IllegalArgumentException expected){}
            }
            if(MeasurementJournal.count(root)!=2)throw new AssertionError("invalid or pending counted");
            System.out.println("Atomic measurement journal checks passed");
        }finally{
            try(var files=Files.walk(root.toPath())){
                for(Path p:files.sorted(java.util.Comparator.reverseOrder()).toArray(Path[]::new))Files.deleteIfExists(p);
            }
        }
    }
}
