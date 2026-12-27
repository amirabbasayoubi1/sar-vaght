package ir.sarvaght

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.*

val months = "فروردین اردیبهشت خرداد تیر مرداد شهریور مهر آبان آذر دی بهمن اسفند".split(" ")
val weekdays = listOf("دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه","شنبه","یکشنبه")
fun Solar.pretty() = "${weekdays[date().dayOfWeek.value-1]}، $d ${months[m-1]} $y".fa()
fun Long.rials() = String.format(Locale.US,"%,d",this).replace(',', '٬').fa()+" ریال"

@Composable fun Glyph(index:Int) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val u = size.width/24
        val line = Stroke(1.9f*u,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun segment(x:Int,y:Int,a:Int,b:Int) =
            drawLine(tint,Offset(x*u,y*u),Offset(a*u,b*u),line.width,StrokeCap.Round)
        when(index){
            0 -> {
                drawRoundRect(tint,Offset(3*u,4*u),Size(18*u,17*u),CornerRadius(4*u),line)
                segment(8,2,8,6);segment(16,2,16,6);segment(8,13,11,16);segment(11,16,16,10)
            }
            1 -> {
                drawRoundRect(tint,Offset(2*u,6*u),Size(19*u,14*u),CornerRadius(3*u),line)
                segment(4,6,16,3);segment(16,3,17,6)
                drawRoundRect(tint,Offset(14*u,11*u),Size(8*u,5*u),CornerRadius(2*u),line)
            }
            2 -> for(i in 0..2){
                val y=5+7*i
                val x=if(i==1)15 else 8
                segment(3,y,x-3,y);segment(x+3,y,21,y)
                drawCircle(tint,2.6f*u,Offset(x*u,y*u),style=line)
            }
            3 -> {segment(5,12,19,12);segment(12,5,12,19)}
            4 -> {segment(7,10,12,15);segment(12,15,17,10)}
            else -> {segment(7,14,12,9);segment(12,9,17,14)}
        }
    }
}

@Composable fun Banner(heading:String,caption:String,amount:String?=null,detail:String?=null) {
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xff294878),navy)),
        RoundedCornerShape(24.dp)).padding(20.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text(heading.fa(),color=Color(0xffffbe8a),style=MaterialTheme.typography.titleMedium)
            Text((amount?:caption).fa(),color=Color.White,fontSize=21.sp,lineHeight=31.sp,fontWeight=FontWeight.Bold)
            if(detail!=null)Text(detail.fa(),maxLines=2,overflow=TextOverflow.Ellipsis,color=Color.White,style=MaterialTheme.typography.bodyMedium)
            if(amount!=null)Text(caption.fa(),color=Color(0xffd9e5fc),style=MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(8.dp))
        if(amount==null)AnalogClock(Modifier.size(84.dp))
        else Canvas(Modifier.size(68.dp)){
            val r=size.minDimension/2
            drawCircle(Color.White.copy(.10f))
            for(i in 0..3){
                val h=r*listOf(.62f,1.0f,.83f,1.34f)[i]
                drawRoundRect(if(i==3)orange else Color.White.copy(.8f),
                    Offset(r*(.38f+.35f*i),1.6f*r-h),Size(.2f*r,h),CornerRadius(.1f*r))
            }
        }
    }
}

@Composable fun AnalogClock(modifier:Modifier) {
    var time by remember {mutableStateOf(java.time.LocalTime.now())}
    LaunchedEffect(Unit){
        while(true){
            time=java.time.LocalTime.now()
            delay(1000-System.currentTimeMillis()%1000)
        }
    }
    Canvas(modifier){
        val r=size.minDimension/2
        fun point(turn:Float,length:Float):Offset {
            val a=turn*2*PI-PI/2
            return center+Offset(cos(a).toFloat(),sin(a).toFloat())*(r*length)
        }
        fun hand(turn:Float,length:Float,width:Float,color:Color,tail:Float=0f) =
            drawLine(color,point(turn,-tail),point(turn,length),r*width,StrokeCap.Round)
        drawCircle(Color.White)
        drawCircle(orange,r*.97f,style=Stroke(r*.05f))
        for(i in 0 until 60){
            val big=i%5==0
            drawLine(navy.copy(if(big).9f else .25f),point(i/60f,if(big).76f else .83f),point(i/60f,.87f),
                r*(if(big).045f else .018f),StrokeCap.Round)
        }
        val minute=time.minute+time.second/60f
        hand((time.hour%12+minute/60f)/12f,.46f,.095f,navy)
        hand(minute/60f,.68f,.065f,navy)
        hand(time.second/60f,.74f,.025f,orange,.18f)
        drawCircle(orange,r*.08f)
        drawCircle(Color.White,r*.03f)
    }
}

@Composable fun EmptyState(title:String,hint:String){
    Column(Modifier.fillMaxWidth().padding(vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(7.dp)){
        Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        Text(hint,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable fun Calendar(d:Solar,tasks:List<org.json.JSONObject>,change:(Solar)->Unit){
    val first=d.copy(d=1)
    val start=(first.date().dayOfWeek.value+1)%7
    val today=day()
    val marked=tasks.map {day(it.due)}.toSet()
    BoxCard {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            TextButton({change(first.shift(-1))},enabled=d.y>1300 || d.m>1){Text("قبلی")}
            Text("${months[d.m-1]}  ${d.y.fa()}",fontWeight=FontWeight.Bold)
            TextButton({change(first.shift(1))},enabled=d.y<1500 || d.m<12){Text("بعدی")}
        }
        Row {listOf("ش","ی","د","س","چ","پ","ج").forEach {
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Text(it,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }}
        repeat((start+length(d.y,d.m)+6)/7){w->Row {
            repeat(7){i->
                val n=w*7+i-start+1
                if(n !in 1..length(d.y,d.m))Spacer(Modifier.weight(1f))
                else {
                    val date=d.copy(d=n)
                    val selected=date==d
                    Box(Modifier.weight(1f).heightIn(min=39.dp)
                        .background(if(selected)orange else Color.Transparent,CircleShape)
                        .then(if(date==today)Modifier.border(1.dp,orange,CircleShape) else Modifier)
                        .clickable {change(date)},contentAlignment=Alignment.Center){
                        Text(n.fa(),color=if(selected)navy else LocalContentColor.current)
                        if(date in marked)Spacer(Modifier.align(Alignment.BottomCenter).padding(bottom=3.dp)
                            .size(5.dp).background(if(selected)navy else orange,CircleShape))
                    }
                }
            }
        }}
        TextButton({change(today)}){Text("بازگشت به امروز")}
    }
}

@Composable fun TaskHeader(title:String,due:Long,expanded:Boolean,toggle:()->Unit){
    val late=due in 1 until now()
    Row(Modifier.fillMaxWidth().clickable(onClick=toggle).padding(vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        if(due>0)Surface(shape=RoundedCornerShape(14.dp),color=if(late)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer){
            Text(clock(due).fa(),Modifier.padding(10.dp),fontWeight=FontWeight.Bold)
        }
        Column(Modifier.weight(1f)){
            Text(title.fa(),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,
                maxLines=if(expanded)Int.MAX_VALUE else 2,overflow=TextOverflow.Ellipsis)
            Text(when {due==0L->"تسویه شد";late->"عقب‌افتاده • "+day(due).fa();else->day(due).pretty()},
                color=if(late)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style=MaterialTheme.typography.bodyMedium)
        }
        Glyph(if(expanded)5 else 4)
    }
}

@Composable fun WeekStrip(today:Solar,tasks:List<org.json.JSONObject>,select:(Solar)->Unit){
    val start=today.date().minusDays((today.date().dayOfWeek.value+1L)%7)
    val counts=tasks.groupingBy { day(it.due) }.eachCount()
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(20.dp))
        .padding(6.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
        listOf("ش","ی","د","س","چ","پ","ج").forEachIndexed {i,label->
            val date=solar(start.plusDays(i.toLong()))
            val count=counts[date]?:0
            val active=date==today
            val ink=if(active)Color.White else MaterialTheme.colorScheme.onSurface
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                .background(if(active)navy else Color.Transparent)
                .clickable {select(date)}
                .clearAndSetSemantics {
                    contentDescription=date.pretty()+"، "+count.fa()+" یادآور"
                    onClick("مشاهدهٔ روز"){select(date);true}
                }.padding(vertical=8.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(label,color=if(active)orange else MaterialTheme.colorScheme.onSurfaceVariant,
                    style=MaterialTheme.typography.bodySmall)
                Text(date.d.fa(),color=ink,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(5.dp).background(if(count>0)orange else Color.Transparent,CircleShape))
            }
        }
    }
}

@Composable fun TaskTags(priority:String, category:String){
    if(priority.isBlank() && category.isBlank())return
    val colors=MaterialTheme.colorScheme
    val urgent=priority=="بالا"
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
        if(priority.isNotBlank())Surface(
            shape=RoundedCornerShape(10.dp),
            color=if(urgent)colors.errorContainer else colors.secondaryContainer,
            contentColor=if(urgent)colors.onErrorContainer else colors.onSecondaryContainer
        ){
            Text("اولویت $priority".fa(),Modifier.padding(horizontal=10.dp,vertical=4.dp),
                style=MaterialTheme.typography.labelLarge)
        }
        if(category.isNotBlank())Text(category.fa(),color=colors.onSurfaceVariant,
            style=MaterialTheme.typography.labelLarge)
    }
}
