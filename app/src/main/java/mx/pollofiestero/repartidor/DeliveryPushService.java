package mx.pollofiestero.repartidor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

public final class DeliveryPushService extends FirebaseMessagingService {
    private static final String CHANNEL="reparto_piloto", PREFS="avisos_piloto";
    static void createChannel(Context ctx) {
        NotificationManager mgr=ctx.getSystemService(NotificationManager.class);
        NotificationChannel c=new NotificationChannel(CHANNEL,"Pedidos de reparto",NotificationManager.IMPORTANCE_HIGH);
        c.setDescription("Nuevos pedidos y pedidos listos para recoger");
        c.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        mgr.createNotificationChannel(c);
    }
    static boolean mayNotify(Context ctx) {
        NotificationManager m=ctx.getSystemService(NotificationManager.class);
        NotificationChannel c=m.getNotificationChannel(CHANNEL);
        return (Build.VERSION.SDK_INT<33||ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
            &&m.areNotificationsEnabled()&&(c==null||c.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static void saveConsent(Context ctx,String uid) {
        ctx.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("consentUid",uid).apply();
    }
    static void clearConsent(Context ctx) {
        ctx.getSharedPreferences(PREFS,MODE_PRIVATE).edit().remove("consentUid").apply();
        ctx.getSystemService(NotificationManager.class).cancelAll();
    }
    @Override public void onMessageReceived(RemoteMessage msg) {
        if(!mayNotify(this))return;
        var user=FirebaseAuth.getInstance().getCurrentUser();
        SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        if(user==null||!user.getUid().equals(prefs.getString("consentUid",null)))return;
        boolean operativo=user.getUid().equals(getSharedPreferences("canal_reparto",MODE_PRIVATE).getString("operativoUid",null));
        PushNotice notice=PushNotice.fromData(msg.getData(),user.getUid(),operativo);
        if(!operativo&&notice==null&&msg.getNotification()!=null&&PushNotice.TEST_TITLE.equals(msg.getNotification().getTitle())){
            notice=new PushNotice("prueba:"+msg.getMessageId(),PushNotice.TEST_TITLE,"Repartidor recibió el aviso.");
        }
        if(notice==null)return;
        String key="seen:"+notice.id();
        long now=System.currentTimeMillis();
        if(prefs.contains(key))return;
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_aviso).setContentTitle(notice.title()).setContentText(notice.text())
            .setAutoCancel(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_MESSAGE).setContentIntent(open).build();
        getSystemService(NotificationManager.class).notify(notice.id(),1,n);
        SharedPreferences.Editor save=prefs.edit().putLong(key,now);
        for(Map.Entry<String,?> item:prefs.getAll().entrySet()){
            if(item.getKey().startsWith("seen:")&&item.getValue() instanceof Long stamp&&
                (stamp<now-7L*24*60*60*1000||stamp>now))save.remove(item.getKey());
        }
        save.apply();
    }
}
