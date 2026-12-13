package com.tj.offlinemaps;
/** Local scalar Kalman-style weighting and conservative stationary outlier rejection. */
public final class PositionFilter {
 public double lat,lon,variance; public long lastFix; public boolean valid; public String state="NO FIX";
 private double candidateLat,candidateLon; private int candidateCount; private long candidateTime;
 public static double distance(double a,double b,double c,double d){double p=Math.toRadians(c-a),q=Math.toRadians(d-b);double h=Math.sin(p/2)*Math.sin(p/2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(c))*Math.sin(q/2)*Math.sin(q/2);return 12742000*Math.asin(Math.sqrt(Math.min(1,Math.max(0,h))));}
 public boolean update(double la,double lo,double accuracy,long t,boolean still){
  if(!Double.isFinite(la)||!Double.isFinite(lo)||!Double.isFinite(accuracy)||accuracy<=0||accuracy>100||Math.abs(la)>85||Math.abs(lo)>180||t<=lastFix)return false;
  double r=Math.max(4,accuracy);r*=r;
  if(!valid){lat=la;lon=lo;variance=r;lastFix=t;valid=true;candidateCount=0;state=accuracy<=12?"GNSS":"WEAK GNSS";return true;}
  double dt=Math.min(120,(t-lastFix)/1000.0),jump=distance(lat,lon,la,lo);
  if(still&&accuracy>8&&jump<Math.max(25,accuracy*2.5)){lastFix=t;variance=Math.max(variance,r);state="STATIONARY HOLD";candidateCount=0;return true;}
  double predicted=variance+(still?0.2:16)*dt;
  if(jump>Math.max(18,3*Math.sqrt(predicted+r))){
   if(candidateCount==0||t-candidateTime>10000||distance(candidateLat,candidateLon,la,lo)>Math.max(12,accuracy*1.5)){candidateLat=la;candidateLon=lo;candidateCount=1;}else candidateCount++;
   candidateTime=t;state="OUTLIER / HOLD";if(candidateCount<3||accuracy>20)return false;
   lat=la;lon=lo;variance=r;lastFix=t;candidateCount=0;state="REACQUIRED";return true;
  }
  candidateCount=0;double gain=predicted/(predicted+r);if(still)gain=Math.min(.18,gain);
  lat+=gain*(la-lat);double delta=((lo-lon+540)%360)-180;lon=((lon+gain*delta+540)%360)-180;
  variance=Math.max(16,(1-gain)*predicted);if(accuracy>12)variance=Math.max(variance,r*.65);lastFix=t;state=accuracy<=12?"GNSS FILTERED":"WEAK GNSS FILTERED";return true;
 }
 public double uncertainty(long now){if(!valid)return Double.NaN;return Math.min(20000,Math.sqrt(variance)+Math.max(0,now-lastFix)/1000.0*3);}
}