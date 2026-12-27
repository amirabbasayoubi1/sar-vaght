package ir.sarvaght
import android.app.*
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import org.json.JSONObject as J
import org.json.JSONArray

val navy=Color(0xff1b2a4a)
val orange=Color(0xffff8a3d)
fun Context.note(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
@Composable fun Theme(content:@Composable ()->Unit){
    revision.intValue
    val prefs=Store(LocalContext.current).get("prefs")
    val dark=prefs.optBoolean("dark",isSystemInDarkTheme())
    val density=LocalDensity.current
    val f=FontFamily(Font(R.font.vazir))
    val b=Typography()
    val type=Typography(headlineSmall=b.headlineSmall.copy(fontFamily=f),titleLarge=b.titleLarge.copy(fontFamily=f),
        titleMedium=b.titleMedium.copy(fontFamily=f),bodyLarge=b.bodyLarge.copy(fontFamily=f),bodyMedium=b.bodyMedium.copy(fontFamily=f),
        bodySmall=b.bodySmall.copy(fontFamily=f),labelLarge=b.labelLarge.copy(fontFamily=f),labelMedium=b.labelMedium.copy(fontFamily=f))
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides Density(density.density,if(prefs.optBoolean("big"))maxOf(1.35f,density.fontScale) else density.fontScale)){
        MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=orange,onPrimary=navy,
            background=Color(0xff101827),surface=Color(0xff1b283e),secondaryContainer=Color(0xff2c405f),
            onSecondaryContainer=Color.White,onSurfaceVariant=Color(0xffbdcce0))
        else lightColorScheme(primary=navy,background=Color(0xfff4f6fa),surface=Color.White,
            onSurface=navy,onBackground=navy,secondaryContainer=Color(0xffe7eef9),onSecondaryContainer=navy,
            onSurfaceVariant=Color(0xff51627b)),typography=type,content=content)
    }
}
@Composable fun Layout(content:@Composable ColumnScope.()->Unit)=Theme {
    Surface(Modifier.fillMaxSize()){
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
    }
}
@Composable fun Title(s:String)=Text(s.fa(),fontSize=23.sp,fontWeight=FontWeight.Bold)
@Composable fun Btn(s:String,accent:Boolean=false,click:()->Unit){
    if(accent)Button(click,colors=ButtonDefaults.buttonColors(orange,navy)){Text(s.fa())}
    else FilledTonalButton(click){Text(s.fa())}
}
@Composable fun Chips(items:List<String>,selected:Int,choose:(Int)->Unit)=Surface(
    shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.secondaryContainer){
    Row(Modifier.fillMaxWidth().padding(4.dp)){
        items.forEachIndexed {i,v->
            Surface(onClick={choose(i)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(12.dp),
                color=if(selected==i)MaterialTheme.colorScheme.surface else Color.Transparent){
                Text(v.fa(),Modifier.padding(vertical=10.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center,
                    style=MaterialTheme.typography.labelLarge,
                    fontWeight=if(selected==i)FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
@Composable fun Fold(title:String,initially:Boolean=false,content:@Composable ColumnScope.()->Unit)=BoxCard {
    var open by remember {mutableStateOf(initially)}
    Row(Modifier.fillMaxWidth().clickable {open=!open}.padding(vertical=6.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        Glyph(if(open)5 else 4)
    }
    if(open)content()
}
@Composable fun Strip(content:@Composable RowScope.()->Unit)=Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp),content=content)
@Composable fun BoxCard(content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),shadowElevation=1.dp){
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
val categories=listOf("تفریح","خوراک","رفت‌وآمد","خرید","قبض","درمان","سایر")
var askLater by mutableStateOf(false)
@Composable fun Pick(label:String,value:String,items:List<String>,modifier:Modifier,choose:(String)->Unit){
    var open by remember {mutableStateOf(false)}
    Box(modifier){
        OutlinedButton({open=true},Modifier.fillMaxWidth().heightIn(min=52.dp),shape=RoundedCornerShape(14.dp),
            contentPadding=PaddingValues(horizontal=12.dp)){
            Column(Modifier.weight(1f).padding(vertical=6.dp)){
                Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value.ifBlank {"بدون"}.fa(),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold)
            }
            Glyph(if(open)5 else 4)
        }
        DropdownMenu(open,{open=false}){
            (listOf("")+items).forEach {item->
                DropdownMenuItem(text={Text(item.ifEmpty {"بدون"},fontWeight=if(value==item)FontWeight.Bold else FontWeight.Normal)},onClick={choose(item);open=false})
            }
        }
    }
}
fun Store.pending()=all("b:").filter {!it.optBoolean("used")}
fun Store.categorize(v:J,cat:String)=put(v.id,v.put("used",true).put("cat",cat))
@Composable fun Assign(db:Store,v:J,loans:List<J>,ask:(String,()->Unit)->Unit){
    var other by remember(v.id){mutableStateOf(false)}
    Text(v.optLong("amount").rials(),style=MaterialTheme.typography.headlineSmall)
    Text("${db.senderName(v.s("sender"))}، ${day(v.optLong("time"))} ساعت ${clock(v.optLong("time"))}".fa())
    val history=db.all("h:")
    loans.forEach {t->
        val manual=history.firstOrNull {it.s("task")==t.id && it.s("tx").isEmpty() &&
            kotlin.math.abs(it.optLong("time")-v.optLong("time"))<86400000 &&
            it.optJSONObject("old")?.optLong("amount")==v.optLong("amount")}
        val match=t.due>0 && t.optLong("amount")==v.optLong("amount") && kotlin.math.abs(t.due-v.optLong("time"))<=604800000
        val recent=history.any {it.s("task")==t.id && kotlin.math.abs(it.optLong("time")-v.optLong("time"))<604800000}
        if(manual!=null)Btn("✓ همان پرداخت ثبت‌شدهٔ ${t.s("title")}",true){
            ask("اتصال پیامک بدون افزایش شمارنده؟"){db.atomic {db.put(manual.id,manual.put("tx",v.id));db.categorize(v,"قسط")}}
        }else if(t.due>0 && (match||other))Btn("✓ قسط ${t.s("title")}",match){
            ask((if(recent)"پرداختی نزدیک این تاریخ ثبت شده. فقط اگر پرداخت جداگانه است ادامه دهید. " else "")+"ثبت قسط ${t.optInt("paid")+1} برای ${t.s("title")}؟"){
                db.complete(t,v.put("cat","قسط"))
            }
        }
    }
    categories.chunked(2).forEach {row->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            row.forEach {cat->
                FilledTonalButton({db.categorize(v,cat)},Modifier.weight(1f).heightIn(min=48.dp),
                    shape=RoundedCornerShape(14.dp),contentPadding=PaddingValues(6.dp)){Text(cat)}
            }
        }
    }
    Strip {
        if(loans.any {it.due>0})TextButton({other=!other}){Text(if(other)"بستن فهرست اقساط" else "انتخاب قسط")}
        TextButton({db.put(v.id,v.put("used",true))}){Text("حساب نکن")}
    }
}
class Main:ComponentActivity(){
    override fun onResume(){super.onResume();Store(this).schedule();revision.intValue++}
    override fun onStop(){super.onStop();askLater=false}
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        val db=Store(this)
        setContent {
            revision.intValue
            var search by remember {mutableStateOf("")}
            var tab by remember {mutableIntStateOf(0)}
            var taskPage by remember {mutableIntStateOf(0)}
            var kind by remember {mutableIntStateOf(0)}
            var moneyPage by remember {mutableIntStateOf(0)}
            var morePage by remember {mutableIntStateOf(0)}
            var edit by remember {mutableStateOf<J?>(null)}
            var open by remember {mutableStateOf("")}
            var date by remember {mutableStateOf(day())}
            var picked by remember {mutableStateOf("")}
            var confirm by remember {mutableStateOf<Pair<String,()->Unit>?>(null)}
            val ask:(String,()->Unit)->Unit={s,f->confirm=s to f}
            BackHandler(edit!=null || tab!=0 || taskPage!=0){
                when {
                    edit!=null -> edit=null
                    tab==2 && morePage!=0 -> morePage=0
                    tab==1 && moneyPage!=0 -> moneyPage=0
                    tab!=0 -> tab=0
                    else -> taskPage=0
                }
            }
            val tasks=remember(revision.intValue){db.tasks()}
            val loans=remember(revision.intValue){db.all("t:").filter {it.loan}.sortedBy {it.due}}
            val pending=remember(revision.intValue){db.pending()}
            Theme {
                val current=edit
                if(current!=null)Layout {Editor(db,current,{edit=null}){
                    if(tab==0)kind=if(current.optBoolean("loanForm") || current.loan)1 else 0
                    edit=null
                    if(tab==1)moneyPage=1
                    else {
                        taskPage=1
                        search=""
                    }
                }}
                else Scaffold(
                    bottomBar={NavigationBar(containerColor=MaterialTheme.colorScheme.surface,tonalElevation=0.dp) {
                        listOf("کارها","مالی","بیشتر").forEachIndexed {i,name->
                            NavigationBarItem(tab==i,{tab=i;open=""},{Glyph(i)},label={Text(name)},
                                colors=NavigationBarItemDefaults.colors(indicatorColor=orange,selectedIconColor=navy))
                        }
                    }},
                    topBar={
                        Surface(color=MaterialTheme.colorScheme.background){
                            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=16.dp,vertical=6.dp),
                                horizontalArrangement=Arrangement.SpaceBetween,
                                verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                                Text(listOf("سر وقت","دخل و خرج","بیشتر")[tab],Modifier.weight(1f),
                                    fontSize=24.sp,fontWeight=FontWeight.Bold)
                                val newLoan=tab==1 || (kind==1 && taskPage<3)
                                if(tab!=2)Button(
                                    onClick={
                                        edit=J().apply {
                                            if(newLoan)put("loanForm",true)
                                            if(tab==0 && taskPage==2)put("selected",date.toString())
                                        }
                                    },colors=ButtonDefaults.buttonColors(orange,navy),
                                    shape=RoundedCornerShape(15.dp),contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)){
                                    Glyph(3);Spacer(Modifier.width(5.dp));Text(if(newLoan)"قسط جدید" else "کار جدید")
                                }
                            }
                        }
                    }
                ){pad->
                    key(tab,taskPage,moneyPage,morePage){Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        @Composable fun card(t:J)=BoxCard {
                            val total=t.optInt("total");val paid=t.optInt("paid")
                            val expanded=open==t.id
                            TaskHeader(t.s("title"),t.due,expanded){open=if(expanded)"" else t.id}
                            TaskTags(t.s("priority"),t.s("category"))
                            if(t.loan){
                                LinearProgressIndicator(progress={paid.toFloat()/total},modifier=Modifier.fillMaxWidth(),color=orange)
                                Text("${total-paid} قسط مانده از $total، هر قسط ${t.optLong("amount").rials()}".fa())
                            }
                            if(t.due>0)Btn(if(t.loan)"ثبت پرداخت" else "✓ انجام شد"){
                                if(t.loan)ask("پرداخت قسط ${paid+1} تأیید شود؟"){db.complete(t)} else db.complete(t)
                            }
                            if(expanded){
                                if(t.s("desc").isNotBlank())Text(t.s("desc"))
                                if(t.optBoolean("paused") && t.s("msg").isNotEmpty())Text("ارسال خودکار متوقف است")
                                if(t.loan){
                                    Text("مانده ${((total-paid)*t.optLong("amount")).rials()}".fa())
                                    if(t.due>0)Text("آخرین سررسید ${day(t.due).shift(total-paid-1,t.optInt("anchor"))}".fa())
                                }
                                Strip {
                                    if(t.due>0){
                                        Btn("ویرایش"){edit=J(t.toString())}
                                        Btn("کپی"){edit=J(t.toString()).put("id","")}
                                    }
                                    if(t.loan && paid>0)Btn("برگشت"){ask("آخرین پرداخت برگردد؟"){db.undo(t)}}
                                    Btn("حذف"){ask("حذف ${t.s("title")}؟"){
                                        db.remove(t.id);db.all("q:").filter {it.s("task")==t.id}.forEach {db.remove(it.id)}
                                        db.schedule();if(db.all("q:").isEmpty())stopService(Intent(this@Main,Sound::class.java))
                                    }}
                                }
                            }
                        }
                        if(tab==0){
                            val todayTasks=tasks.filter {it.due<now() || day(it.due)==day()}
                            if(taskPage==0){
                                val late=todayTasks.count {it.due<now()}
                                val next=tasks.firstOrNull {it.due>now()}
                                Banner(day().pretty(),when {
                                    todayTasks.isEmpty()->"امروز وقتت آزاده"
                                    late==0->"${todayTasks.count {!it.loan}} کار  •  ${todayTasks.count {it.loan}} قسط"
                                    else->"${late} عقب‌افتاده از ${todayTasks.size} مورد"
                                },detail=next?.takeIf {day(it.due)==day()}?.let {"بعدی • ${clock(it.due)}  ${it.s("title")}"})
                            }
                            if(db.all("m:").any {it.s("status")=="تأیید لازم"})Btn("پیامک در انتظار تأیید"){tab=2;morePage=2}
                            if(!allowed() && taskPage==0)Surface(
                                onClick={tab=2;morePage=1},shape=RoundedCornerShape(16.dp),
                                color=Color(0xffffebd9),contentColor=navy){
                                Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                                    Text("زنگ دقیق غیرفعال است",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                                    Text("فعال‌سازی",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelLarge)
                                }
                            }
                            db.all("miss:").forEach {m->Btn("زنگ از دست رفته: "+m.s("title")){db.remove(m.id)}}
                            if(db.all("q:").isNotEmpty())Btn("زنگ فعال",true){startActivity(Intent(this@Main,Ring::class.java))}
                            Chips(listOf("امروز","همه","تقویم","انجام‌شده"),taskPage){taskPage=it}
                            if(taskPage==0)WeekStrip(day(),tasks){date=it;taskPage=2}
                            if(taskPage==3 && db.all("h:").isEmpty())EmptyState("هنوز کاری انجام نشده","کارهای انجام‌شده و پرداخت‌ها اینجا ثبت می‌شوند.")
                            if(taskPage==3){
                                val history=db.all("h:")
                                val latest=history.distinctBy {it.s("task")}.map {it.id}.toSet()
                                history.forEach {h->BoxCard {
                                    Text("✓ "+h.s("title"))
                                    if(h.id in latest && db.get(h.s("task")).length()>0)
                                        Btn("برگشت"){ask("همین ثبت برگردد؟"){db.undo(db.get(h.s("task")))}}
                                }}
                            }
                            else {
                                if(taskPage==1)Field("جست‌وجوی عنوان یا دسته",search){search=it}
                                if(taskPage==2)Calendar(date,tasks){date=it}
                                val found=when(taskPage){
                                    0->todayTasks.byPriority()
                                    1->tasks.matching(search)
                                    else->tasks.filter {day(it.due)==date}.byPriority()
                                }
                                val (installments,work)=found.partition {it.loan}
                                Chips(listOf("تسک‌ها (${work.size})","قسط‌ها (${installments.size})"),kind){kind=it}
                                val list=if(kind==1)installments else work
                                if(list.isEmpty()){
                                    val searching=taskPage==1 && search.isNotBlank()
                                    when {
                                        found.isNotEmpty()->{
                                            val other=if(kind==1)"تسک‌ها" else "قسط‌ها"
                                            EmptyState(if(kind==1)"قسطی اینجا نیست" else "کاری اینجا نیست",
                                                "در بخش $other، ${found.size} مورد وجود دارد.".fa())
                                            TextButton({kind=1-kind},Modifier.align(Alignment.CenterHorizontally)){
                                                Text("نمایش $other")
                                            }
                                        }
                                        searching->EmptyState("نتیجه‌ای پیدا نشد","عنوان یا دستهٔ دیگری را جست‌وجو کن.")
                                        kind==1->EmptyState("قسطی اینجا نیست","برای ثبت قسط، «قسط جدید» را بزن.")
                                        else->EmptyState("کاری اینجا نیست","برای ثبت کار، «کار جدید» را بزن.")
                                    }
                                }
                                list.forEach {card(it)}
                            }
                        }
                        if(tab==1){
                            Chips(listOf("خرج‌ها","قسط‌ها",if(pending.isEmpty())"پیامک بانک" else "پیامک بانک (${pending.size})"),moneyPage){moneyPage=it}
                            if(moneyPage==0){
                                val month=day()
                                fun thisMonth(t:Long)=day(t).let {it.y==month.y && it.m==month.m}
                                val spent=db.all("b:").filter {it.s("cat").isNotEmpty() && it.optBoolean("used") && thisMonth(it.optLong("time"))}
                                    .map {it.s("cat") to it.optLong("amount")}
                                val manual=db.all("h:").filter {it.s("tx").isEmpty() && thisMonth(it.optLong("time")) && (it.optJSONObject("old")?.optInt("total")?:0)>0}
                                    .map {"قسط" to it.getJSONObject("old").optLong("amount")}
                                val sums=(spent+manual).groupBy({it.first},{it.second}).mapValues {it.value.sum()}
                                val all=sums.values.sum()
                                Banner("هزینه‌های ${months[month.m-1]}","${pending.size} برداشت در انتظار بررسی",all.rials())
                                sums.entries.sortedByDescending {it.value}.forEach {(cat,sum)->
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(cat);Text(sum.rials())}
                                    LinearProgressIndicator(progress={sum.toFloat()/all.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth(),color=orange)
                                }
                                if(all==0L)EmptyState("هنوز هزینه‌ای ثبت نشده","در «پیامک بانک» برداشت‌هایت را دسته‌بندی کن.")
                                if(pending.isNotEmpty())Btn("بررسی برداشت‌ها"){moneyPage=2}
                            }
                            if(moneyPage==1){
                                if(loans.isEmpty())EmptyState("هنوز قسطی نداری","از «قسط جدید» برای ثبت اولین سررسید استفاده کن.")
                                else Banner("ماندهٔ اقساط","${loans.count {it.due>0}} وام فعال",loans.sumOf {(it.optInt("total")-it.optInt("paid"))*it.optLong("amount")}.rials())
                                loans.forEach {card(it)}
                            }
                            if(moneyPage==2){
                                BankPicker(db)
                                if(pending.isNotEmpty())Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    Text("${pending.size} برداشت در انتظار".fa(),Modifier.weight(1f),fontWeight=FontWeight.Bold)
                                    if(pending.size>1)TextButton({ask("${pending.size} برداشت بدون ثبت هزینه کنار گذاشته شود؟"){
                                    db.atomic {pending.forEach {db.put(it.id,it.put("used",true))}}
                                }}){Text("رد همه",color=MaterialTheme.colorScheme.error)}
                                }
                                if(pending.isEmpty())Text("برداشت بررسی‌نشده‌ای نیست.")
                                pending.forEach {v->BoxCard {
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                                        Column(Modifier.weight(1f)){
                                            Text(v.optLong("amount").rials(),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                                            Text(db.senderName(v.s("sender")),style=MaterialTheme.typography.bodyMedium)
                                            Text("${day(v.optLong("time"))} • ${clock(v.optLong("time"))}".fa(),style=MaterialTheme.typography.bodySmall)
                                        }
                                        Btn("دسته‌بندی"){askLater=true;picked=v.id}
                                    }
                                }}
                            }
                        }
                        if(tab==2){
                            Chips(listOf("تنظیمات","سلامت آلارم","ارسالی‌ها"),morePage){morePage=it}
                            if(morePage<2)SettingsPanel(db,if(morePage==1)7 else 6)
                            else db.all("m:").forEach {r->BoxCard {
                                Text((r.s("number")+"، "+r.s("status")).fa());Text(r.s("body"))
                                if(r.s("status")=="ناموفق" && r.optInt("retry")==0 && r.optInt("parts")<=1)
                                    Btn("یک بار تلاش مجدد"){ask("ارسال دوباره انجام شود؟"){db.retry(r)}}
                                if(r.s("status")=="تأیید لازم")Strip {
                                    Btn("تأیید ارسال"){db.put(r.id,r.put("approved",now()).put("status","در صف"));db.schedule()}
                                    Btn("لغو"){db.put(r.id,r.put("status","لغو شد"))}
                                }
                            }}
                        }
                    }}
                }
                LaunchedEffect(pending.size,picked){if(picked.isNotEmpty() && pending.none {it.id==picked})picked=""}
                val v=pending.firstOrNull {it.id==picked} ?: if(askLater || tab!=0)null else pending.firstOrNull()
                if(v!=null && edit==null)AlertDialog(onDismissRequest={askLater=true;picked=""},
                    title={Text("این پول بابت چی بود؟")},
                    text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){Assign(db,v,loans,ask)}},
                    confirmButton={TextButton({askLater=true;picked=""}){Text("بعداً")}})
                confirm?.let {Ask(it.first,{confirm=null},it.second)}
            }
        }
    }
}
@Composable fun Editor(db:Store,source:J,back:()->Unit,saved:()->Unit){
    val c=db.c
    var t by remember {mutableStateOf(J(source.toString()).apply {
        val initial=if(source.due>0)source.due else now()+3600000
        put("date",source.optString("selected",day(initial).toString()));put("clock",clock(initial))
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
    val loanForm=t.optBoolean("loanForm") || source.loan
    var more by remember {mutableStateOf(false)}
    var sms by remember {mutableStateOf(source.s("msg").isNotBlank())}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Title((if(source.id.isBlank())"ثبت " else "ویرایش ")+(if(loanForm)"قسط" else "یادآور"))
        TextButton(back){Text("بستن")}
    }
    field("title","عنوان")
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Pick("دسته",t.s("category"),taskCategories,Modifier.weight(1f)){set("category",it)}
        Pick("اولویت",t.s("priority"),priorities,Modifier.weight(1f)){set("priority",it)}
    }
    if(loanForm){
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f)){field("total","تعداد کل قسط‌ها")}
            Box(Modifier.weight(1f)){field("paid","پرداخت‌شده")}
        }
        field("amount","مبلغ هر قسط به ریال")
        t.s("amount").latin().toLongOrNull()?.takeIf {it>0}?.let {
            Text(it.rials(),style=MaterialTheme.typography.bodyMedium)
        }
    }
    var showDate by remember {mutableStateOf(false)}
    BoxCard {
        Text(if(loanForm)"سررسید بعدی" else "زمان یادآوری",fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilledTonalButton({showDate=!showDate},Modifier.weight(1.5f),contentPadding=PaddingValues(8.dp)){Text(t.s("date").fa())}
            FilledTonalButton({
                val time=java.time.LocalTime.parse(t.s("clock"))
                TimePickerDialog(c,{_,h,m->set("clock",h.pad()+":"+m.pad())},time.hour,time.minute,true).show()
            },Modifier.weight(1f),contentPadding=PaddingValues(8.dp)){Text(t.s("clock").fa())}
        }
        if(showDate){
            var focus by remember {mutableStateOf(day(stamp(t.s("date"),"12:00")))}
            Calendar(focus,emptyList()){focus=it}
            Btn("انتخاب "+focus.pretty(),true){set("date",focus.toString());showDate=false}
        }
    }
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().clickable {more=!more}.padding(vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween){
        Text(if(loanForm)"یادآوری و جزئیات" else "تکرار، یادآوری و جزئیات")
        Glyph(if(more)5 else 4)
    }
    if(more){
        if(!loanForm){
            options("unit",listOf("یک بار","روزانه","هفتگی","ماهانه","سالانه"))
            if(t.optInt("unit")>0)field("step","فاصلهٔ تکرار")
        }
        field("before","یادآوری زودتر، دقیقه (۱۰،۳۰)")
        field("desc","توضیح")
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Text("پیامک خودکار");Switch(sms,{sms=it})
    }
    if(sms){
    field("to","نام:شماره، نام:شماره")
    Btn("از مخاطبان"){runCatching {pick.launch(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI))}}
    field("msg","متن پیامک")
    Strip {
        listOf("نوبت مشتری" to "{نام} عزیز، نوبت شما {تاریخ} ساعت {ساعت} است.",
            "سررسید قسط" to "سررسید قسط {عنوان} در {تاریخ} است.",
            "دارو" to "وقت مصرف {عنوان} است.","تولد" to "{نام} عزیز، تولدت مبارک!").forEach {(label,text)->Btn(label){set("msg",text)}}
    }
    }
    var parts=0
    if(sms && t.s("msg").isNotBlank()){
        if(t.optBoolean("paused"))Text("ذخیرهٔ این کار، ارسال خودکار پیامک را فعال می‌کند.")
        options("when",listOf("سر موعد","زودتر","پس از انجام","بی‌پاسخ"))
        if(t.optInt("when")==1)field("early","چند دقیقه زودتر")
        Sim(t.optInt("sim")){set("sim",it)}
        val draft=J(t.toString()).put("due",runCatching {stamp(t.s("date"),t.s("clock"))}.getOrDefault(now()))
        parts=recipients(t).values.sumOf {SmsManager.getDefault().divideMessage(render(draft,it)).size}
        Text("${recipients(t).size} گیرنده • مجموع $parts بخش • هزینه با سیم‌کارت شما".fa())
    }
    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Button(onClick={
            runCatching {
                val v=J(t.toString())
                v.remove("selected")
                if(!sms)v.put("msg","").put("to","")
                else require(v.s("msg").isNotBlank())
                for(k in listOf("total","paid","amount","step","before","early"))v.put(k,t.s(k).latin())
                v.put("to",v.s("to").latin())
                require(v.s("title").isNotBlank())
                require(!loanForm || v.s("total").isNotBlank())
                val due=stamp(t.s("date"),t.s("clock"))
                require(v.s("before").split(",","،").all {it.isBlank() || (it.trim().toIntOrNull()?:0) in 1..525600})
                require(v.optInt("step") in 1..100)
                if(v.s("total").isNotBlank()){
                    require(v.optInt("total") in 1..600 && v.optInt("paid") in 0 until v.optInt("total") && v.optLong("amount") in 1..Long.MAX_VALUE/600)
                    v.put("unit",3).put("step",1)
                }
                if(sms && t.s("msg").isNotBlank()){
                    require(parts>0 && recipients(v).keys.all {it.matches(Regex("[+]?[0-9]{3,15}"))} && due>now() && v.optInt("early") in 1..525600)
                    require(recipients(v).values.all {SmsManager.getDefault().divideMessage(render(draftFor(v,due),it)).size<=30})
                }
                db.save(v.put("paused",false).put("due",due).put("anchor",if(source.due>0 && day(source.due)==day(due))source.optInt("anchor") else day(due).d)
                    .put("snooze",0).put("floor",now()))
                saved()
            }.onFailure {error="عنوان، تاریخ، ساعت، تعداد و مبلغ یا مشخصات پیامک را بررسی کنید. زمان پیامک باید در آینده باشد."}
        },modifier=Modifier.weight(1f).heightIn(min=50.dp),shape=RoundedCornerShape(14.dp),
            colors=ButtonDefaults.buttonColors(orange,navy)){Text("ذخیره",fontWeight=FontWeight.Bold)}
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
    revision.intValue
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
    Fold("نمایش و صدا"){
    Strip {
        Btn("تاریک",p.optBoolean("dark",isSystemInDarkTheme())){db.put("prefs",p.put("dark",!p.optBoolean("dark",(c.resources.configuration.uiMode and 48)==32)))}
        Btn("نمای ساده",p.optBoolean("big")){db.put("prefs",p.put("big",!p.optBoolean("big")))}
        Btn("صدای زنگ"){tone.launch(arrayOf("audio/*"))}
    }
    }
    Fold("ارسال پیامک"){
    Btn("مجوز تلفن و ارسال پیامک"){grant.launch(arrayOf("android.permission.READ_PHONE_STATE","android.permission.SEND_SMS"))}
    var number by remember {mutableStateOf("")}
    var sim by remember {mutableIntStateOf(-1)}
    Field("شمارهٔ خودم",number){number=it}
    Sim(sim){sim=it}
    Btn("ارسال پیامک آزمایشی به خودم"){
        if(number.latin().matches(Regex("[+]?[0-9]{5,15}")))db.send(J().put("id","test").put("due",now()).put("sim",sim).put("to",number.latin()).put("msg","آزمایش سر وقت"))
    }
    }
    val out=rememberLauncherForActivityResult(CreateDocument("application/json")){uri->if(uri!=null)runCatching {
        c.contentResolver.openOutputStream(uri)!!.bufferedWriter().use {it.write(JSONArray(db.all("")).toString())};c.note("ذخیره شد")
    }.onFailure {c.note("خطای ذخیره")}}
    var restore by remember {mutableStateOf<String?>(null)}
    val input=rememberLauncherForActivityResult(OpenDocument()){uri->if(uri!=null)runCatching {
        restore=c.contentResolver.openInputStream(uri)!!.bufferedReader().use {it.readText()}
    }.onFailure {c.note("خطای خواندن")}}
    Fold("نسخهٔ پشتیبان"){
    Text("فایل شامل اطلاعات شخصی و پیامک‌های خروجی است. آن را در محل امن نگه دارید. بازیابی اطلاعات فعلی را جایگزین می‌کند و ارسال خودکار را تا ویرایش و ذخیرهٔ دوبارهٔ هر کار متوقف می‌کند.")
    Strip {Btn("ذخیره"){out.launch("sar-vaght.json")};Btn("بازیابی"){input.launch(arrayOf("application/json"))}}
    }
    restore?.let {data->Ask("اطلاعات فعلی جایگزین شود؟",{restore=null}){runCatching {db.restore(data);c.stopService(Intent(c,Sound::class.java));c.note("بازیابی شد")}.onFailure {c.note("فایل نامعتبر")}}}
}
