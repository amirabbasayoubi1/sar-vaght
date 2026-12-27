package ir.sarvaght
import android.app.*
import android.content.*
import android.media.*
import android.os.*
import android.widget.RemoteViews
import android.appwidget.*
import android.net.Uri
import org.json.JSONObject as J

inline fun <reified T> Context.service()=getSystemService(T::class.java)!!
fun Context.allowed()=Build.VERSION.SDK_INT<31 || service<AlarmManager>().canScheduleExactAlarms()
fun Context.openApp()=PendingIntent.getActivity(this,0,Intent(this,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
fun Store.schedule(){
    var next=Long.MAX_VALUE
    val time=now()
    var ring=false
    for(t in tasks()){
        val events=t.offsets().map { t.due-it*60000L to "alarm" }.toMutableList()
        if(t.optLong("snooze")>0)events.add(t.optLong("snooze") to "later")
        if(!t.optBoolean("paused") && t.s("msg").isNotBlank())when(t.optInt("when")){
            0->events.add(t.due to "sms")
            1->events.add(t.due-t.optInt("early",10)*60000L to "sms")
        }
        for((at,type) in events){
            val key="e:${t.id}:${t.due}:$type:$at"
            if(at<=t.optLong("floor") || get(key).length()>0)continue
            if(at>time){next=minOf(next,at);continue}
            if(type=="sms")enqueue(t,time-at>1800000)
            else if(time-at<120000){
                put("q:$key",J(t.toString()).put("task",t.id).put("at",at).put("main",at>=t.due))
                ring=true
            }else {
                put("miss:$key",J().put("title",t.label()))
                if(at>=t.due && !t.optBoolean("paused") && t.optInt("when")==3)enqueue(t,true)
            }
            put(key,J())
        }
    }
    flush()
    if(all("m:").any {it.s("status")=="در صف"})next=minOf(next,time+60000)
    val am=c.service<AlarmManager>()
    val p=PendingIntent.getBroadcast(c,1,Intent(c,Events::class.java),PendingIntent.FLAG_IMMUTABLE)
    am.cancel(p)
    if(next<Long.MAX_VALUE && c.allowed())am.setAlarmClock(AlarmManager.AlarmClockInfo(next,c.openApp()),p)
    if(ring)runCatching {c.startForegroundService(Intent(c,Sound::class.java))}.onFailure {
        put("miss:$time",J().put("title","اجرای زنگ ممکن نشد"))
    }
    Today().update(c)
}
class Events:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        val store=Store(c)
        val key=i.getStringExtra("key")
        if(key==null){store.schedule();return}
        val r=store.get(key)
        if(r.length()==0)return
        r.put("${i.action}${i.getIntExtra("i",0)}",resultCode==Activity.RESULT_OK)
        val parts=0 until r.optInt("parts")
        val status=when {
            parts.any {r.has("sent$it")&&!r.optBoolean("sent$it")}->"ناموفق"
            parts.all {r.optBoolean("delivery$it")}->"تحویل شد"
            parts.all {r.optBoolean("sent$it")}->"ارسال شد"
            else->"نامشخص"
        }
        store.put(key,r.put("status",status))
    }
}
class Today:AppWidgetProvider(){
    override fun onUpdate(c:Context,a:AppWidgetManager,ids:IntArray)=update(c)
    fun update(c:Context){
        val a=AppWidgetManager.getInstance(c)
        val ids=a.getAppWidgetIds(ComponentName(c,Today::class.java))
        if(ids.isEmpty())return
        val v=RemoteViews(c.packageName,android.R.layout.simple_list_item_1)
        val list=Store(c).tasks().filter {day(it.due)==day()}
        v.setTextViewText(android.R.id.text1,("امروز • "+list.joinToString("   ") {clock(it.due)+" "+it.s("title")}).fa())
        v.setInt(android.R.id.text1,"setBackgroundColor",0xff1b2a4a.toInt())
        v.setTextColor(android.R.id.text1,-1)
        v.setOnClickPendingIntent(android.R.id.text1,c.openApp())
        a.updateAppWidget(ids,v)
    }
}
class Sound:Service(){
    private var player:MediaPlayer?=null
    private val handler=Handler(Looper.getMainLooper())
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,startId:Int):Int{
        val store=Store(this)
        val q=store.all("q:").lastOrNull()
        if(q==null){stopSelf();return START_NOT_STICKY}
        val nm=service<NotificationManager>()
        nm.createNotificationChannel(NotificationChannel("ring","زنگ",NotificationManager.IMPORTANCE_HIGH).apply {setSound(null,null)})
        val p=PendingIntent.getActivity(this,1,Intent(this,Ring::class.java),PendingIntent.FLAG_IMMUTABLE)
        startForeground(4,Notification.Builder(this,"ring").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCategory(Notification.CATEGORY_ALARM).setContentTitle(q.s("title")).setContentText(q.label())
            .setOngoing(true).setFullScreenIntent(p,true).setContentIntent(p).build())
        handler.removeCallbacksAndMessages(null)
        player?.release()
        val uri=store.get("prefs").s("tone")
        player=runCatching {makePlayer(Uri.parse(uri.ifEmpty {android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI.toString()}))}
            .getOrElse {runCatching {makePlayer(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)}.getOrNull()}
        for(n in 1..10)handler.postDelayed({player?.setVolume(n/10f,n/10f)},n*1500L)
        service<Vibrator>().vibrate(VibrationEffect.createWaveform(longArrayOf(0,650,700),0),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        handler.postDelayed({
            if(store.get(q.id).length()>0){
                store.remove(q.id)
                store.put("miss:"+q.id,J().put("title",q.label()))
                if(q.optBoolean("main") && !q.optBoolean("paused") && q.optInt("when")==3)store.send(q.put("id",q.s("task")))
                store.schedule()
            }
            nextRing()
        },120000)
        return START_NOT_STICKY
    }
    fun makePlayer(uri:Uri)=MediaPlayer().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        setDataSource(this@Sound,uri);isLooping=true;setVolume(.1f,.1f);prepare();start()
    }
    override fun onDestroy(){
        handler.removeCallbacksAndMessages(null);player?.release();service<Vibrator>().cancel();super.onDestroy()
    }
}
fun Context.nextRing(){
    val i=Intent(this,Sound::class.java)
    if(Store(this).all("q:").isEmpty())stopService(i) else startForegroundService(i)
}
