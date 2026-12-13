package com.tj.offlinemaps;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.*;
import android.location.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import java.io.*;
import java.util.Locale;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.layer.overlay.Circle;
import org.mapsforge.map.layer.overlay.FixedPixelCircle;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;

public class MainActivity extends Activity implements LocationListener, SensorEventListener {
 private final PositionFilter filter=new PositionFilter();
 private final TripDistance trip=new TripDistance(); private TextView tripReadout,tripStatus; private Button tripButton;
 private MapView map; private Circle halo; private FixedPixelCircle dot;
 private Paint dotPaint,haloPaint; private TextView status,stats,mapState; private Button followButton,walkButton;
 private LocationManager lm; private SensorManager sm; private Sensor accel,mag,step;
 private boolean follow=true,active,firstCenter=true,importing,walking=false,providerEnabled=false;
 private double stride=.70,heading=Double.NaN,rawAccuracy=Double.NaN,cn0=0;
 private long motionTime,headingTime,lastSensor,lastStep; private float[] gravity,field;
 private int satellites,used,magAccuracy=0; private double movementEnergy=1,estimatedLat,estimatedLon,walked;
 private final Handler handler=new Handler(Looper.getMainLooper()); private final Locale locale=Locale.US;
 private final Runnable ticker=new Runnable(){public void run(){refresh();if(active)handler.postDelayed(this,1000);}};
 private GnssStatus.Callback gnss;
 private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 @Override public void onCreate(Bundle b){super.onCreate(b);AndroidGraphicFactory.createInstance(getApplication());
  getWindow().setStatusBarColor(0xfff4f7fb);getWindow().setNavigationBarColor(0xfff4f7fb);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
  lm=(LocationManager)getSystemService(LOCATION_SERVICE);sm=(SensorManager)getSystemService(SENSOR_SERVICE);accel=sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);mag=sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);step=sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);stride=getPreferences(0).getFloat("stride",.70f);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(10),dp(8),dp(10),dp(5));root.setBackgroundColor(0xfff4f7fb);setContentView(root);
  root.addView(label("TJ OFFLINE MAPS  /  V1.1",20,true));root.addView(label("Local maps • GNSS + anti-drift",13,false));
  LinearLayout row=new LinearLayout(this);root.addView(row);addButton(row,"Import map",()->pickMap());addButton(row,"Pakistan map",()->new AlertDialog.Builder(this).setTitle("Download once using a browser").setMessage("Choose pakistan.map from the Asia directory, then import from Downloads.").setPositiveButton("Open download site",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://ftp-stud.hs-esslingen.de/Mirrors/download.mapsforge.org/maps/v5/asia/")));}catch(Exception ex){toast("No browser available");}}).setNegativeButton("Close",null).show());
  mapState=label("No offline map imported",12,false);root.addView(mapState);status=label("Waiting for a GNSS fix",17,true);root.addView(status);
  tripReadout=label("",20,true);root.addView(tripReadout);tripStatus=label("",12,false);root.addView(tripStatus);
  LinearLayout tripRow=new LinearLayout(this);root.addView(tripRow);tripButton=addButton(tripRow,"Start distance",()->toggleTrip());addButton(tripRow,"Reset distance",()->{trip.reset();refresh();});
  map=new MapView(this);map.setClickable(true);map.setBuiltInZoomControls(true);map.getMapScaleBar().setVisible(true);root.addView(map,new LinearLayout.LayoutParams(-1,0,1));
  map.setCenter(new LatLong(26.2483,68.4096));map.setZoomLevel((byte)12);
  File local=new File(getFilesDir(),"offline.map");if(local.isFile())try{
   MapFile data=new MapFile(local);TileCache cache=AndroidUtil.createTileCache(this,"local-"+local.lastModified(),map.getModel().displayModel.getTileSize(),1f,map.getModel().frameBufferModel.getOverdrawFactor());
   TileRendererLayer layer=AndroidUtil.createTileRendererLayer(cache,map.getModel().mapViewPosition,data,MapsforgeThemes.MOTORIDER);map.getLayerManager().getLayers().add(layer);
   mapState.setText("OFFLINE MAP • © OpenStreetMap contributors");
  }catch(Exception e){mapState.setText("Map could not open. Import a valid Mapsforge .map.");}
  dotPaint=AndroidGraphicFactory.INSTANCE.createPaint();dotPaint.setStyle(Style.FILL);dotPaint.setColor(0xff2878e7);
  haloPaint=AndroidGraphicFactory.INSTANCE.createPaint();haloPaint.setStyle(Style.FILL);haloPaint.setColor(0x402878e7);
  LatLong initial=new LatLong(26.2483,68.4096);
  halo=new Circle(initial,0,haloPaint,null);dot=new FixedPixelCircle(initial,dp(7),dotPaint,null);halo.setVisible(false);dot.setVisible(false);map.getLayerManager().getLayers().add(halo);map.getLayerManager().getLayers().add(dot);
  stats=label("No location yet",13,false);root.addView(stats);LinearLayout controls=new LinearLayout(this);root.addView(controls);followButton=addButton(controls,"Follow: ON",()->{follow=!follow;followButton.setText(follow?"Follow: ON":"Follow: OFF");refresh();});addButton(controls,"Recenter",()->{follow=true;followButton.setText("Follow: ON");refresh();});addButton(controls,"Reset fix",()->{new AlertDialog.Builder(this).setMessage("Clear filter and wait for a fresh GNSS fix?").setPositiveButton("Reset",(d,w)->{trip.gap("Fix reset: distance held");filter.valid=false;filter.lastFix=0;walked=0;firstCenter=true;refresh();}).setNegativeButton("Cancel",null).show();});
  LinearLayout lower=new LinearLayout(this);root.addView(lower);walkButton=addButton(lower,"Walk estimate: OFF",()->toggleWalk());addButton(lower,"Settings / info",()->settings());
  root.addView(label("Amber = estimated / stale. A stable dot is not proof of accuracy.",11,false));refresh();
 }
 private void toggleTrip(){if(trip.running){trip.stop();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}else{trip.start();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(filter.valid&&providerEnabled&&SystemClock.elapsedRealtime()-filter.lastFix<=3000&&rawAccuracy<=25&&!filter.state.contains("OUTLIER"))trip.fix(filter.lat,filter.lon,rawAccuracy,filter.lastFix,false,false);}refresh();}
 private void refreshTrip(){if(tripReadout==null)return;trip.tick(SystemClock.elapsedRealtime());if(!trip.running)getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);double m=trip.total();tripReadout.setText(String.format(locale,"Distance: %.1f m  •  %.1f ft  •  %.3f km",m,m/.3048,m/1000));tripStatus.setText(trip.status+(trip.partial?" • partial / estimated":"")+(trip.estimatedMetres>0?String.format(locale," • %.1f m estimated",trip.estimatedMetres):"")+(trip.running&&!walking?" • GNSS only":""));tripButton.setText(trip.running?"Stop distance":"Start distance");}
 private TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xff26384a);t.setPadding(dp(4),dp(3),dp(4),dp(3));if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
 private Button addButton(LinearLayout r,String s,Runnable a){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(12);b.setText(s);b.setOnClickListener(v->a.run());r.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));return b;}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 private boolean permitted(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
 @Override protected void onResume(){super.onResume();active=true;motionTime=SystemClock.elapsedRealtime();if(accel!=null)sm.registerListener(this,accel,SensorManager.SENSOR_DELAY_GAME);if(mag!=null)sm.registerListener(this,mag,SensorManager.SENSOR_DELAY_UI);startGnss();registerStep();handler.removeCallbacks(ticker);handler.post(ticker);}
 @Override protected void onPause(){trip.stop();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);active=false;handler.removeCallbacks(ticker);sm.unregisterListener(this);stopGnss();walking=false;walked=0;estimatedLat=filter.lat;estimatedLon=filter.lon;if(walkButton!=null)walkButton.setText("Walk estimate: OFF");gravity=field=null;heading=Double.NaN;super.onPause();}
 private boolean asked;
 private void startGnss(){if(!permitted()){if(!asked){asked=true;requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},4);}return;}try{providerEnabled=lm.isProviderEnabled(LocationManager.GPS_PROVIDER);lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);if(Build.VERSION.SDK_INT>=24){gnss=new GnssStatus.Callback(){@Override public void onSatelliteStatusChanged(GnssStatus s){satellites=s.getSatelliteCount();used=0;double sum=0;for(int i=0;i<satellites;i++)if(s.usedInFix(i)){used++;sum+=s.getCn0DbHz(i);}cn0=used==0?0:sum/used;}};lm.registerGnssStatusCallback(gnss,handler);}}catch(Exception e){toast("GNSS unavailable: "+e.getClass().getSimpleName());}}
 private void stopGnss(){try{lm.removeUpdates(this);if(Build.VERSION.SDK_INT>=24&&gnss!=null)lm.unregisterGnssStatusCallback(gnss);}catch(Exception ignored){}gnss=null;}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==4&&active){stopGnss();startGnss();}if(r==5&&active)registerStep();refresh();}
 @Override public void onLocationChanged(Location l){long t=l.getElapsedRealtimeNanos()/1000000L;long now=SystemClock.elapsedRealtime();if(!l.hasAccuracy()||now-t>15000||t>now+1000||l.isFromMockProvider())return;rawAccuracy=l.getAccuracy();boolean still=accel!=null&&lastSensor>0&&now-lastSensor<1000&&now-motionTime>2500&&movementEnergy<.06&&(!l.hasSpeed()||l.getSpeed()<.7);if(filter.update(l.getLatitude(),l.getLongitude(),l.getAccuracy(),t,still)){estimatedLat=filter.lat;estimatedLon=filter.lon;walked=0;trip.fix(filter.lat,filter.lon,rawAccuracy,t,still||filter.state.equals("STATIONARY HOLD"),filter.state.equals("REACQUIRED"));}else trip.gap("Unreliable fix: distance held");refresh();}
 @Override public void onProviderEnabled(String p){providerEnabled=true;refresh();} @Override public void onProviderDisabled(String p){providerEnabled=false;trip.gap("GPS disabled: distance held");refresh();} @Override public void onStatusChanged(String p,int s,Bundle b){}
 private void registerStep(){if(step!=null&&(Build.VERSION.SDK_INT<29||checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED))try{sm.registerListener(this,step,SensorManager.SENSOR_DELAY_NORMAL);}catch(Exception ignored){}}
 private void toggleWalk(){if(walking){walking=false;walked=0;estimatedLat=filter.lat;estimatedLon=filter.lon;walkButton.setText("Walk estimate: OFF");refresh();return;}if(step==null||mag==null||accel==null){toast("Step detector or compass unavailable; no offline walking estimate.");return;}if(Build.VERSION.SDK_INT>=29&&checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION},5);toast("Allow activity recognition, then enable walking estimate again.");return;}new AlertDialog.Builder(this).setTitle("Experimental walking estimate").setMessage("Only after a recent fix, for up to 60 seconds of signal loss. Uses calibrated step length and compass; not exact. Hold phone flat, top pointing forward. Disable in vehicles or indoors near metal.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{walking=true;walkButton.setText("Walk estimate: ON");}).show();}
 private void settings(){EditText e=new EditText(this);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setText(String.valueOf(stride));new AlertDialog.Builder(this).setTitle("Walking stride (metres)").setMessage("Only for optional offline walking estimate. Map itself is fully offline. GNSS requires satellite reception. Location is not uploaded. No road snapping, routing or Wi-Fi fingerprinting in V1.").setView(e).setNegativeButton("Close",null).setPositiveButton("Save",(d,w)->{try{double n=Double.parseDouble(e.getText().toString());if(n<.2||n>1.5||!Double.isFinite(n))throw new Exception();stride=n;getPreferences(0).edit().putFloat("stride",(float)n).apply();}catch(Exception ex){toast("Enter 0.2 to 1.5 m");}}).show();}
 private float[] smooth(float[] old,float[] v){if(old==null)return v.clone();for(int i=0;i<3;i++)old[i]=old[i]*.9f+v[i]*.1f;return old;}
 @Override public void onSensorChanged(SensorEvent e){long now=SystemClock.elapsedRealtime();int type=e.sensor.getType();if(type==Sensor.TYPE_ACCELEROMETER){lastSensor=now;gravity=smooth(gravity,e.values);double diff=0;for(int i=0;i<3;i++){double a=e.values[i]-gravity[i];diff+=a*a;}movementEnergy=.92*movementEnergy+.08*diff;if(movementEnergy>.06)motionTime=now;}else if(type==Sensor.TYPE_MAGNETIC_FIELD){field=smooth(field,e.values);magAccuracy=e.accuracy;}else if(type==Sensor.TYPE_STEP_DETECTOR){motionTime=now;if(walking&&filter.valid&&now-filter.lastFix>3000&&now-filter.lastFix<=60000&&now-headingTime<1500&&magAccuracy>=2&&Double.isFinite(heading)&&now-lastStep>200){lastStep=now;estimatedLat+=stride*Math.cos(heading)/111195;estimatedLon+=stride*Math.sin(heading)/(111195*Math.max(.1,Math.cos(Math.toRadians(estimatedLat))));walked+=stride;trip.step(stride);refresh();}return;}if(gravity!=null&&field!=null){float[] r=new float[9],o=new float[3];if(SensorManager.getRotationMatrix(r,null,gravity,field)){SensorManager.getOrientation(r,o);if(Math.abs(o[1])<.55&&Math.abs(o[2])<.55){heading=o[0];if(filter.valid)heading+=Math.toRadians(new GeomagneticField((float)filter.lat,(float)filter.lon,0,System.currentTimeMillis()).getDeclination());headingTime=now;}else heading=Double.NaN;}}}
 @Override public void onAccuracyChanged(Sensor s,int a){if(s.getType()==Sensor.TYPE_MAGNETIC_FIELD)magAccuracy=a;}
 private void refresh(){if(dot==null||stats==null)return;refreshTrip();long now=SystemClock.elapsedRealtime();if(!filter.valid){dot.setVisible(false);halo.setVisible(false);dot.requestRedraw();halo.requestRedraw();status.setText(permitted()?"NO FIX • map browsing available":"Grant precise location to track");stats.setText("Satellites: "+used+" / "+satellites+" used • No position");return;}
  long age=Math.max(0,now-filter.lastFix);boolean estimated=walked>0&&age>3000;boolean stale=age>3000||!providerEnabled;boolean weak=rawAccuracy>12||filter.state.contains("HOLD")||filter.state.contains("OUTLIER");double lat=estimated?estimatedLat:filter.lat,lon=estimated?estimatedLon:filter.lon;double radius=filter.uncertainty(now)+walked*.6;
  String s=estimated?(age>60000?"LAST WALK ESTIMATE • STALE":"WALK ESTIMATE • UNVERIFIED"):stale?"LAST KNOWN • NO FRESH GNSS":filter.state;status.setText(s);status.setTextColor(stale||weak?0xffa55c04:0xff1768c8);
  LatLong point=new LatLong(lat,lon);dotPaint.setColor(stale||weak?0xffd48a24:0xff2878e7);haloPaint.setColor(stale||weak?0x40d48a24:0x402878e7);dot.setLatLong(point);halo.setLatLong(point);halo.setRadius((float)Math.min(20000,radius));dot.setVisible(true);halo.setVisible(true);dot.requestRedraw();halo.requestRedraw();
  if(follow){map.setCenter(point);if(firstCenter){map.setZoomLevel((byte)17);firstCenter=false;}}
  stats.setText(String.format(locale,"%.6f, %.6f  •  Fix age %.0fs\nRaw accuracy ±%.0fm | Uncertainty indicator ~%.0fm\nSatellites %d/%d used • Mean C/N₀ %.0f dB-Hz",lat,lon,age/1000.0,rawAccuracy,radius,used,satellites,cn0));
 }
 private void pickMap(){if(importing)return;if(trip.running){toast("Stop distance before importing a map.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,8);}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=8||c!=RESULT_OK||d==null||d.getData()==null)return;Uri u=d.getData();importing=true;mapState.setText("Importing offline map…");new Thread(()->{File tmp=new File(getFilesDir(),"import.tmp"),dest=new File(getFilesDir(),"offline.map");try(InputStream in=getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Cannot read file");byte[] b=new byte[131072];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}catch(Exception ex){tmp.delete();runOnUiThread(()->{importing=false;mapState.setText("Import failed: "+ex.getMessage());});return;}try{MapFile check=new MapFile(tmp);check.close();if(!tmp.renameTo(dest))throw new IOException("Cannot replace map file");runOnUiThread(()->{importing=false;if(!isFinishing()&&!isDestroyed())recreate();});}catch(Exception ex){tmp.delete();runOnUiThread(()->{importing=false;mapState.setText("Invalid map or insufficient storage");});}}).start();}
 @Override protected void onDestroy(){handler.removeCallbacks(ticker);if(map!=null)map.destroyAll();super.onDestroy();}
}
