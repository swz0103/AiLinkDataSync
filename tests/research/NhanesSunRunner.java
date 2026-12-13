package tw.local.ailinksync;
import java.io.*;
import java.util.Locale;
/** Evaluate the actual Java candidate on public research rows only. */
public final class NhanesSunRunner {
 public static void main(String[] args)throws Exception{
  try(BufferedReader in=new BufferedReader(new InputStreamReader(System.in))){
   String line;
   while((line=in.readLine())!=null){
    String[] f=line.split(",",-1);
    if(f.length!=5)throw new IllegalArgumentException("research row");
    var p=new PublishedBiaModels.Input(Double.parseDouble(f[0]),Double.parseDouble(f[1]),Integer.parseInt(f[2]),
      PublishedBiaModels.Sex.valueOf(f[3]),PublishedBiaModels.Geometry.SUPINE_HAND_TO_FOOT,Double.parseDouble(f[4]),Double.NaN);
    try{
     var c=PublishedBiaModels.sun2003(p);
     System.out.printf(Locale.ROOT,"%.12f,%.12f,%.12f%n",c.fatFreeKg(),c.fatKg(),c.fatPercent());
    }catch(IllegalArgumentException ex){System.out.println("NaN,NaN,NaN");}
   }
  }
 }
}
