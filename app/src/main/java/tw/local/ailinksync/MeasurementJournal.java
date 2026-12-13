package tw.local.ailinksync;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** Private per-measurement files. Never stores partial sessions or candidate health records.
 * Atomic rename prevents readers from observing a partially written new record.
 */
final class MeasurementJournal {
    private static File directory(File root){return new File(root,"ble-journal-v1");}
    private static boolean committed(File file){
        return file.isFile()&&file.getName().matches("record-[0-9]{19}-[0-9a-f-]{36}[.]txt");
    }
    private static File[] records(File root)throws IOException{
        File dir=directory(root);
        if(!dir.exists())return new File[0];
        File[] list=dir.listFiles(MeasurementJournal::committed);
        if(list==null)throw new IOException("cannot list journal");
        Arrays.sort(list,Comparator.comparing(File::getName));
        return list;
    }
    static synchronized int count(File root)throws IOException{return records(root).length;}
    static synchronized String append(File root,Instant time,String source,String summary)throws IOException{
        if(time==null||time.toEpochMilli()<0||!("foreground".equals(source)||"background".equals(source)))
            throw new IllegalArgumentException("record metadata");
        if(summary==null||!summary.startsWith("SESSION ")||!summary.contains(" singleFrequencyReady=true")
            ||summary.indexOf('\n')>=0||summary.indexOf('\r')>=0||summary.length()>8192)
            throw new IllegalArgumentException("complete single-line measurement required");
        File dir=directory(root);
        if(!dir.isDirectory()&&!dir.mkdirs()&&!dir.isDirectory())throw new IOException("cannot create journal");
        String id=UUID.randomUUID().toString();
        String name=String.format(Locale.ROOT,"record-%019d-%s.txt",time.toEpochMilli(),id);
        Path pending=Files.createTempFile(dir.toPath(),"pending-",".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(pending.toFile())){
                String line=time+" "+summary+" recordId="+id+" source="+source+"\n";
                out.write(line.getBytes(StandardCharsets.UTF_8));out.getFD().sync();
            }
            Files.move(pending,new File(dir,name).toPath(),StandardCopyOption.ATOMIC_MOVE);
            return id;
        }finally{Files.deleteIfExists(pending);}
    }
    /** Latest committed records only, without modifying original or legacy logs. */
    static synchronized List<String> recent(File root,int limit)throws IOException{
        if(limit<1||limit>200)throw new IllegalArgumentException("limit");
        File[] list=records(root);
        List<String> result=new ArrayList<>();
        for(int i=list.length-1;i>=Math.max(0,list.length-limit);i--){
            if(list[i].length()>16384)throw new IOException("unexpected record size");
            String line=new String(Files.readAllBytes(list[i].toPath()),StandardCharsets.UTF_8).trim();
            result.add(line);
        }
        return result;
    }
    /** Keep historical exports readable; do not rewrite or delete the original log. */
    static synchronized void export(File root,OutputStream out)throws IOException{
        File legacy=new File(root,"ble-measurements.txt");
        if(legacy.isFile()){
            int last=-1;
            try(InputStream in=new FileInputStream(legacy)){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){if(n==0)continue;out.write(buf,0,n);last=buf[n-1]&255;}
            }
            if(last!=-1&&last!='\n')out.write('\n');
        }
        for(File record:records(root)){
            try(InputStream in=new FileInputStream(record)){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
        }
        out.flush();
    }
}
