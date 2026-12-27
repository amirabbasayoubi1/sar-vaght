package ir.sarvaght

import android.Manifest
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
    var list by remember {mutableStateOf<List<Sender>?>(null)}
    var busy by remember {mutableStateOf(false)}
    var result by remember {mutableStateOf("")}
    val chosen=bankNames(db.get("prefs").s("bank"))
    fun save(names:List<String>){
        db.put("prefs",db.get("prefs").put("bank",names.joinToString(",")))
    }
    fun scan(sender:Sender?=null){
        if(busy)return
        busy=true
        result=""
        scope.launch {
            try {
                if(sender==null) list=db.senders()
                else {
                    val added=db.readInbox(listOf(sender.address))
                    result="${sender.address} • $added برداشت جدید در ۳۰ روز اخیر"
                    if(sender.messages>0 && sender.withdrawals==0)
                        result+="\nبرداشتی تشخیص داده نشد. ممکن است قالب پیامک متفاوت باشد."
                }
            } catch(e:CancellationException){ throw e }
            catch(e:Exception){ result="خواندن پیامک‌ها ممکن نشد. مجوز خواندن پیامک را بررسی کنید." }
            finally {busy=false}
        }
    }
    val grant=rememberLauncherForActivityResult(RequestMultiplePermissions()){granted->
        if(granted[Manifest.permission.READ_SMS]==true)scan()
        else result="دسترسی به پیامک داده نشد. از تنظیمات گوشی مجوز را فعال کنید."
    }
    Text("انتخاب بانک، فرستنده‌های ۱۸۰ روز اخیر را روی گوشی بررسی می‌کند. با انتخاب هر فرستنده، برداشت‌های ۳۰ روز اخیر آن وارد می‌شود.",
        style=MaterialTheme.typography.bodyMedium)
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    else Btn("انتخاب بانک از پیامک‌ها",true){
        grant.launch(arrayOf(Manifest.permission.RECEIVE_SMS,Manifest.permission.READ_SMS))
    }
    if(chosen.isNotEmpty() && c.checkSelfPermission(Manifest.permission.RECEIVE_SMS)!=PackageManager.PERMISSION_GRANTED)
        Text("برای دریافت برداشت‌های جدید، مجوز دریافت پیامک لازم است.",color=MaterialTheme.colorScheme.error)
    chosen.forEach {a->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("✓ $a",Modifier.weight(1f))
        TextButton({save(chosen-a);result=""},enabled=!busy){Text("حذف")}
    }}
    if(result.isNotEmpty())Text(result.fa())
    list?.let {all->
        var query by remember {mutableStateOf("")}
        var everyone by remember {mutableStateOf(false)}
        val shown=remember(all,chosen,everyone,query){all.matching(chosen,everyone,query)}
        AlertDialog(onDismissRequest={list=null},title={Text("انتخاب فرستندهٔ بانک")},
            text={
                LazyColumn(Modifier.fillMaxWidth().heightIn(max=440.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    item { Field("جست‌وجوی نام یا شماره",query){query=it} }
                    if(shown.isEmpty())item {Text("فرستنده‌ای پیدا نشد.")}
                    items(shown,key={it.address}) {x->
                        Surface(onClick={
                            save(chosen+x.address)
                            list=null
                            scan(x)
                        },shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.secondaryContainer){
                            Column(Modifier.fillMaxWidth().padding(12.dp)){
                                Text(x.address,fontWeight=FontWeight.Bold)
                                Text("۳۰ روز اخیر • ${x.messages} پیامک، ${x.withdrawals} برداشت".fa(),
                                    style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton={TextButton({everyone=!everyone}){Text(if(everyone)"فقط بانک‌ها" else "همهٔ فرستنده‌ها")}},
            dismissButton={TextButton({list=null}){Text("بستن")}})
    }
}
