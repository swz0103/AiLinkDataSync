package tw.local.ailinksync;
import java.io.*;
public final class ScaleImpedanceBenchmarkSmoke {
    static String row(String session,String subject,String paired,String freq){
        return session+","+subject+",0013,1234,5678,test,1,"+paired+",Z_MAG,"+freq+",true,1024,768,512,768,512,512,384,256,384,256\n";
    }
    static int run(String rows,StringWriter buffer)throws Exception{
        return ScaleImpedanceBenchmark.run(new BufferedReader(new StringReader(ScaleImpedanceBenchmark.HEADER+"\n"+rows)),new PrintWriter(buffer));
    }
    public static void main(String[] args)throws Exception{
        StringWriter b=new StringWriter();
        if(run(row("a","s","false","50000")+row("b","s","true","20000"),b)!=1||!b.toString().contains("Accepted=0 rejected=2"))
            throw new AssertionError("invalid pairing or frequency");
        b=new StringWriter();
        if(run(row("a","s","true","50000"),b)!=1||!b.toString().contains("body,1,0.000000,0.000000"))
            throw new AssertionError("one synthetic observation not enough");
        StringBuilder rows=new StringBuilder();
        for(int i=0;i<20;i++)rows.append(row("m"+i,"s"+(i%5),"true","50000"));
        if(run(rows.toString(),new StringWriter())!=0)throw new AssertionError("research coverage");
        b=new StringWriter();
        if(run(rows.toString().replace(",512,384,256,384,256\n",",612,384,256,384,256\n"),b)!=1||
            !b.toString().contains("Coverage=PASS diagnosticBand=FAIL"))
            throw new AssertionError("large error must not pass coverage gate");
        try{run(row("a","s","true","50000")+row("a","s","true","50000"),new StringWriter());throw new AssertionError("duplicate");}
        catch(IllegalArgumentException expected){}
        System.out.println("Scale impedance benchmark policy and arithmetic passed; synthetic fixtures only");
    }
}
