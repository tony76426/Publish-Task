package tw.vera.nexus;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import org.json.*;
import java.util.*;

public final class ReminderReceiver extends BroadcastReceiver {
 static final String PREFS="vera_reminders", DAILY="tw.vera.nexus.DAILY", TEST="tw.vera.nexus.TEST", RETRY="tw.vera.nexus.RETRY", TIMEOUT="tw.vera.nexus.TIMEOUT", DECLINE="tw.vera.nexus.DECLINE", TASK="tw.vera.nexus.TASK", OPEN="tw.vera.nexus.OPEN_REMINDER";
 static final int ID=801;
 static volatile boolean inCall=false;
 static final long RING_MS=45000L;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
 static String channelId(Context c){return "vera_calls_v2_"+prefs(c).getString("tone","ring");}
 static void channel(Context c){NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null)return;
  String tone=prefs(c).getString("tone","ring");NotificationChannel ch=new NotificationChannel(channelId(c),"VERA 主動聯繫 · "+("silent".equals(tone)?"僅震動":"soft".equals(tone)?"通知音":"來電鈴聲"),NotificationManager.IMPORTANCE_HIGH);
  ch.setDescription("使用者設定的 AI 語音聯繫提醒");ch.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);ch.enableVibration(true);long[] pattern=new long[75];pattern[0]=0;for(int n=1;n<pattern.length;n++)pattern[n]=n%2==1?700:500;ch.setVibrationPattern(pattern);
  ch.setSound("silent".equals(tone)?null:RingtoneManager.getDefaultUri("soft".equals(tone)?RingtoneManager.TYPE_NOTIFICATION:RingtoneManager.TYPE_RINGTONE),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());nm.createNotificationChannel(ch);
 }
 static boolean notifyAllowed(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null||!n.areNotificationsEnabled())return false;if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;NotificationChannel ch=n.getNotificationChannel(channelId(c));return ch==null||ch.getImportance()!=NotificationManager.IMPORTANCE_NONE;}
 static boolean fullAllowed(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);return n!=null&&(Build.VERSION.SDK_INT<34||n.canUseFullScreenIntent());}
 static boolean exactAllowed(Context c){AlarmManager a=c.getSystemService(AlarmManager.class);return a!=null&&(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms());}
 static int code(String a){return DAILY.equals(a)?801:TEST.equals(a)?802:RETRY.equals(a)?803:TIMEOUT.equals(a)?804:DECLINE.equals(a)?805:806;}
 static PendingIntent alarmIntent(Context c,String a){return PendingIntent.getBroadcast(c,code(a),new Intent(c,ReminderReceiver.class).setAction(a),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static boolean schedule(Context c,String a,long when){AlarmManager am=c.getSystemService(AlarmManager.class);if(am==null)return false;PendingIntent p=alarmIntent(c,a);try{if(exactAllowed(c))am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);return true;}catch(RuntimeException e){try{am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);return true;}catch(RuntimeException ignored){return false;}}}
 static boolean schedule(Context c,boolean test,long when){
  boolean ok=schedule(c,test?TEST:DAILY,when);
  if(test)prefs(c).edit().putLong("testDue",ok?when:0L).apply();
  return ok;
 }
 static void cancel(Context c,String a){AlarmManager am=c.getSystemService(AlarmManager.class);if(am!=null)am.cancel(alarmIntent(c,a));}
 static boolean inWindow(int m,int from,int to){return from==to|| (from<to?m>=from&&m<to:m>=from||m<to);}
 static int minuteAt(long at){Calendar x=Calendar.getInstance();x.setTimeInMillis(at);return x.get(Calendar.HOUR_OF_DAY)*60+x.get(Calendar.MINUTE);}
 static boolean allowedTime(Context c,long at){SharedPreferences p=prefs(c);int m=minuteAt(at);return inWindow(m,p.getInt("from",0),p.getInt("to",0))&&(!p.getBoolean("quiet",false)||!inWindow(m,p.getInt("quietFrom",1320),p.getInt("quietTo",420)));}
 static long next(Context c,long after){SharedPreferences p=prefs(c);int first=p.getInt("hour",9)*60+p.getInt("minute",0);int interval=p.getInt("interval",0);Calendar midnight=Calendar.getInstance();midnight.setTimeInMillis(after);midnight.set(Calendar.HOUR_OF_DAY,0);midnight.set(Calendar.MINUTE,0);midnight.set(Calendar.SECOND,0);midnight.set(Calendar.MILLISECOND,0);long best=Long.MAX_VALUE;for(int d=0;d<8;d++){Calendar day=(Calendar)midnight.clone();day.add(Calendar.DAY_OF_YEAR,d);ArrayList<Integer> times=new ArrayList<>();if(interval==-1){try{JSONArray a=new JSONArray(p.getString("customTimes","[]"));for(int i=0;i<a.length();i++)times.add(a.getInt(i));}catch(Exception ignored){}}else for(int m=first;m<1440;m+=interval>0?interval*60:1440)times.add(m);for(int m:times){Calendar x=(Calendar)day.clone();x.set(Calendar.HOUR_OF_DAY,m/60);x.set(Calendar.MINUTE,m%60);long at=x.getTimeInMillis();if(at>after&&allowedTime(c,at))best=Math.min(best,at);}}return best==Long.MAX_VALUE?0:best;}
 static boolean reschedule(Context c){SharedPreferences p=prefs(c);cancel(c,DAILY);if(!p.getBoolean("enabled",false))return false;long when=next(c,System.currentTimeMillis());p.edit().putLong("next",when).commit();return when>0&&schedule(c,DAILY,when);}
 static boolean configure(Context c,int hour,int minute){if(hour<0||hour>23||minute<0||minute>59)return false;channel(c);prefs(c).edit().putBoolean("enabled",true).putInt("hour",hour).putInt("minute",minute).commit();boolean ok=reschedule(c);if(!ok)cancelDaily(c);return ok;}
 static boolean configureOptions(Context c,String raw){try{JSONObject j=new JSONObject(raw);int interval=j.optInt("interval",0),from=j.optInt("from",0),to=j.optInt("to",0),qf=j.optInt("quietFrom",1320),qt=j.optInt("quietTo",420);if((interval!=-1&&interval!=0&&interval!=6&&interval!=8)||from<0||from>1439||to<0||to>1439||qf<0||qf>1439||qt<0||qt>1439)return false;JSONArray times=j.optJSONArray("customTimes");if(interval==-1&&(times==null||times.length()<1||times.length()>8))return false;if(times!=null)for(int i=0;i<times.length();i++){int m=times.getInt(i);if(m<0||m>1439)return false;}String tone=j.optString("tone","ring");if(!Arrays.asList("ring","soft","silent").contains(tone))return false;prefs(c).edit().putInt("interval",interval).putString("customTimes",times==null?"[]":times.toString()).putInt("from",from).putInt("to",to).putBoolean("quiet",j.optBoolean("quiet",false)).putInt("quietFrom",qf).putInt("quietTo",qt).putBoolean("retry",j.optBoolean("retry",false)).putBoolean("fullscreen",j.optBoolean("fullscreen",false)).putString("tone",tone).commit();channel(c);if(prefs(c).getBoolean("enabled",false)&&!reschedule(c)){cancelDaily(c);return false;}return true;}catch(Exception e){return false;}}
 static void cancelDaily(Context c){prefs(c).edit().putBoolean("enabled",false).remove("next").commit();cancel(c,DAILY);cancel(c,RETRY);}
 static synchronized void cancelAll(Context c){cancelDaily(c);for(String a:new String[]{TEST,RETRY,TIMEOUT,TASK})cancel(c,a);prefs(c).edit().remove("active").remove("activeEvent").remove("taskQueue").remove("retryKind").remove("retryAt").remove("testDue").commit();NotificationManager n=c.getSystemService(NotificationManager.class);if(n!=null)n.cancel(ID);}
 static synchronized JSONArray log(Context c){try{return new JSONArray(prefs(c).getString("callLog","[]"));}catch(Exception e){return new JSONArray();}}
 static void record(Context c,String kind,String state,long at){try{JSONArray old=log(c),a=new JSONArray();a.put(new JSONObject().put("kind",kind).put("state",state).put("at",at));for(int i=0;i<Math.min(99,old.length());i++)a.put(old.get(i));prefs(c).edit().putString("callLog",a.toString()).commit();}catch(Exception ignored){}}
 static boolean active(Context c,long id){return id>0&&prefs(c).getLong("active",0)==id&&System.currentTimeMillis()<id+RING_MS;}
 static synchronized void finishCall(Context c,long id,String state){SharedPreferences p=prefs(c);if(id<=0||p.getLong("active",0)!=id)return;String kind=p.getString("activeKind","daily");String event=p.getString("activeEvent","");boolean retry=p.getBoolean("activeRetry",false);p.edit().remove("active").remove("activeKind").remove("activeEvent").remove("activeRetry").commit();cancel(c,TIMEOUT);NotificationManager n=c.getSystemService(NotificationManager.class);if(n!=null)n.cancel(ID);record(c,kind,state,id);PushEnrollment.report(c,event,"opened".equals(state)?"accepted":state);if("missed".equals(state)&&!retry&&!kind.equals("test")&&p.getBoolean("retry",false)){long at=System.currentTimeMillis()+300000L;if(allowedTime(c,at)){p.edit().putString("retryKind",kind).putLong("retryAt",at).commit();schedule(c,RETRY,at);}}}
 static synchronized boolean syncTasks(Context c,String raw){try{JSONArray a=new JSONArray(raw),clean=new JSONArray();for(int i=0;i<Math.min(200,a.length());i++){JSONObject j=a.getJSONObject(i);String id=j.optString("id");long at=j.optLong("at");if(id.matches("[A-Za-z0-9-]{1,80}")&&at>0)clean.put(new JSONObject().put("id",id).put("at",at));}prefs(c).edit().putString("taskQueue",clean.toString()).commit();scheduleTask(c);return true;}catch(Exception e){return false;}}
 static void scheduleTask(Context c){cancel(c,TASK);try{JSONArray a=new JSONArray(prefs(c).getString("taskQueue","[]"));long best=Long.MAX_VALUE;for(int i=0;i<a.length();i++)best=Math.min(best,a.getJSONObject(i).getLong("at"));if(best<Long.MAX_VALUE)schedule(c,TASK,Math.max(System.currentTimeMillis()+1000,best));}catch(Exception ignored){}}
 static String takeTask(Context c){
  try{
   SharedPreferences p=prefs(c);
   JSONArray queue=new JSONArray(p.getString("taskQueue","[]"));
   JSONArray remaining=new JSONArray();
   JSONObject chosen=null;
   long now=System.currentTimeMillis();
   String fired=p.getString("firedTasks","");
   // Discard expired delivery slots; retain their work items in the UI.
   for(int i=0;i<queue.length();i++){
    JSONObject item=queue.getJSONObject(i);
    long at=item.getLong("at");
    if(at<=now&&!ReminderFreshness.stale(at,now)
       &&(chosen==null||at<chosen.getLong("at")))chosen=item;
   }
   String selected="";
   for(int i=0;i<queue.length();i++){
    JSONObject item=queue.getJSONObject(i);
    String id=item.getString("id");long at=item.getLong("at");
    boolean stale=at<=now&&ReminderFreshness.stale(at,now);
    boolean picked=chosen!=null&&id.equals(chosen.getString("id"))
        &&at==chosen.getLong("at");
    if(stale||picked){
     String recordKey=id+":"+at;
     fired=(fired+"|"+recordKey);
     fired=fired.substring(Math.max(0,fired.length()-20000));
     if(stale)record(c,"task:"+id,"expired",now);
     if(picked)selected="task:"+id;
    }else remaining.put(item);
   }
   if(!p.edit().putString("taskQueue",remaining.toString())
         .putString("firedTasks",fired).commit())return "";
   return selected;
  }catch(Exception ignored){return "";}
 }
 static void ring(Context c,String kind,boolean retry){ring(c,kind,retry,"");}

 static void postIncoming(Context c,NotificationManager nm,String kind,PendingIntent open,PendingIntent no,boolean useCallStyle){
  Notification.Builder b=new Notification.Builder(c,channelId(c)).setSmallIcon(R.drawable.vera)
    .setContentTitle("VERA 來電").setContentText(kind.endsWith("test")?"測試來電":"有事項待討論")
    .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_CALL).setContentIntent(open)
    .setDeleteIntent(no).setOngoing(true).setTimeoutAfter(RING_MS);
  if(useCallStyle&&Build.VERSION.SDK_INT>=31){
   Intent answer=new Intent(c,IncomingActivity.class).putExtra("id",prefs(c).getLong("active",0)).putExtra("answer",true);
   PendingIntent yes=PendingIntent.getActivity(c,903,answer,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Person caller=new Person.Builder().setName("VERA").setImportant(true).build();
   b.setStyle(Notification.CallStyle.forIncomingCall(caller,no,yes));
  }else{
   // Android can reject CallStyle on non-Telecom apps. Keep a high-priority, actionable notification.
   b.addAction(new Notification.Action.Builder(null,"查看來電",open).build());
   b.addAction(new Notification.Action.Builder(null,"拒絕",no).build());
  }
  if(prefs(c).getBoolean("fullscreen",false)&&fullAllowed(c))b.setFullScreenIntent(open,true);
  Notification n=b.build();n.flags|=Notification.FLAG_INSISTENT;
  nm.notify(ID,n);
 }
 static synchronized void ring(Context c,String kind,boolean retry,String event){
  SharedPreferences p=prefs(c);
  long old=p.getLong("active",0);
  if(inCall){record(c,kind,"busy",System.currentTimeMillis());PushEnrollment.report(c,event,"busy");return;}
  if(old>0){if(active(c,old)){record(c,kind,"busy",System.currentTimeMillis());PushEnrollment.report(c,event,"busy");return;}finishCall(c,old,"missed");}
  long now=System.currentTimeMillis();
  if(!allowedTime(c,now)){record(c,kind,"quiet",now);PushEnrollment.report(c,event,"quiet");return;}
  channel(c);
  if(!notifyAllowed(c)){record(c,kind,"blocked",now);PushEnrollment.report(c,event,"blocked");return;}
  if(!p.edit().putLong("active",now).putString("activeKind",kind).putString("activeEvent",event).putBoolean("activeRetry",retry).commit()){
   record(c,kind,"failed",now);PushEnrollment.report(c,event,"failed");return;
  }
  Intent i=new Intent(c,IncomingActivity.class).putExtra("id",now);
  PendingIntent open=PendingIntent.getActivity(c,901,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Intent decline=new Intent(c,ReminderReceiver.class).setAction(DECLINE).putExtra("id",now);
  PendingIntent no=PendingIntent.getBroadcast(c,902,decline,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(nm==null){p.edit().putString("lastNotificationFailure","manager_unavailable").apply();finishCall(c,now,"failed");return;}
  p.edit().remove("lastNotificationFailure").remove("lastNotificationFallback").apply();
  boolean posted=false;
  if(Build.VERSION.SDK_INT>=31){
   try {postIncoming(c,nm,kind,open,no,true);posted=true;}
   catch(RuntimeException e){
    // Log only the exception class. Never log event IDs, call content or credentials.
    android.util.Log.w("VERA-CALL","CallStyle rejected: "+e.getClass().getSimpleName());
    p.edit().putString("lastNotificationFallback","callstyle_"+e.getClass().getSimpleName()).apply();
   }
  }
  if(!posted){
   try {postIncoming(c,nm,kind,open,no,false);posted=true;}
   catch(RuntimeException e){
    android.util.Log.e("VERA-CALL","Fallback notification rejected: "+e.getClass().getSimpleName());
    p.edit().putString("lastNotificationFailure","fallback_"+e.getClass().getSimpleName()).apply();
   }
  }
  if(!posted){finishCall(c,now,"failed");return;}
  p.edit().remove("lastNotificationFailure").apply();
  PushEnrollment.report(c,event,"ringing");
  schedule(c,TIMEOUT,now+RING_MS+1000);
 }
 @Override public void onReceive(Context c,Intent i){String a=i.getAction();if(a==null)return;SharedPreferences p=prefs(c);
  if(Intent.ACTION_BOOT_COMPLETED.equals(a)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(a)){if(p.getBoolean("enabled",false))reschedule(c);long retryAt=p.getLong("retryAt",0);if(retryAt>System.currentTimeMillis())schedule(c,RETRY,retryAt);scheduleTask(c);if(Intent.ACTION_BOOT_COMPLETED.equals(a)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(a))PushEnrollment.refresh(c);return;}
 if(DECLINE.equals(a)){finishCall(c,i.getLongExtra("id",0),"declined");return;}
 if(TIMEOUT.equals(a)){long id=p.getLong("active",0);if(id>0&&!active(c,id))finishCall(c,id,"missed");return;}
 if(DAILY.equals(a)){
   if(!p.getBoolean("enabled",false))return;
   long due=p.getLong("next",0L);
   reschedule(c);
   if(ReminderFreshness.stale(due,System.currentTimeMillis())){
    record(c,"daily","expired",System.currentTimeMillis());return;
   }
   ring(c,"daily",false);return;
  }
 if(TEST.equals(a)){
   long due=p.getLong("testDue",0L);
   p.edit().remove("testDue").apply();
   if(ReminderFreshness.stale(due,System.currentTimeMillis())){
    record(c,"test","expired",System.currentTimeMillis());return;
   }
   ring(c,"test",false);return;
  }
 if(RETRY.equals(a)){
   String k=p.getString("retryKind","");
   long due=p.getLong("retryAt",0L);
   p.edit().remove("retryKind").remove("retryAt").commit();
   if(!k.isEmpty()){
    if(ReminderFreshness.stale(due,System.currentTimeMillis()))
     record(c,k,"expired",System.currentTimeMillis());
    else ring(c,k,true);
   }
   return;
  }
 if(TASK.equals(a)){if(inCall||active(c,p.getLong("active",0))){schedule(c,TASK,System.currentTimeMillis()+60000L);return;}String k=takeTask(c);scheduleTask(c);if(!k.isEmpty())ring(c,k,false);}
 }
}
