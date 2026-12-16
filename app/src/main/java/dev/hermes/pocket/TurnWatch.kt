package dev.hermes.pocket

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

// Only a user-started turn is watched. The socket stays owned by Pocket.
// Never copy tool arguments, prompts, note names or message text into notifications.
class TurnWatch:Service(){
    companion object {
        private val request=MutableStateFlow("")
        private const val LIVE=41
        private const val REVIEW=42
        fun allowed(c:Context)= (Build.VERSION.SDK_INT<33 ||
            c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) &&
            c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        fun begin(c:Context):Boolean {
            if(!allowed(c)) return false
            request.value="working"
            return runCatching { c.startForegroundService(Intent(c,TurnWatch::class.java))!=null }.getOrDefault(false)
        }
        fun display(kind:String){request.value=kind}
        fun end(){ request.value="" }
    }
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private val manager by lazy { getSystemService(NotificationManager::class.java) }
    private fun notice(channel:String,title:String,detail:String)=Notification.Builder(this,channel)
        .setSmallIcon(R.drawable.ic_watch).setContentTitle(title).setContentText(detail)
        .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(channel=="active_turn")
        .setContentIntent(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction("dev.hermes.pocket.OPEN_TURN"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .build()
    override fun onCreate(){
        super.onCreate()
        manager.createNotificationChannel(NotificationChannel("active_turn","Active request",NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel("turn_review","Approvals and questions",NotificationManager.IMPORTANCE_HIGH))
        startForeground(LIVE,notice("active_turn","Hermes is working","Watching this request for approvals"))
        scope.launch {
            request.collect { kind ->
                when(kind){
                    "" -> stopSelf()
                    "approval","clarify" -> if(allowed(this@TurnWatch)) {
                        val title=if(kind=="approval") "Hermes needs approval" else "Hermes has a question"
                        manager.notify(REVIEW,notice("turn_review",title,"Open Pocket to review this request"))
                    }
                    else -> manager.cancel(REVIEW)
                }
            }
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int)=START_NOT_STICKY
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onDestroy(){
        scope.cancel()
        manager.cancel(REVIEW)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onTimeout(startId:Int,fgsType:Int){ stopSelf() }
}
