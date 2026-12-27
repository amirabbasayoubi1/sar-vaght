package ir.sarvaght
import android.content.*
import kotlinx.coroutines.*
import android.database.sqlite.SQLiteDatabase
import android.telephony.*
import android.provider.Telephony
import org.json.JSONObject as J
import java.util.UUID
import android.app.PendingIntent
import androidx.compose.runtime.mutableIntStateOf

val revision=mutableIntStateOf(0)
fun J.s(k:String)=optString(k,"")
val J.due get()=optLong("due")
val J.id get()=s("id")
val J.loan get()=optInt("total")>0
fun J.label()="${s("title")} • ${day(due)}  ${clock(due)}".fa()
fun J.offsets()=(s("before").split(",","،").mapNotNull { it.trim().toIntOrNull() }+0).distinct()
class Store(val c:Context){
    companion object { private var database:SQLiteDatabase?=null }
    val db=database?:c.createDeviceProtectedStorageContext().openOrCreateDatabase("local",0,null).also {
        it.execSQL("CREATE TABLE IF NOT EXISTS records(k TEXT PRIMARY KEY,v TEXT NOT NULL)")
        database=it
    }
    fun all(prefix:String)=db.rawQuery("SELECT v FROM records WHERE k LIKE ? ORDER BY rowid DESC",arrayOf("$prefix%")).use {
        buildList { while(it.moveToNext())add(J(it.getString(0))) }
    }
    fun get(k:String)=db.rawQuery("SELECT v FROM records WHERE k=?",arrayOf(k)).use { if(it.moveToFirst())J(it.getString(0)) else J() }
    fun put(k:String,v:J){
        db.execSQL("INSERT OR REPLACE INTO records VALUES(?,?)",arrayOf(k,v.put("id",k).toString()))
        revision.intValue++
    }
    fun remove(k:String){db.delete("records","k=?",arrayOf(k));revision.intValue++}
    fun atomic(block:()->Unit){
        db.beginTransaction()
        try {block();db.setTransactionSuccessful()}finally {db.endTransaction()}
    }
    fun tasks()=all("t:").filter { it.due>0 }.sortedBy { it.due }
    fun save(t:J){
        put(t.id.ifEmpty { "t:"+UUID.randomUUID() },t)
        schedule()
    }
    fun complete(t:J,tx:J?=null){
        val live=get(t.id)
        if(live.due!=t.due || t.due==0L || (tx!=null && get(tx.id).optBoolean("used")))return
        val key="h:${t.id}:${t.due}"
        if(get(key).length()>0)return
        if(tx!=null && all("h:").any {it.s("task")==t.id && it.s("tx").isEmpty() &&
            kotlin.math.abs(it.optLong("time")-tx.optLong("time"))<86400000 &&
            it.optJSONObject("old")?.optLong("amount")==tx.optLong("amount")}) {
            c.note("پرداخت دستی مشابه وجود دارد. آن را به پیامک وصل کنید یا ابتدا پرداخت دستی را برگردانید.")
            return
        }
        atomic {
            put(key,J().put("title",t.label()).put("time",now()).put("task",t.id).put("old",J(t.toString())).put("tx",tx?.id))
            if(tx!=null)put(tx.id,tx.put("used",true))
            val paid=t.optInt("paid")
            if(t.loan && canPay(paid,t.optInt("total"),false))live.put("paid",paid+1)
            val next=if(t.loan && paid+1>=t.optInt("total"))0L else advance(t.due,t.optInt("unit"),t.optInt("step",1),t.optInt("anchor"))
            put(t.id,live.put("due",next).put("snooze",0))
            all("q:").filter {it.s("task")==t.id}.forEach {remove(it.id)}
        }
        if(t.optInt("when")==2 && !t.optBoolean("paused"))send(t)
        schedule()
    }
    fun undo(t:J){
        if(t.id.isBlank())return
        val h=all("h:").firstOrNull {it.s("task")==t.id}?:return
        atomic {
            put(t.id,h.getJSONObject("old"))
            if(h.s("tx").isNotBlank())put(h.s("tx"),get(h.s("tx")).put("used",false))
            remove(h.id)
        }
        schedule()
    }
    fun retry(r:J){
        if(r.s("status")!="ناموفق" || r.optInt("retry")>=1 || r.optInt("parts")>1)return
        put(r.id,r.put("retry",1).put("approved",now()).put("status","در صف"))
        schedule()
    }
    private data class Debit(val sender:String,val time:Long,val amount:Long)

    suspend fun readInbox(senders:List<String> = bankNames(get("prefs").s("bank"))):Int {
        require(senders.isNotEmpty())
        val records=withContext(Dispatchers.IO) {
            val fields=arrayOf("address","body","date","date_sent")
            val cutoff=(now()-30L*86400000).toString()
            val entries=mutableListOf<Debit>()
            for(sender in senders){
                val cursor=c.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,fields,
                    "address=? AND date>=?", arrayOf(sender,cutoff),"date DESC") ?: error("Inbox unavailable")
                cursor.use { rows->
                    while(rows.moveToNext()){
                        ensureActive()
                        if(rows.getString(0)!=sender)continue
                        val amount=withdrawal(rows.getString(1).orEmpty())?:continue
                        entries.add(Debit(sender,rows.getLong(3).takeIf {it>0}?:rows.getLong(2),amount))
                    }
                }
            }
            entries
        }
        return insertDebits(records)
    }

    fun receive(sender:String,body:String,time:Long){
        if(sender !in bankNames(get("prefs").s("bank")))return
        insertDebits(listOf(Debit(sender,time,withdrawal(body)?:return)))
    }

    private fun insertDebits(records:List<Debit>):Int {
        if(records.isEmpty())return 0
        val allowed=bankNames(get("prefs").s("bank")).toSet()
        var added=0
        atomic {
            val index=mutableMapOf<Pair<String,Long>,java.util.TreeSet<Long>>()
            fun times(sender:String,amount:Long)=index.getOrPut(sender to amount){java.util.TreeSet()}
            for(row in all("b:"))times(row.s("sender"),row.optLong("amount")).add(row.optLong("time"))
            for((sender,time,amount) in records){
                if(sender !in allowed || time<=0)continue
                val seen=times(sender,amount)
                if(seen.ceiling(time-4999)?.let {it-time<5000}==true)continue
                put("b:$sender:$time:$amount",J().put("amount",amount).put("time",time).put("sender",sender))
                seen.add(time)
                added++
            }
        }
        return added
    }
    fun enqueue(t:J,late:Boolean=false){
        if(t.s("msg").isBlank())return
        recipients(t).forEach { (number,name)->
            val k="m:${t.id}:${t.due}:$number"
            if(get(k).length()==0)put(k,J().put("number",number).put("body",render(t,name))
                .put("sim",t.optInt("sim",-1)).put("time",now()).put("deadline",t.due)
                .put("status",if(late)"تأیید لازم" else "در صف"))
        }
    }
    fun send(t:J){enqueue(t,now()-t.due>1800000);flush()}
    fun flush(){
        val rows=all("m:")
        var used=rows.filter {now()-it.optLong("sent")<1800000}.sumOf {it.optInt("parts")}
        for(r in rows.reversed().filter {it.s("status")=="در صف"}){
            if(now()-maxOf(r.optLong("approved"),r.optLong("deadline"))>1800000){
                put(r.id,r.put("status","تأیید لازم"));continue
            }
            runCatching {
                val sim=r.optInt("sim",-1)
                val sm=if(sim<0) SmsManager.getDefault() else SmsManager.getSmsManagerForSubscriptionId(sim)
                val parts=sm.divideMessage(r.s("body"))
                require(parts.size in 1..30)
                if(used+parts.size>30)return
                used+=parts.size
                put(r.id,r.put("sent",now()).put("status","نامشخص").put("parts",parts.size))
                fun callbacks(type:String)=ArrayList(parts.indices.map { i->
                    val intent=Intent(c,Events::class.java).setAction(type).setData(android.net.Uri.fromParts("sar",r.id,i.toString())).putExtra("key",r.id).putExtra("i",i)
                    PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                })
                sm.sendMultipartTextMessage(r.s("number"),null,parts,callbacks("sent"),callbacks("delivery"))
            }.onFailure {put(r.id,r.put("status","ناموفق"))}
        }
    }
    fun restore(data:String){
        val list=org.json.JSONArray(data)
        require(list.length()>0 && list.length()<100000)
        atomic {
            db.delete("records",null,null)
            for(i in 0 until list.length()){
                val v=list.getJSONObject(i)
                require(v.id=="prefs" || v.id.substringBefore(":") in setOf("q","t","b","m","e","miss","h"))
                if(v.id.startsWith("q:"))continue
                if(v.id.startsWith("t:"))v.put("paused",true)
                if(v.id.startsWith("h:"))v.optJSONObject("old")?.put("paused",true)
                if(v.id.startsWith("m:") && v.s("status") in listOf("در صف","تأیید لازم"))v.put("status","بازیابی شد")
                if(v.id.startsWith("t:") && v.due>0){
                    day(v.due)
                    v.put("floor",now()).put("snooze",0)
                }
                put(v.id,v)
            }
        }
        schedule()
    }
}
fun recipients(t:J)=t.s("to").split(",","،").map {it.trim()}.filter {it.isNotBlank()}.associate {
    it.substringAfterLast(':').trim().replace(" ","") to it.substringBeforeLast(':',"")
}
fun render(t:J,name:String)=t.s("msg").replace("{نام}",name).replace("{عنوان}",t.s("title"))
    .replace("{تاریخ}",day(t.due).fa()).replace("{ساعت}",clock(t.due).fa())
fun Store.senderName(address:String)=get("prefs").optJSONObject("names")?.optString(address).orEmpty().ifBlank {address}
fun Store.saveSender(address:String,name:String){
    val p=get("prefs")
    val names=p.optJSONObject("names")?:J()
    names.put(address,name.trim())
    put("prefs",p.put("names",names).put("bank",(bankNames(p.s("bank"))+address).distinct().joinToString(",")))
}
fun Store.removeSender(address:String){
    val p=get("prefs")
    p.optJSONObject("names")?.remove(address)
    put("prefs",p.put("bank",(bankNames(p.s("bank"))-address).joinToString(",")))
}
class Bank:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        if(i.action!=Telephony.Sms.Intents.SMS_RECEIVED_ACTION)return
        val parts=Telephony.Sms.Intents.getMessagesFromIntent(i)
        val first=parts.firstOrNull()?:return
        val sender=first.originatingAddress?:""
        val store=Store(c)
        if(sender !in bankNames(store.get("prefs").s("bank")))return
        val body=parts.joinToString(""){it.messageBody.orEmpty()}
        store.receive(sender,body,first.timestampMillis)
        c.announce(store.senderName(sender),sender,body,first.timestampMillis)
    }
}
