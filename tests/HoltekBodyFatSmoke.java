package tw.local.ailinksync;
public class HoltekBodyFatSmoke {
 public static void main(String[] args) {
  check(21.46054285714285,170,70,500,30,1);
  check(34.276413348571424,170,70,500,30,0);
  check(34.48553333333333,160,60,500,49,0);
  check(31.242533333333334,160,60,500,50,0);
  check(29.202632653061222,150,49,500,30,0);
  check(15.429887333333337,170,60,500,30,1);
  check(14.594065573770475,170,61,500,30,1);
  check(5,190,40,75,20,1);
  check(69.78112,100,200,1500,90,0);
  try { HoltekBodyFatCandidate.percentage(170,0,500,30,1); throw new AssertionError("zero weight"); } catch(IllegalArgumentException expected) {}
 }
 static void check(double expected,double h,double w,double z,int a,int s) {
  double actual=HoltekBodyFatCandidate.percentage(h,w,z,a,s);
  if(Math.abs(expected-actual)>1e-10)throw new AssertionError(actual+" != "+expected);
 }
}
