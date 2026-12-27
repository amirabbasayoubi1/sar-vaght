package ir.sarvaght

import android.Manifest
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import android.provider.Settings
import android.os.Build
import android.net.Uri
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

data class Sender(val address:String, var messages:Int=0, var withdrawals:Int=0, var bank:Boolean=false) {
    fun count(body:String, recent:Boolean) {
        val debit = withdrawal(body)!=null
        if(debit || "مانده" in body || "واریز" in body || "واريز" in body) bank=true
        if(recent){
            messages++
            if(debit) withdrawals++
        }
    }
}

fun bankNames(value:String) = value.split(",","،").map {it.trim()}.filter {it.isNotEmpty()}.distinct()

fun List<Sender>.matching(chosen:List<String>, everyone:Boolean, query:String):List<Sender> {
    val selected=chosen.toSet()
    val term=query.trim().latin()
    return filter { (everyone || it.bank) && it.address !in selected &&
        it.address.latin().contains(term,ignoreCase=true) }
}

private suspend fun Store.senders():List<Sender> = withContext(Dispatchers.IO) {
    val found=LinkedHashMap<String,Sender>()
    val time=now()
    val month=time-30L*86400000
    val cursor=c.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,arrayOf("address","body","date"),
        "date>=?",arrayOf((time-180L*86400000).toString()),"date DESC") ?: error("Inbox unavailable")
    cursor.use {r->
        while(r.moveToNext()){
            ensureActive()
            val address=r.getString(0)?.trim()?.takeIf {it.isNotEmpty()} ?: continue
            found.getOrPut(address){Sender(address)}.count(r.getString(1).orEmpty(),r.getLong(2)>=month)
        }
    }
    found.values.sortedByDescending {it.bank}
}

@Composable fun BankPicker(db:Store) {
    revision.intValue
    val c=db.c
    val scope=rememberCoroutineScope()
    val chosen=bankNames(db.get("prefs").s("bank"))
    var adding by remember {mutableStateOf(false)}
    var naming by remember {mutableStateOf<String?>(null)}
    var removing by remember {mutableStateOf<String?>(null)}
    var list by remember {mutableStateOf<List<Sender>?>(null)}
    var busy by remember {mutableStateOf(false)}
    var warning by remember {mutableStateOf("")}
    var query by remember {mutableStateOf("")}
    var everyone by remember {mutableStateOf(false)}
    fun granted(p:String)=c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    fun load(){
        if(busy)return
        busy=true
        warning=""
        scope.launch {
            try { list=db.senders() }
            catch(e:CancellationException){ throw e }
            catch(e:Exception){ warning="خواندن صندوق ممکن نشد. سرشماره را دستی وارد کن." }
            finally { busy=false }
        }
    }
    val read=rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()){
        if(it)load() else warning="دسترسی داده نشد. می‌توانی سرشماره را دستی وارد کنی."
    }
    val receive=rememberLauncherForActivityResult(RequestMultiplePermissions()){revision.intValue++}
    fun settings(action:String=Settings.ACTION_APPLICATION_DETAILS_SETTINGS){
        runCatching {c.startActivity(Intent(action,Uri.parse("package:"+c.packageName)))}
            .onFailure {c.note("از تنظیمات گوشی اقدام کن")}
    }
    androidx.activity.compose.BackHandler(adding || naming!=null){
        adding=false
        list=null
        naming=null
    }
    if(!adding && naming==null)BoxCard {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("سرشماره‌ها",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Btn("افزودن",true){query="";warning="";everyone=false;adding=true}
        }
        if(chosen.isEmpty())Text("سرشمارهٔ بانک را بنویس یا از پیامک‌ها انتخاب کن. فقط پیام‌های بعد از ثبت بررسی می‌شوند.",
            color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
        chosen.forEach {address->
            HorizontalDivider()
            val name=db.senderName(address)
            Row(Modifier.fillMaxWidth().clickable {naming=address}.padding(vertical=8.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Surface(shape=CircleShape,color=MaterialTheme.colorScheme.secondaryContainer){
                    Box(Modifier.size(42.dp),contentAlignment=Alignment.Center){Text(name.take(1),fontWeight=FontWeight.Bold)}
                }
                Column(Modifier.weight(1f)){
                    Text(name,fontWeight=FontWeight.Bold)
                    if(name!=address)Text(address,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("ویرایش",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    if(!adding && naming==null && chosen.isNotEmpty()){
        val sms=granted(Manifest.permission.RECEIVE_SMS)
        val manager=c.getSystemService(android.app.NotificationManager::class.java)!!
        val notifications=manager.areNotificationsEnabled() &&
            manager.getNotificationChannel("sms")?.importance!=android.app.NotificationManager.IMPORTANCE_NONE
        val popup=Settings.canDrawOverlays(c)
        Fold("دریافت و اعلان‌ها",!sms || !notifications){
            @Composable fun setting(label:String,active:Boolean,click:()->Unit){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                    TextButton(click){Text(if(active)"فعال" else "فعال‌سازی",
                        color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)}
                }
            }
            setting("دریافت پیامک",sms){
                if(sms)settings() else receive.launch(arrayOf(Manifest.permission.RECEIVE_SMS))
            }
            setting("اعلان پیام جدید",notifications){
                if(Build.VERSION.SDK_INT>=33 && !granted(Manifest.permission.POST_NOTIFICATIONS))
                    receive.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                else settings()
            }
            setting("پنجرهٔ شناور",popup){settings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)}
            Text("پنجره اختیاری است. اگر مجوزها را قبلاً رد کردی، از تنظیمات گوشی تغییرشان بده.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton({settings()}){Text("تنظیمات گوشی")}
        }
    }
    if(adding){
        val all=list.orEmpty()
        val shown=remember(list,chosen,everyone,query){all.matching(chosen,everyone,query)}
        val typed=query.trim().latin()
        val valid=typed.isNotEmpty() && typed.length<=64 && typed.none {it in ",،\r\n"} && typed !in chosen
        fun select(value:String){naming=value;adding=false;list=null}
        fun close(){adding=false;list=null}
        BoxCard {
                Text("افزودن سرشماره",fontWeight=FontWeight.Bold)

                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),maxLines=1,
                    label={Text("شماره یا نام فرستنده")},shape=RoundedCornerShape(14.dp))
                if(typed in chosen)Text("این سرشماره قبلاً ثبت شده است.")
                if(typed.isNotBlank() && !valid && typed !in chosen)Text("هر بار یک سرشماره تا ۶۴ نویسه بنویس.")
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                else if(list==null){
                    Text("برای پیشنهاد بانک‌ها پیامک‌های ۱۸۰ روز اخیر فقط روی گوشی بررسی می‌شوند. تراکنش‌های قدیمی وارد نمی‌شوند.",
                        style=MaterialTheme.typography.bodyMedium)
                    TextButton({if(granted(Manifest.permission.READ_SMS))load() else read.launch(Manifest.permission.READ_SMS)}){
                        Text("انتخاب از پیامک‌ها")
                    }
                    if(warning.isNotEmpty())Text(warning,color=MaterialTheme.colorScheme.error)
                }else{
                    Chips(listOf("بانک‌ها","همه"),if(everyone)1 else 0){everyone=it==1}
                    if(shown.isEmpty())Text("فرستنده‌ای پیدا نشد.")
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max=290.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        items(shown,key={it.address}) {x->
                            Surface(onClick={select(x.address)},shape=RoundedCornerShape(12.dp),
                                color=MaterialTheme.colorScheme.secondaryContainer){
                                Column(Modifier.fillMaxWidth().padding(12.dp)){
                                    Text(x.address,fontWeight=FontWeight.Bold)
                                    Text("۳۰ روز اخیر • ${x.messages} پیامک، ${x.withdrawals} برداشت".fa(),
                                        style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Button({select(typed)},enabled=valid){Text("ادامه")}
                TextButton({close()}){Text("لغو")}
            }
        }
    }
    naming?.let {address->
        var name by remember(address){mutableStateOf(db.get("prefs").optJSONObject("names")?.optString(address).orEmpty())}
        BoxCard {
                Text("نام نمایشی",fontWeight=FontWeight.Bold)

                Text(address,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(name,{name=it.take(48)},Modifier.fillMaxWidth(),maxLines=1,
                    label={Text("مثلاً بانک ملت")},shape=RoundedCornerShape(14.dp))
                if(address in chosen)TextButton({removing=address}){Text("حذف سرشماره",color=MaterialTheme.colorScheme.error)}
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Btn("ذخیره",true){db.saveSender(address,name);naming=null}
                TextButton({naming=null}){Text("لغو")}
            }
        }
    }
    removing?.let {address->
        Ask("دریافت پیام‌های «${db.senderName(address)}» متوقف شود؟ سوابق قبلی باقی می‌مانند.",{removing=null}){
            db.removeSender(address);naming=null
        }
    }
}
