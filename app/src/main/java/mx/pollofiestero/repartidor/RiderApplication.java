package mx.pollofiestero.repartidor;

import android.app.Application;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Without a deployment asset, the CI build stays unaffiliated. */
public final class RiderApplication extends Application {
    @Override public void onCreate(){
        super.onCreate();
        if(!FirebaseApp.getApps(this).isEmpty())return;
        try(InputStream in=getAssets().open("repartidor-config.json")){
            java.io.ByteArrayOutputStream buffer=new java.io.ByteArrayOutputStream();
            byte[] chunk=new byte[512];
            for(int n;(n=in.read(chunk))!=-1;){
                if(buffer.size()+n>4096)return;
                buffer.write(chunk,0,n);
            }
            JSONObject cfg=new JSONObject(new String(buffer.toByteArray(),StandardCharsets.UTF_8));
            if(!"pollofiesterorepartidor".equals(cfg.getString("projectId")))return;
            FirebaseOptions options=new FirebaseOptions.Builder()
                .setProjectId(cfg.getString("projectId")).setApiKey(cfg.getString("apiKey"))
                .setApplicationId(cfg.getString("appId")).setGcmSenderId(cfg.getString("senderId"))
                .build();
            FirebaseApp.initializeApp(this,options);
        }catch(Exception ignored){
            // Leave missing or invalid deployments safely unaffiliated.
        }
    }
}
