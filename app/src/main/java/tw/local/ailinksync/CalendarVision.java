package tw.local.ailinksync;
import android.graphics.*;
import java.util.*;
import java.time.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
final class CalendarVision {
 static final class Item {final String text;final Rect box;Item(String t,Rect b){text=t.trim();box=new Rect(b);}}
 interface Result {void accept(List<Item> items);}
 private final TextRecognizer reader=TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
 void close(){reader.close();}
 void read(Bitmap bitmap,Result result,Runnable failure){reader.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(text->{List<Item> items=new ArrayList<>();for(Text.TextBlock block:text.getTextBlocks())for(Text.Line line:block.getLines()){if(line.getBoundingBox()!=null)items.add(new Item(line.getText(),line.getBoundingBox()));for(Text.Element e:line.getElements())if(e.getBoundingBox()!=null&&!e.getText().equals(line.getText()))items.add(new Item(e.getText(),e.getBoundingBox()));}result.accept(items);}).addOnFailureListener(e->failure.run()).addOnCompleteListener(t->bitmap.recycle());}
 static YearMonth month(String s){try{String n=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKC).replaceAll("\\s+","").replaceAll("[‐‑‒–—−年月./]","-");java.util.regex.Matcher m=java.util.regex.Pattern.compile("^(20\\d{2})-?(0[1-9]|1[0-2]|[1-9])-?$").matcher(n);return m.matches()?YearMonth.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))):null;}catch(Exception e){return null;}}
 static Item day(List<Item> items,Item header,Rect screen,int day){List<Item> matches=new ArrayList<>();for(Item i:items)if(i.text.equals(""+day)&&i.box.centerY()>header.box.bottom&&i.box.centerY()<screen.top+screen.height()*.49){if(matches.stream().noneMatch(j->Rect.intersects(j.box,i.box)))matches.add(i);}return matches.size()==1?matches.get(0):null;}
 static Item previous(List<Item> items,Item header,Rect screen){for(Item i:items)if(CalendarPlan.previous(i.text)&&i.box.right<header.box.left&&Math.abs(i.box.centerY()-header.box.centerY())<screen.width()*.08)return i;return null;}
 static List<Item> rows(List<Item> items,YearMonth month,int day,Rect screen){Map<String,Item> out=new LinkedHashMap<>();for(Item i:items){String d=CalendarPlan.row(i.text,month,day);if(d!=null&&i.box.centerY()>screen.top+screen.height()*.38)out.putIfAbsent(d,i);}return new ArrayList<>(out.values());}
 static Item weight(List<Item> items,Item row,Rect screen){List<Item> found=new ArrayList<>();for(Item i:items)if(i.text.matches("[0-9]+(?:\\.[0-9]+)?\\s*kg")&&i.box.centerX()<screen.left+screen.width()/3&&i.box.centerY()>row.box.bottom&&i.box.centerY()<row.box.bottom+screen.height()*.14){if(found.stream().noneMatch(j->Rect.intersects(j.box,i.box)))found.add(i);}return found.size()==1?found.get(0):null;}
}
