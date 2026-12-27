package ir.sarvaght
import android.app.*
import android.content.*
import android.os.*
import android.net.Uri
import android.provider.Settings
import android.provider.ContactsContract
import android.telephony.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import org.json.JSONObject as J
import org.json.JSONArray

val navy=Color(0xff1b2a4a)
val orange=Color(0xffff8a3d)
fun Context.note(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
@Composable fun Layout(content:@Composable ColumnScope.()->Unit){
    val prefs=Store(LocalContext.current).get("prefs")
    val dark=prefs.optBoolean("dark",isSystemInDarkTheme())
    val big=prefs.optBoolean("big")
    val density=LocalDensity.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides Density(density.density,if(big)1.35f else density.fontScale)){
        MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=orange) else lightColorScheme(primary=navy,background=Color(0xfff4f6fa))){
            Surface(Modifier.fillMaxSize()){
                ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(fontFamily=FontFamily(Font(R.font.vazir)))){
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
                }
            }
        }
    }
}
@Composable fun Title(s:String)=Text(s.fa(),fontSize=23.sp,fontWeight=FontWeight.Bold)
@Composable fun Btn(s:String,accent:Boolean=false,click:()->Unit){
    Button(click,shape=RoundedCornerShape(14.dp),colors=if(accent)ButtonDefaults.buttonColors(orange,navy) else ButtonDefaults.buttonColors()){Text(s.fa())}
}
@Composable fun Strip(content:@Composable RowScope.()->Unit)=Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp),content=content)
@Composable fun BoxCard(content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),tonalElevation=3.dp){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)
    }
}
@Composable fun Field(label:String,value:String,change:(String)->Unit)=OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},shape=RoundedCornerShape(14.dp))
@Composable fun Ask(s:String,cancel:()->Unit,yes:()->Unit){
    AlertDialog(onDismissRequest=cancel,title={Text(s.fa())},confirmButton={Btn("تأیید",true){cancel();yes()}},dismissButton={Btn("نه",click=cancel)})
}
class Ring:ComponentActivity(){
    override fun onCreate(b:Bundle?){
        super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true)
        val db=Store(this)
        setContent {
            revision.intValue
            val q=db.all("q:").lastOrNull()
            if(q==null){LaunchedEffect(Unit){finish()};return@setContent}
            val t=db.get(q.s("task"))
            var ask by remember(q.id){mutableStateOf(false)}
            fun stop(minutes:Int=0,done:Boolean=false){
                db.remove(q.id)
                if(done)db.complete(t)
                else if(minutes>0)db.save(t.put("snooze",now()+minutes*60000L))
                nextRing()
            }
            Layout {
                Spacer(Modifier.height(55.dp));Title(q.s("title"));Title(q.label())
                Text(q.s("desc"))
                Btn("انجام شد",true){if(t.loan)ask=true else stop(done=true)}
                Text("تعویق به دقیقه")
                Strip {listOf(5,10,30).forEach {Btn("$it"){stop(it)}}}
                Btn("خاموش"){stop()}
                if(ask)Ask("قسط پرداخت شده است؟",{ask=false}){stop(done=true)}
            }
        }
    }
}
class Main:ComponentActivity(){
    override fun onResume(){super.onResume();Store(this).schedule();revision.intValue++}
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        val db=Store(this)
        setContent {
            val rev=revision.intValue
            var page by remember {mutableIntStateOf(0)}
            var edit by remember {mutableStateOf(J())}
            var search by remember {mutableStateOf("")}
            var date by remember {mutableStateOf(day())}
            var confirm by remember {mutableStateOf<Pair<String,()->Unit>?>(null)}
            fun ask(s:String,f:()->Unit){confirm=s to f}
            fun editor(t:J){edit=J(t.toString());page=8}
            BackHandler(page!=0){page=0}
            key(page){
                Layout {
                    if(page==8){Editor(db,edit){page=0};return@Layout}
                    Surface(color=navy,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.padding(18.dp)){
                            Text("سر وقت",fontSize=28.sp,color=Color.White)
                            Text("امروز   ${day()}".fa(),color=orange)
                            Spacer(Modifier.height(8.dp))
                            Btn("＋  افزودن کار یا قسط",true){editor(J())}
                        }
                    }
                    val tabs=listOf("امروز","تقویم","اقساط","تراکنش‌ها","تاریخچه","پیامک","تنظیمات","سلامت آلارم")
                    tabs.chunked(4).forEachIndexed {row,items->Strip {items.forEachIndexed {i,s->Btn(s,page==row*4+i){page=row*4+i}}}}
                    val tasks=remember(rev){db.tasks()}
                    val loans=tasks.filter {it.loan}
                    if(page==0){
                        Btn("همهٔ کارها (${tasks.size})"){page=9}
                        if(!allowed())Btn("مجوز آلارم دقیق لازم است"){page=7}
                        db.all("miss:").forEach {m->Btn("زنگ از دست رفته • "+m.s("title")){db.remove(m.id)}}
                        val n=db.all("b:").count {!it.optBoolean("used")}
                        if(n>0)Btn("$n برداشت در انتظار بررسی",true){page=3}
                        if(db.all("m:").any {it.s("status")=="تأیید لازم"})Btn("پیامک در انتظار تأیید"){page=5}
                        if(db.all("q:").isNotEmpty())Btn("زنگ فعال"){startActivity(Intent(this@Main,Ring::class.java))}
                    }
                    if(page==1)Calendar(date,tasks){date=it}
                    if(page<=2 || page==9){
                        Field("جست‌وجو در همهٔ کارها و دسته‌ها",search){search=it}
                        val list=when(page){
                            9->tasks
                            2->db.all("t:").filter {it.loan}.sortedBy {it.due}
                            1->tasks.filter {day(it.due)==date}
                            else->tasks.filter {search.isNotEmpty()||it.due<now()||day(it.due)==day()}
                        }.filter { (it.s("title")+" "+it.s("category")).contains(search,true) }
                        if(list.isEmpty())Text("موردی برای نمایش نیست")
                        if(page==0 && search.isEmpty())tasks.firstOrNull {it.due>now()&&day(it.due)!=day()}?.let {Text("بعدی • "+it.label())}
                        list.forEach {t->BoxCard {
                            val total=t.optInt("total");val paid=t.optInt("paid")
                            if(t.optBoolean("paused") && t.s("msg").isNotEmpty())Text("ارسال خودکار متوقف است")
                            if(t.due in 1 until now())Text("عقب‌افتاده",color=MaterialTheme.colorScheme.error)
                            Title(if(t.due==0L)t.s("title")+" • تسویه شد" else t.label())
                            Text((t.s("category")+"  "+t.s("priority")+"  "+t.s("desc")).fa())
                            if(t.loan){
                                Text("$paid از $total پرداخت شده • ${total-paid} مانده".fa())
                                LinearProgressIndicator(progress={paid.toFloat()/total},modifier=Modifier.fillMaxWidth(),color=orange)
                                Text("مانده ${(total-paid)*t.optLong("amount")} ریال".fa())
                                if(t.due>0)Text("آخرین سررسید ${day(t.due).shift(total-paid-1,t.optInt("anchor"))}".fa())
                            }
                            Strip {
                                if(t.due>0){
                                    Btn(if(t.loan)"ثبت پرداخت" else "انجام شد",true){
                                        if(t.loan)ask("پرداخت قسط ${paid+1} تأیید شود؟"){db.complete(t)} else db.complete(t)
                                    }
                                    Btn("ویرایش"){editor(t)}
                                    Btn("کپی"){editor(J(t.toString()).put("id",""))}
                                }
                                if(t.loan && paid>0)Btn("برگشت"){ask("آخرین پرداخت برگردد؟"){db.undo(t)}}
                                Btn("حذف"){ask("حذف ${t.s("title")}؟"){
                                    db.remove(t.id);db.all("q:").filter {it.s("task")==t.id}.forEach {db.remove(it.id)}
                                    db.schedule();if(db.all("q:").isEmpty())stopService(Intent(this@Main,Sound::class.java))
                                }}
                            }
                        }}
                    }
                    if(page==3){
                        Text("برداشت‌های بررسی‌نشده • ریال")
                        db.all("b:").filter {!it.optBoolean("used")}.forEach {v->BoxCard {
                            Title("${v.s("sender")} • ${v.s("amount")} ریال")
                            Text("${day(v.optLong("time"))}  ${clock(v.optLong("time"))}".fa())
                            loans.forEach {t->
                                val manual=db.all("h:").firstOrNull {it.s("task")==t.id && it.s("tx").isEmpty() &&
                                    kotlin.math.abs(it.optLong("time")-v.optLong("time"))<86400000 &&
                                    it.optJSONObject("old")?.optLong("amount")==v.optLong("amount")}
                                if(manual!=null){
                                    Btn("اتصال به پرداخت ثبت‌شدهٔ "+t.s("title"),true){
                                        ask("اتصال پیامک بدون افزایش شمارنده؟"){
                                            db.atomic {db.put(manual.id,manual.put("tx",v.id));db.put(v.id,v.put("used",true))}
                                        }
                                    }
                                    return@forEach
                                }
                                val match=t.optLong("amount")==v.optLong("amount")&&kotlin.math.abs(t.due-v.optLong("time"))<=604800000
                                val recent=db.all("h:").any {it.s("task")==t.id && kotlin.math.abs(it.optLong("time")-v.optLong("time"))<604800000}
                                Btn((if(match)"برای قسط " else "انتخاب ")+t.s("title")+"؟",match){
                                    ask((if(recent)"پرداختی نزدیک این تاریخ ثبت شده. فقط اگر پرداخت جداگانه است ادامه دهید. " else "")+"ثبت قسط ${t.optInt("paid")+1} برای ${t.s("title")}؟"){db.complete(t,v)}
                                }
                            }
                            Btn("نه / قبلاً ثبت شده"){db.put(v.id,v.put("used",true))}
                        }}
                    }
                    if(page==4)db.all("h:").forEach {h->BoxCard {Text("✓ "+h.s("title"));Btn("برگشت"){ask("آخرین ثبت همین کار برگردد؟"){db.undo(db.get(h.s("task")))}}}}
                    if(page==5)db.all("m:").forEach {r->BoxCard {
                        Text((r.s("number")+" • "+r.s("status")).fa());Text(r.s("body"))
                        if(r.s("status")=="ناموفق" && r.optInt("retry")==0 && r.optInt("parts")<=1)
                            Btn("یک بار تلاش مجدد"){ask("ارسال دوباره انجام شود؟"){db.retry(r)}}
                        if(r.s("status")=="تأیید لازم")Strip {
                            Btn("تأیید ارسال"){db.put(r.id,r.put("approved",now()).put("status","در صف"));db.schedule()}
                            Btn("لغو"){db.put(r.id,r.put("status","لغو شد"))}
                        }
                    }}
                    if(page in 6..7)SettingsPanel(db,page)
                }
            }
            confirm?.let {Ask(it.first,{confirm=null},it.second)}
        }
    }
}
@Composable fun Calendar(d:Solar,tasks:List<J>,change:(Solar)->Unit){
    val first=d.copy(d=1)
    Strip {Btn("قبلی"){change(first.shift(-1))};Btn(d.toString(),true){change(day())};Btn("بعدی"){change(first.shift(1))}}
    val start=(first.date().dayOfWeek.value+1)%7
    Row {listOf("ش","ی","د","س","چ","پ","ج").forEach {Text(it,Modifier.weight(1f))}}
    repeat(6){w->Row {
        repeat(7){i->
            val n=w*7+i-start+1
            if(n !in 1..length(d.y,d.m))Spacer(Modifier.weight(1f))
            else {
                val date=d.copy(d=n)
                Text(n.fa()+if(tasks.any {day(it.due)==date})"•" else "",Modifier.weight(1f)
                    .background(if(date==d)orange else Color.Transparent).clickable {change(date)}.padding(vertical=9.dp))
            }
        }
    }}
}
@Composable fun Editor(db:Store,source:J,back:()->Unit){
    val c=db.c
    var t by remember {mutableStateOf(J(source.toString()).apply {
        val initial=if(source.due>0)source.due else now()+3600000
        put("date",day(initial).toString());put("clock",clock(initial))
        if(!has("step"))put("step","1")
        if(!has("early"))put("early","10")
        if(!has("sim"))put("sim",-1)
    })}
    var error by remember {mutableStateOf("")}
    fun set(k:String,v:Any){t=J(t.toString()).put(k,v)}
    @Composable fun field(k:String,label:String)=Field(label,t.s(k)){set(k,it)}
    @Composable fun options(k:String,items:List<String>)=Strip {
        items.forEachIndexed {i,v->Btn(v,t.optInt(k)==i){set(k,i)}}
    }
    val pick=rememberLauncherForActivityResult(StartActivityForResult()){result->
        result.data?.data?.let {uri->
            runCatching {c.contentResolver.query(uri,arrayOf("display_name","data1"),null,null,null)?.use {
                if(it.moveToFirst())set("to",(t.s("to")+","+it.getString(0)+":"+it.getString(1)).trim(','))
            }}.onFailure {c.note("شماره را دستی وارد کنید")}
        }
    }
    Title("مشخصات یادآور")
    field("title","عنوان");field("desc","توضیح");field("category","دسته");field("priority","اولویت")
    field("date","تاریخ شمسی • سال/ماه/روز");field("clock","ساعت • 09:30")
    field("before","یادآوری زودتر، دقیقه • ۱۰،۳۰")
    options("unit",listOf("یک بار","روزانه","هفتگی","ماهانه","سالانه"))
    if(t.optInt("unit")>0)field("step","فاصلهٔ تکرار")
    Title("قسط ماهانه")
    field("total","تعداد کل • برای کار عادی خالی بگذارید")
    if(t.s("total").isNotBlank()){
        field("paid","تعداد قبلاً پرداخت‌شده");field("amount","مبلغ هر قسط به ریال")
    }
    Title("پیامک خودکار • اختیاری")
    field("to","نام:شماره، نام:شماره")
    Btn("از مخاطبان"){runCatching {pick.launch(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI))}}
    field("msg","متن پیامک")
    Strip {
        listOf("نوبت مشتری" to "{نام} عزیز، نوبت شما {تاریخ} ساعت {ساعت} است.",
            "سررسید قسط" to "سررسید قسط {عنوان} در {تاریخ} است.",
            "دارو" to "وقت مصرف {عنوان} است.","تولد" to "{نام} عزیز، تولدت مبارک!").forEach {(label,text)->Btn(label){set("msg",text)}}
    }
    var parts=0
    if(t.s("msg").isNotBlank()){
        if(t.optBoolean("paused"))Text("ذخیرهٔ این کار، ارسال خودکار پیامک را فعال می‌کند.")
        options("when",listOf("سر موعد","زودتر","پس از انجام","بی‌پاسخ"))
        if(t.optInt("when")==1)field("early","چند دقیقه زودتر")
        Sim(t.optInt("sim")){set("sim",it)}
        val draft=J(t.toString()).put("due",runCatching {stamp(t.s("date"),t.s("clock"))}.getOrDefault(now()))
        parts=recipients(t).values.sumOf {SmsManager.getDefault().divideMessage(render(draft,it)).size}
        Text("${recipients(t).size} گیرنده • مجموع $parts بخش • هزینه با سیم‌کارت شما".fa())
    }
    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    Strip {
        Btn("ذخیره",true){
            runCatching {
                val v=J(t.toString())
                for(k in listOf("total","paid","amount","step","before","early","to"))v.put(k,t.s(k).latin())
                require(v.s("title").isNotBlank())
                val due=stamp(t.s("date"),t.s("clock"))
                require(v.s("before").split(",","،").all {it.isBlank() || (it.trim().toIntOrNull()?:0) in 1..525600})
                require(v.optInt("step") in 1..100)
                if(v.s("total").isNotBlank()){
                    require(v.optInt("total") in 1..600 && v.optInt("paid") in 0 until v.optInt("total") && v.optLong("amount") in 1..Long.MAX_VALUE/600)
                    v.put("unit",3).put("step",1)
                }
                if(t.s("msg").isNotBlank()){
                    require(parts>0 && recipients(v).keys.all {it.matches(Regex("[+]?[0-9]{3,15}"))} && due>now() && v.optInt("early") in 1..525600)
                    require(recipients(v).values.all {SmsManager.getDefault().divideMessage(render(draftFor(v,due),it)).size<=30})
                }
                db.save(v.put("paused",false).put("due",due).put("anchor",if(source.due==due)source.optInt("anchor") else day(due).d)
                    .put("snooze",0).put("floor",now()))
                back()
            }.onFailure {error="عنوان، تاریخ، ساعت، تعداد و مبلغ یا مشخصات پیامک را بررسی کنید. زمان پیامک باید در آینده باشد."}
        }
        Btn("انصراف",click=back)
    }
}
fun draftFor(t:J,due:Long)=J(t.toString()).put("due",due)
@Composable fun Sim(selected:Int,choose:(Int)->Unit){
    val c=LocalContext.current
    val sims=if(c.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED) emptyList() else runCatching {c.service<SubscriptionManager>().activeSubscriptionInfoList.orEmpty()}.getOrDefault(emptyList())
    Strip {
        Btn("پیش‌فرض",selected==-1){choose(-1)}
        sims.forEach {sim->Btn("سیم ${sim.simSlotIndex+1} • ${sim.displayName}",sim.subscriptionId==selected){choose(sim.subscriptionId)}}
    }
    if(sims.isEmpty())Text("برای انتخاب سیم‌کارت، در تنظیمات مجوز تلفن را بدهید.")
}
@Composable fun SettingsPanel(db:Store,page:Int){
    val c=db.c
    val p=db.get("prefs")
    val pkg=Uri.parse("package:"+c.packageName)
    fun open(a:String,uri:Uri?=pkg){runCatching {c.startActivity(Intent(a,uri))}.onFailure {c.note("از تنظیمات گوشی اقدام کنید")}}
    val grant=rememberLauncherForActivityResult(RequestMultiplePermissions()){revision.intValue++}
    if(page==7){
        val nm=c.service<NotificationManager>()
        Text("زنگ دقیق • "+if(c.allowed())"فعال" else "غیرفعال")
        if(Build.VERSION.SDK_INT>=31)Btn("مجوز زنگ"){open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)}
        Text("اعلان • "+if(nm.areNotificationsEnabled())"فعال" else "خاموش")
        if(Build.VERSION.SDK_INT>=33)Btn("اجازهٔ اعلان"){grant.launch(arrayOf("android.permission.POST_NOTIFICATIONS"))}
        if(Build.VERSION.SDK_INT>=34)Btn("تمام‌صفحه • "+if(nm.canUseFullScreenIntent())"فعال" else "خاموش"){open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)}
        Text("محدودیت باتری • "+if(c.service<PowerManager>().isIgnoringBatteryOptimizations(c.packageName))"ندارد" else "بررسی شود")
        Text("در MIUI شروع خودکار، نمایش روی صفحهٔ قفل و اعلان شناور را فعال کنید و ذخیرهٔ باتری را روی بدون محدودیت بگذارید.")
        Btn("اطلاعات برنامه"){open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)}
        Btn("آلارم آزمایشی در ۱۵ ثانیه",true){db.save(J().put("title","آزمایش زنگ").put("due",now()+15000));c.note("ثبت شد")}
        return
    }
    val tone=rememberLauncherForActivityResult(OpenDocument()){uri->if(uri!=null)runCatching {
        c.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
        db.put("prefs",p.put("tone",uri.toString()))
    }.onFailure {c.note("دسترسی به صدا ممکن نیست")}}
    Strip {
        Btn("تاریک",p.optBoolean("dark",isSystemInDarkTheme())){db.put("prefs",p.put("dark",!p.optBoolean("dark",(c.resources.configuration.uiMode and 48)==32)))}
        Btn("نمای ساده",p.optBoolean("big")){db.put("prefs",p.put("big",!p.optBoolean("big")))}
        Btn("صدای زنگ"){tone.launch(arrayOf("audio/*"))}
    }
    Btn("مجوز تلفن و ارسال پیامک"){grant.launch(arrayOf("android.permission.READ_PHONE_STATE","android.permission.SEND_SMS"))}
    var number by remember {mutableStateOf("")}
    var sim by remember {mutableIntStateOf(-1)}
    Field("شمارهٔ خودم",number){number=it}
    Sim(sim){sim=it}
    Btn("ارسال پیامک آزمایشی به خودم"){
        if(number.latin().matches(Regex("[+]?[0-9]{5,15}")))db.send(J().put("id","test").put("due",now()).put("sim",sim).put("to",number.latin()).put("msg","آزمایش سر وقت"))
    }
    Title("بانک‌ها")
    Text("فقط برداشت‌های جدید از فرستنده‌های زیر بررسی می‌شوند. مبلغ بدون واحد به ریال است.")
    Field("نام یا شمارهٔ فرستنده، با ویرگول",p.s("bank")){db.put("prefs",p.put("bank",it))}
    Btn("مجوز دریافت و خواندن پیامک بانک"){grant.launch(arrayOf("android.permission.RECEIVE_SMS","android.permission.READ_SMS"))}
    Btn("بررسی پیامک‌های ۳۰ روز اخیر بانک‌های انتخابی"){
        runCatching {c.note("${db.readInbox()} برداشت جدید".fa())}.onFailure {c.note("فرستنده و مجوز خواندن را بررسی کنید")}
    }
    Title("نسخهٔ پشتیبان")
    Text("فایل شامل اطلاعات شخصی و پیامک‌های خروجی است. آن را در محل امن نگه دارید. بازیابی اطلاعات فعلی را جایگزین می‌کند و ارسال خودکار را تا ویرایش و ذخیرهٔ دوبارهٔ هر کار متوقف می‌کند.")
    val out=rememberLauncherForActivityResult(CreateDocument("application/json")){uri->if(uri!=null)runCatching {
        c.contentResolver.openOutputStream(uri)!!.bufferedWriter().use {it.write(JSONArray(db.all("")).toString())};c.note("ذخیره شد")
    }.onFailure {c.note("خطای ذخیره")}}
    var restore by remember {mutableStateOf<String?>(null)}
    val input=rememberLauncherForActivityResult(OpenDocument()){uri->if(uri!=null)runCatching {
        restore=c.contentResolver.openInputStream(uri)!!.bufferedReader().use {it.readText()}
    }.onFailure {c.note("خطای خواندن")}}
    Strip {Btn("ذخیره"){out.launch("sar-vaght.json")};Btn("بازیابی"){input.launch(arrayOf("application/json"))}}
    restore?.let {data->Ask("اطلاعات فعلی جایگزین شود؟",{restore=null}){runCatching {db.restore(data);c.stopService(Intent(c,Sound::class.java));c.note("بازیابی شد")}.onFailure {c.note("فایل نامعتبر")}}}
}
