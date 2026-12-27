package ir.sarvaght

import java.time.*

fun String.latin()=map { it.digitToIntOrNull()?.let { d->'0'+d } ?: it }.joinToString("")
fun Any.fa()=toString().map { if(it in '0'..'9') '۰'+(it-'0') else it }.joinToString("")
fun now()=System.currentTimeMillis()
fun yearStart(y:Int):Long {
    require(y in 1300..1501)
    val leaps=listOf(1,5,9,13,17,22,26,30)
    fun days(n:Int)=365L*n+n/33*8+leaps.count { it<=n%33 }
    return LocalDate.of(2021,3,21).toEpochDay()+days(y-1)-days(1399)
}
fun length(y:Int,m:Int)=when(m){
    in 1..6 -> 31
    in 7..11 -> 30
    12 -> (yearStart(y+1)-yearStart(y)-336).toInt()
    else -> error("ماه نادرست")
}
data class Solar(val y:Int,val m:Int,val d:Int){
    init { require(y in 1300..1500 && d in 1..length(y,m)) }
    fun date()=LocalDate.ofEpochDay(yearStart(y)+(1 until m).sumOf { length(y,it) }+d-1)
    fun shift(n:Int,anchor:Int=d):Solar {
        val t=y*12+m-1+n
        return Solar(t/12,t%12+1,minOf(anchor,length(t/12,t%12+1)))
    }
    override fun toString()="$y/${m.pad()}/${d.pad()}"
}
fun Int.pad()=toString().padStart(2,'0')
fun solar(date:LocalDate):Solar {
    var y=date.year-621
    if(date.toEpochDay()<yearStart(y)) y--
    var d=(date.toEpochDay()-yearStart(y)).toInt()+1
    var m=1
    while(d>length(y,m)) d-=length(y,m++)
    return Solar(y,m,d)
}
fun local(t:Long)=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
fun day(t:Long=now())=solar(local(t).toLocalDate())
fun clock(t:Long)=local(t).toLocalTime().toString().take(5)
fun stamp(date:String,time:String):Long {
    val (y,m,d)=date.latin().split("/").map(String::toInt)
    return Solar(y,m,d).date().atTime(LocalTime.parse(time.latin())).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
fun advance(t:Long,unit:Int,n:Int,anchor:Int):Long {
    if(unit==0)return 0
    if(unit<=2)return local(t).plusDays(n.toLong()*(if(unit==2)7 else 1)).toInstant().toEpochMilli()
    return stamp(day(t).shift(n*(if(unit==4)12 else 1),anchor).toString(),clock(t))
}
private val secretPattern=Regex("رمز|تایید|تأیید|کد|otp|passcode|password|verification|security code|login code|یکبار مصرف",RegexOption.IGNORE_CASE)
fun sensitiveSms(body:String)=secretPattern.containsMatchIn(body.replace('ي','ی').replace('ك','ک').replace("‌",""))
fun withdrawal(text:String):Long? {
    val s=text.latin().replace(Regex("[,٬،]"),"").replace('ي','ی').replace('ك','ک')
    if(sensitiveSms(s) || "واریز" in s)return null
    val m=Regex("""(?m)(?:برداشت|خرید|کسر|^[ \t]*[-−])\s*(?:مبلغ)?\s*[:：-]?\s*(\d+)\s*(ریال|تومان)?""").find(s)?:return null
    return m.groupValues[1].toLongOrNull()?.takeIf { it in 1..Long.MAX_VALUE/10 }?.times(if(m.groupValues[2]=="تومان")10 else 1)
}
fun canPay(paid:Int,total:Int,seen:Boolean)=!seen && paid in 0 until total
