import com.tj.offlinemaps.TripDistance;
public class TripDistanceTest {
 static void near(double n,double want){if(Math.abs(n-want)>.1)throw new AssertionError(n+" != "+want);}
 public static void main(String[] args){
  TripDistance d=new TripDistance();d.start();
  d.fix(0,0,3,1000,false,false);
  d.fix(0,0.00001,3,2000,true,false);near(d.total(),0);
  d.fix(0,0.0001,3,3000,false,false);near(d.total(),10.01);
  d.fix(0,0.00001,3,4000,false,false);near(d.total(),20.02);
  d.fix(0,0.03,50,5000,false,false);near(d.total(),20.02);
  d.step(.7);near(d.total(),20.72);
  d.fix(0,0.03,4,6000,false,true);near(d.total(),20.72);
  d.tick(12000);d.fix(0,0.04,4,13000,false,false);near(d.total(),20.72);
  if(!d.partial)throw new AssertionError("Missing partial flag");
  d.stop();d.step(.7);near(d.total(),20.72);
  d.reset();near(d.total(),0);
  System.out.println("PASS stationary, forward and return path, poor GPS, estimated step, reacquisition, gap, stop/reset");
 }
}