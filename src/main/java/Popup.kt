package ir.sarvaght

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Keep message text out of notifications and skip authentication messages.
fun Context.announce(name:String,sender:String,body:String,time:Long){
    if(sensitiveSms(body))return
    val id=(sender+time).hashCode()
    val intent=Intent(this,Popup::class.java).setData(Uri.fromParts("sarsms",id.toString(),null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra("sender",sender).putExtra("body",body).putExtra("time",time).putExtra("id",id)
    val open=PendingIntent.getActivity(this,id,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val manager=service<NotificationManager>()
    manager.createNotificationChannel(NotificationChannel("sms","پیامک سرشماره‌ها",NotificationManager.IMPORTANCE_HIGH))
    if(manager.areNotificationsEnabled() && (android.os.Build.VERSION.SDK_INT<33 ||
        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED))
        manager.notify("bank",id,Notification.Builder(this,"sms").setSmallIcon(android.R.drawable.ic_dialog_email)
        .setContentTitle(name).setContentText("پیام جدید • برای بررسی لمس کن")
        .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build())
    if(Settings.canDrawOverlays(this) && !service<android.app.KeyguardManager>().isDeviceLocked && service<android.os.PowerManager>().isInteractive)runCatching {startActivity(intent)}
}

class Popup:ComponentActivity(){
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        val db=Store(this)
        val sender=intent.getStringExtra("sender").orEmpty()
        val body=intent.getStringExtra("body").orEmpty()
        val time=intent.getLongExtra("time",0)
        service<NotificationManager>().cancel("bank",intent.getIntExtra("id",0))
        if(sender !in bankNames(db.get("prefs").s("bank")) || sensitiveSms(body)){
            finish()
            return
        }
        setContent {
            revision.intValue
            var confirm by remember {mutableStateOf<Pair<String,()->Unit>?>(null)}
            val record=withdrawal(body)?.let {db.get("b:$sender:$time:$it")}
                ?.takeIf {it.length()>0 && !it.optBoolean("used")}
            val wasPending=remember {record!=null}
            if(wasPending && record==null)LaunchedEffect(Unit){finish()}
            val loans=db.all("t:").filter {it.loan}.sortedBy {it.due}
            Theme {
                AlertDialog(onDismissRequest={finish()},
                    title={Text(db.senderName(sender))},
                    text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        var reveal by remember {mutableStateOf(false)}
                        TextButton({reveal=!reveal}){Text(if(reveal)"پنهان کردن متن" else "نمایش متن پیامک")}
                        if(reveal)Text(body)
                        if(record!=null){
                            HorizontalDivider()
                            Text("این پول بابت چی بود؟")
                            Assign(db,record,loans){text,yes->confirm=text to yes}
                        }
                    }},
                    confirmButton={TextButton({finish()}){Text("بستن")}})
                confirm?.let {Ask(it.first,{confirm=null},it.second)}
            }
        }
    }
}
