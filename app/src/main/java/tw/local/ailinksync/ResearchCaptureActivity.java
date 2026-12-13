package tw.local.ailinksync;

import android.app.*;
import android.content.*;
import android.os.*;
import android.net.Uri;
import android.widget.*;
import android.view.View;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public class ResearchCaptureActivity extends Activity {
    private static final int PICK=81,EXPORT=82;
    private static final long MAX_ATTACHMENT=20L*1024*1024;
    private final ArrayList<ResearchCapture> records=new ArrayList<>();
    private Spinner selection,relation;
    private EditText subject,firmware,referenceTime,note;
    private TextView detail,attachment,status;
    private Uri reportUri;
    private String reportType,reportName;
    private String pendingId;
    private boolean exporting;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(LinearLayout l,String s){TextView v=new TextView(this);v.setText(s);v.setPadding(0,dp(8),0,dp(8));l.addView(v);return v;}
    private EditText edit(LinearLayout l,String hint){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);l.addView(e);return e;}
    private void button(LinearLayout l,String title,Runnable run){Button b=new Button(this);b.setText(title);b.setAllCaps(false);l.addView(b);b.setOnClickListener(v->run.run());}
    public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);
        l.setOrientation(1);l.setPadding(dp(20),dp(24),dp(20),dp(24));scroll.addView(l);setContentView(scroll);
        TextView title=text(l,"人體成分｜實機驗證");title.setTextSize(24);
        text(l,"先用藍牙診斷取得完整 ADC，再切換官方 AiLink 量測並儲存報告。兩次獨立量測請選「連續重測」，不要標記為同一次。資料只在本機，匯出後由你自行分享。");
        button(l,"1. 開啟藍牙診斷取得原始量測",()->startActivity(new Intent(this,BleDiagnosticActivity.class)));
        button(l,"重新整理已保存量測",()->reload(null));
        selection=new Spinner(this);l.addView(selection);
        detail=text(l,"尚未選取量測");
        selection.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){showDetail();}
            public void onNothingSelected(AdapterView<?> p){showDetail();}
        });
        text(l,"2. 加入原廠參考報告（PDF 或圖片）");
        button(l,"開啟官方 AiLink",()->{
            Intent i=getPackageManager().getLaunchIntentForPackage("com.pingwang.elink");
            if(i!=null)startActivity(i);else status.setText("找不到官方 AiLink");
        });
        button(l,"選擇 AiLink 報告 PDF／圖片",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/*"});
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i,PICK);
        });
        attachment=text(l,"尚未選擇報告");
        text(l,"3. 記錄對照條件");
        relation=new Spinner(this);
        relation.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"連續重測（不同次量測）","同一次量測（已確認）","未知／無參考報告"}));
        l.addView(relation);
        subject=edit(l,"匿名受測者代號");subject.setText("P01");
        firmware=edit(l,"韌體版本（可留空）");
        referenceTime=edit(l,"參考報告日期時間（可留空）");
        note=edit(l,"其他條件或備註（可留空）");
        button(l,"4. 匯出驗證 ZIP",()->beginExport());
        status=text(l,"不會寫入 Health Connect，也不會自動上傳。");
        String selected=b==null?null:b.getString("selected");
        if(b!=null){
            relation.setSelection(b.getInt("relation",0));
            subject.setText(b.getString("subject","P01"));firmware.setText(b.getString("firmware",""));
            referenceTime.setText(b.getString("referenceTime",""));note.setText(b.getString("note",""));
            String uri=b.getString("uri");if(uri!=null)reportUri=Uri.parse(uri);
            reportType=b.getString("type");reportName=b.getString("name");pendingId=b.getString("pending");
            attachment.setText(reportUri==null?"尚未選擇報告":"已選擇："+reportName);
        }
        reload(selected);
    }
    private ResearchCapture selected(){
        int i=selection.getSelectedItemPosition();return i>=0&&i<records.size()?records.get(i):null;
    }
    private void reload(String preferred){
        ResearchCapture previous=selected();if(preferred==null&&previous!=null)preferred=previous.id;
        records.clear();
        try{for(String line:MeasurementJournal.recent(getFilesDir(),100)){
            try{records.add(new ResearchCapture(line));}catch(RuntimeException ignored){}
        }}catch(IOException e){status.setText("讀取量測失敗");}
        List<String> labels=new ArrayList<>();int index=0;
        for(int i=0;i<records.size();i++){labels.add(records.get(i).label());if(records.get(i).id.equals(preferred))index=i;}
        selection.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
        if(!labels.isEmpty())selection.setSelection(index);
        showDetail();
    }
    protected void onResume(){super.onResume();if(selection!=null)reload(null);}
    private void showDetail(){
        ResearchCapture x=selected();
        detail.setText(x==null?"沒有完整量測；請先進行藍牙診斷。":
          "ADC（全身、左手、左腳、右手、右腳）\n"+Arrays.toString(x.adc)+"\nCID="+x.cid+"  VID="+x.vid+"  PID="+x.pid+"  ID="+x.algorithm+"\n原始阻抗編碼；頻率、R／|Z| 尚未證實。");
    }
    private void beginExport(){
        ResearchCapture x=selected();
        if(x==null||exporting)return;
        if(subject.getText().toString().trim().isEmpty()){status.setText("請輸入匿名代號");return;}
        if(relation.getSelectedItemPosition()==1&&reportUri==null){status.setText("同一次量測必須附參考報告");return;}
        pendingId=x.id;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/zip");i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE,"ailink-validation-"+x.id.substring(0,8)+".zip");startActivityForResult(i,EXPORT);
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);ResearchCapture x=selected();if(x!=null)b.putString("selected",x.id);
        b.putInt("relation",relation.getSelectedItemPosition());b.putString("subject",subject.getText().toString());
        b.putString("firmware",firmware.getText().toString());b.putString("referenceTime",referenceTime.getText().toString());b.putString("note",note.getText().toString());
        if(reportUri!=null)b.putString("uri",reportUri.toString());b.putString("type",reportType);b.putString("name",reportName);b.putString("pending",pendingId);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==PICK){
            Uri uri=data.getData();String type=getContentResolver().getType(uri);
            if(type==null||!(type.equals("application/pdf")||type.startsWith("image/"))){status.setText("僅接受 PDF 或圖片");return;}
            reportUri=uri;reportType=type;reportName=type.equals("application/pdf")?"report.pdf":"report.image";
            attachment.setText("已選擇："+reportName+"（"+type+"）");return;
        }
        if(request!=EXPORT||exporting)return;
        ResearchCapture found=null;for(ResearchCapture x:records)if(x.id.equals(pendingId))found=x;
        if(found==null){status.setText("量測選取失效，請重新匯出");return;}
        final ResearchCapture x=found;final Uri target=data.getData(),report=reportUri;
        final String type=reportType,name=reportName;
        final String pairing=new String[]{"REPEAT_MEASUREMENT","SAME_SESSION_USER_CONFIRMED","UNKNOWN"}[relation.getSelectedItemPosition()];
        final String who=subject.getText().toString().trim(),fw=firmware.getText().toString().trim(),rt=referenceTime.getText().toString().trim(),notes=note.getText().toString().trim();
        exporting=true;status.setText("正在建立驗證資料...");
        new Thread(()->{
            File temp=null;
            try{
                JSONObject meta=new JSONObject();
                meta.put("schema","ailink-research-pair-v1");meta.put("recordId",x.id);meta.put("capturedAt",x.time.toString());
                meta.put("subject",who);meta.put("source",x.source);meta.put("weightKg",x.kg);meta.put("algorithmId",x.algorithm);
                meta.put("cid",x.cid);meta.put("vid",x.vid);meta.put("pid",x.pid);meta.put("firmwareUserEntered",fw);
                JSONArray adc=new JSONArray();for(long v:x.adc)adc.put(v);
                meta.put("adcOrder",new JSONArray(Arrays.asList("body","leftArm","leftLeg","rightArm","rightLeg")));meta.put("adc",adc);
                meta.put("frequencyHz",JSONObject.NULL);meta.put("physicalQuantity","UNVERIFIED");meta.put("pathVerified",false);
                meta.put("referenceRelation",pairing);meta.put("referenceTimeUserEntered",rt);meta.put("notes",notes);
                meta.put("referenceType",report==null?JSONObject.NULL:type);meta.put("referenceFile",report==null?JSONObject.NULL:name);
                meta.put("validationStatus","EXPLORATORY_NOT_PHYSICAL_CALIBRATION");
                temp=File.createTempFile("research-pair-",".zip",getCacheDir());
                try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(temp))){
                    add(zip,"measurement.json",meta.toString(2));add(zip,"raw-session.txt",x.original+"\n");
                    if(report!=null){
                        zip.putNextEntry(new ZipEntry(name));
                        try(InputStream in=getContentResolver().openInputStream(report)){
                            if(in==null)throw new IOException("report unavailable");copy(in,zip,MAX_ATTACHMENT);
                        }
                        zip.closeEntry();
                    }
                }
                try(InputStream in=new FileInputStream(temp);OutputStream out=getContentResolver().openOutputStream(target,"wt")){
                    if(out==null)throw new IOException("destination unavailable");copy(in,out,MAX_ATTACHMENT+1024*1024);
                }
                runOnUiThread(()->{exporting=false;status.setText("驗證 ZIP 已匯出。可自行上傳給研究分析。");});
            }catch(Exception e){runOnUiThread(()->{exporting=false;status.setText("匯出失敗："+e.getClass().getSimpleName()+"；請確認報告小於 20 MB 且檔案可讀。");});}
            finally{if(temp!=null)temp.delete();}
        },"research-export").start();
    }
    private static void add(ZipOutputStream zip,String name,String text)throws IOException{
        zip.putNextEntry(new ZipEntry(name));zip.write(text.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
    }
    private static void copy(InputStream in,OutputStream out,long max)throws IOException{
        byte[] buf=new byte[8192];long total=0;int n;
        while((n=in.read(buf))!=-1){total+=n;if(total>max)throw new IOException("size limit");out.write(buf,0,n);}
    }
}
