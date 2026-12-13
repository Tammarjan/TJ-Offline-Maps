package com.tj.offlinemaps;

/** Conservative horizontal trip odometer. Never bridges unreliable gaps or counts map corrections. */
public final class TripDistance {
 public boolean running, started, partial;
 public double gnssMetres, estimatedMetres;
 public String status="Ready";
 private boolean anchor;
 private double lat,lon,accuracy;
 private long lastFix;
 public void start(){running=started=true;partial=false;gnssMetres=estimatedMetres=0;anchor=false;lastFix=0;status="Waiting for reliable fix";}
 public void stop(){if(!running)return;running=false;anchor=false;status="Stopped";}
 public void reset(){running=started=partial=false;gnssMetres=estimatedMetres=0;anchor=false;lastFix=0;status="Ready";}
 public double total(){return gnssMetres+estimatedMetres;}
 public void gap(String why){if(!running)return;if(anchor||total()>0)partial=true;anchor=false;lastFix=0;status=why;}
 public void fix(double la,double lo,double acc,long t,boolean still,boolean reacquired){
  if(!running)return;
  if(!Double.isFinite(la)||!Double.isFinite(lo)||!Double.isFinite(acc)||acc<=0||acc>25){gap("Weak GPS: distance held");return;}
  if(reacquired||(lastFix>0&&t-lastFix>4000)){gap("Signal restored: new reference");}
  if(lastFix>0&&t<=lastFix)return;
  lastFix=t;
  if(!anchor||still||reacquired){lat=la;lon=lo;accuracy=acc;anchor=true;status=still?"Stationary: distance held":"Recording";return;}
  double d=PositionFilter.distance(lat,lon,la,lo);
  double threshold=Math.max(2.5,.65*Math.hypot(accuracy,acc));
  if(d>=threshold){gnssMetres+=d;lat=la;lon=lo;accuracy=acc;}
  status="Recording";
 }
 public void step(double metres){if(!running||!Double.isFinite(metres)||metres<=0||metres>1.5)return;gap("Offline walking estimate");estimatedMetres+=metres;partial=true;status="Offline walking estimate";}
 public void tick(long now){if(running&&lastFix>0&&now-lastFix>4000)gap("GPS unavailable: distance held");}
}
