package mx.pollofiestero.repartidor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.widget.Toast;
import android.os.Build;
import android.os.Bundle;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int BKG = 0xfffaf4e9, PAPER = 0xfffffdf8, INK = 0xff271e18, SUB = 0xff655348;
    private static final int BRAND = 0xffa5331a, BORDER = 0xffe4d5c7, READY = 0xff245a37, LIGHT_GREEN = 0xffe4f2dd;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private ListenerRegistration listener, todayListener;
    private final android.os.Handler clock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable dayCheck=new Runnable() {
        @Override public void run() {
            if(!showToday||!active)return;
            String now=DeliveredToday.day(System.currentTimeMillis());
            if(!now.equals(todayDay)) openToday();
            else clock.postDelayed(this,30_000);
        }
    };
    private boolean showToday, todayLive;
    private String todayDay="", todayMessage="";
    private final List<DeliveredToday> completed = new ArrayList<>();
    private final List<Delivery> rows = new ArrayList<>();
    private LinearLayout panel;
    private ScrollView scroll;
    private boolean demo, active, live, operativo;
    private long watchEpoch, todayEpoch;
    private android.content.SharedPreferences channelPrefs(){return getSharedPreferences("canal_reparto",MODE_PRIVATE);}
    private void switchChannel(){
        if(!signedIn()||demo)return;
        if(operativo){applyChannel(false);return;}
        String uid=auth.getCurrentUser().getUid();
        db.collection("repartidoresOperativos").document(uid).get(com.google.firebase.firestore.Source.SERVER)
          .addOnCompleteListener(this,t->{
             if(!active||demo||!signedIn()||!uid.equals(auth.getCurrentUser().getUid()))return;
             if(t.isSuccessful()&&t.getResult().exists()&&Boolean.TRUE.equals(t.getResult().getBoolean("enabled")))applyChannel(true);
             else new AlertDialog.Builder(this).setTitle("Reparto real aún no habilitado")
                .setMessage("La bandeja de prueba sigue disponible. La caja real no se mezclará con ella.")
                .setPositiveButton("Cerrar",null).show();
          });
    }
    private void applyChannel(boolean real){
       stopListening();stopToday();operativo=real;rows.clear();completed.clear();selected=null;filter=null;
       live=false;showToday=false;
       channelPrefs().edit().putString("operativoUid",real?auth.getCurrentUser().getUid():null).apply();
       getSystemService(android.app.NotificationManager.class).cancelAll();
       listen();
    }
    private String selected;
    private Delivery.Status filter;
    private String syncMessage = "", currentUid, loginError = "";
    private EditText emailBox;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        DeliveryPushService.createChannel(this);
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);
        if (!FirebaseApp.getApps(this).isEmpty()) {
            auth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();
            db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build());
        }
        operativo=signedIn()&&auth.getCurrentUser().getUid().equals(channelPrefs().getString("operativoUid",null));
        demo = state != null && state.getBoolean("demo");
        if (demo) rows.addAll(Delivery.demo(System.currentTimeMillis()));
        if (state != null && (demo || signedIn())) selected = state.getString("folioActivo");
        showToday = state != null && state.getBoolean("showToday") && (demo || signedIn());
        draw();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("demo", demo);
        if(selected != null) out.putString("folioActivo",selected);
        out.putBoolean("showToday", showToday);
        super.onSaveInstanceState(out);
    }
    @Override protected void onStart() {
        super.onStart();
        active = true;
        if (!demo && signedIn()) listen();
        if (showToday) openToday();
    }
    @Override protected void onStop() {
        active = false;
        // Mantener la vista para Recientes. Al volver, listen() vuelve a validar el folio.
        if (operativo) {
            live = false;
            rows.clear();
        }
        stopListening();
        stopToday();
        super.onStop();
    }
    private boolean signedIn() { return auth != null && auth.getCurrentUser() != null; }
    private void stopListening() { watchEpoch++; if (listener != null) { listener.remove(); listener = null; } }
    private void listen() {
        if (demo || !signedIn() || !active) return;
        stopListening();
        String uid = auth.getCurrentUser().getUid();
        if (!uid.equals(currentUid)) rows.clear();
        currentUid = uid;
        live = false;
        syncMessage = rows.isEmpty() ? "Conectando con caja…" : "Reconectando · verifica antes de salir";
        if(!showToday) draw();
        final boolean real=operativo;
        final long epoch=watchEpoch;
        listener = db.collection(real?"repartoOperativo":"reparto")
            .whereEqualTo("riderUid", uid)
            .whereIn("estado", Arrays.asList("preparando", "listo"))
            .addSnapshotListener(MetadataChanges.INCLUDE, (snap, error) -> {
                if (!active || demo || !signedIn() || epoch!=watchEpoch || real!=operativo || !uid.equals(auth.getCurrentUser().getUid())) return;
                if (error != null || snap == null) {
                    rows.clear(); selected = null; live = false;
                    syncMessage = "No se pudo verificar la bandeja. Revisa la conexión o el acceso.";
                    if(!showToday) draw(); return;
                }
                live = !snap.getMetadata().isFromCache();
                rows.clear();
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    if(real&&(!live||!doc.getId().startsWith("caja-operativa-")))continue;
                    Delivery delivery = Delivery.parse(doc.getId(), doc.getData());
                    if (delivery != null) rows.add(delivery);
                }
                rows.sort(Delivery.ORDER);
                // Un resultado local intermedio no debe cerrar el detalle al
                // volver del marcador. Espera a que la consulta esté confirmada.
                if (live && selected != null && find(selected) == null) selected = null;
                syncMessage = live ? "Conectado con caja" : "Sin confirmar con caja · los datos pueden estar desactualizados";
                if(!showToday) draw();
            });
    }
    private void stopToday() {
        todayEpoch++;
        if(todayListener!=null){todayListener.remove();todayListener=null;}
        clock.removeCallbacks(dayCheck);
    }
    private void leaveToday(){
        stopToday();showToday=false;completed.clear();scroll.scrollTo(0,0);draw();
    }
    private void openToday(){
        if(!demo&&!signedIn())return;
        stopToday(); showToday=true; selected=null; todayLive=false; completed.clear();
        final long now=System.currentTimeMillis();
        final String day=DeliveredToday.day(now); todayDay=day;
        if(demo){
            long earlier=Math.max(now-15*60_000,java.time.LocalDate.parse(day).atStartOfDay(DeliveredToday.ZONE).toInstant().toEpochMilli());
            completed.add(new DeliveredToday("0005",now,2000,0));
            completed.add(new DeliveredToday("0004",earlier,2500,18000));
            todayLive=true;
        }else{
            todayMessage="Consultando entregas de hoy…";
            String uid=auth.getCurrentUser().getUid();
            final boolean real=operativo;
            final long epoch=todayEpoch;
            todayListener=db.collection(real?"resumenOperativo":"resumenPiloto").document(uid).collection("entregas")
                .whereEqualTo("dia",day).addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{
                    if(!active||!showToday||demo||!signedIn()||epoch!=todayEpoch||real!=operativo||!uid.equals(auth.getCurrentUser().getUid())||!day.equals(todayDay))return;
                    if(error!=null||snap==null){
                        completed.clear();todayLive=false;todayMessage="No se pudo confirmar el resumen. Intenta actualizarlo.";draw();return;
                    }
                    todayLive=!snap.getMetadata().isFromCache(); completed.clear();
                    for(DocumentSnapshot doc:snap.getDocuments()){
                        if(real&&!todayLive)continue;
                        DeliveredToday entry=DeliveredToday.parse(doc.getData(),day);
                        if(entry!=null)completed.add(entry);
                    }
                    completed.sort(DeliveredToday.RECENT);
                    todayMessage=todayLive?"Actualizado · hora de Mérida":"Sin confirmar · puede estar desactualizado";
                    draw();
                });
        }
        clock.postDelayed(dayCheck,30_000);
        draw();
    }
    private Delivery find(String id) {
        for (Delivery row : rows) if (row.id().equals(id)) return row;
        return null;
    }
    private void leave() {
        stopListening(); stopToday(); showToday=false; completed.clear();
        if (!demo && signedIn()) {
            DeliveryPushService.clearConsent(this);
            channelPrefs().edit().remove("operativoUid").apply();
            operativo=false;
            com.google.firebase.messaging.FirebaseMessaging messaging=com.google.firebase.messaging.FirebaseMessaging.getInstance();
            messaging.setAutoInitEnabled(false);
            messaging.deleteToken();
            auth.signOut();
        }
        rows.clear(); selected = null; filter = null; loginError = ""; demo = false; currentUid = null;
        draw();
    }
    private void startDemo() {
        stopListening(); stopToday(); showToday=false; completed.clear(); demo = true; selected = null; filter = null;
        rows.clear(); rows.addAll(Delivery.demo(System.currentTimeMillis()));
        draw();
    }
    @Override public void onBackPressed() {
        if (showToday) { leaveToday(); }
        else if (selected != null) { selected = null; draw(); }
        else if (demo) leave();
        else super.onBackPressed();
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int radius, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(radius));
        if (border != 0) shape.setStroke(dp(1), border);
        return shape;
    }
    private RippleDrawable ripple(int color, int border) {
        return new RippleDrawable(ColorStateList.valueOf(0x227b331a), shape(color, 15, border), shape(Color.WHITE, 15, 0));
    }
    private TextView text(String value, int sp, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value); text.setTextSize(sp); text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }
    private TextView put(LinearLayout root, String value, int sp, int color, boolean bold, int top) {
        TextView text = text(value, sp, color, bold);
        add(root, text, top);
        return text;
    }
    private void add(LinearLayout root, View view, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        root.addView(view, params);
    }
    private Button button(String label, boolean primary, Runnable action) {
        Button out = new Button(this);
        out.setAllCaps(false); out.setText(label);
        out.setTextSize(15); out.setTextColor(primary ? Color.WHITE : INK);
        out.setMinHeight(dp(48)); out.setMinimumHeight(dp(48));
        out.setPadding(dp(10), dp(8), dp(10), dp(8));
        out.setBackground(ripple(primary ? BRAND : PAPER, primary ? 0 : BORDER));
        out.setOnClickListener(v -> action.run());
        return out;
    }
    private void draw() {
        final boolean inList = (demo || signedIn()) && selected == null;
        final boolean captureAllowed = demo || signedIn();
        if (!captureAllowed) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);
        }
        int previousY = inList && scroll != null && scroll.getTag() == Boolean.TRUE ? scroll.getScrollY() : 0;
        scroll = new ScrollView(this); scroll.setTag(inList); scroll.setFillViewport(true); scroll.setBackgroundColor(BKG);
        scroll.setClipToPadding(false);
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((v, window) -> {
                android.graphics.Insets e = window.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(e.left, e.top, e.right, e.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(17), dp(18), dp(24));
        scroll.addView(panel);
        setContentView(scroll);
        put(panel, "EL POLLO FIESTERO", 13, BRAND, true, 0).setLetterSpacing(.10f);
        if (!demo && !signedIn()) { home(); return; }
        put(panel, showToday ? "Entregas de hoy" : (selected == null ? "Bandeja de reparto" : "Detalle de reparto"), 30, INK, true, 3);
        if(!demo)put(panel,operativo?"REPARTO REAL":"PILOTO · PEDIDOS FICTICIOS",13,BRAND,true,5);
        if(showToday){
            showTodayPanel();
            allowSafeCapture();
            return;
        }
        put(panel, demo ? "DEMO · Datos ficticios" : syncMessage, 14, demo ? BRAND : (live ? READY : SUB), true, 7);
        Delivery item = selected == null ? null : find(selected);
        if (item == null) showList(); else showDetail(item);
        // No liberar la captura hasta que la pantalla de acceso haya salido de la vista.
        if (captureAllowed) allowSafeCapture();
        if (previousY > 0) {
            ScrollView target = scroll;
            target.post(() -> target.scrollTo(0, previousY));
        }
    }
    private void allowSafeCapture(){
        ScrollView safe = scroll;
        safe.postOnAnimation(() -> safe.postOnAnimation(() -> {
            if (scroll == safe && (demo || signedIn())) {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(true);
            }
        }));
    }
    private void showTodayPanel(){
        put(panel, (demo?"DEMO · ":operativo?"REPARTO REAL · ":"PILOTO · ")+todayDay+" · Mérida",14,BRAND,true,8);
        add(panel,button("Volver a pedidos",false,this::leaveToday),10);
        if(!demo)put(panel,todayMessage,14,todayLive?READY:SUB,true,9);
        if(todayLive||!completed.isEmpty()){
            long fee=0;
            for(DeliveredToday row:completed)fee+=row.fee();
            int count=completed.size();
            put(panel,count+(count==1?" pedido entregado":" pedidos entregados"),18,INK,true,16);
            put(panel,DeliveredToday.money(fee)+" en comisiones de envío",23,READY,true,4);
            put(panel,"Suma las tarifas de entrega; no es el dinero de las ventas ni una liquidación de Caja.",14,SUB,false,5);
        }
        for(DeliveredToday row:completed){
            LinearLayout card=new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(shape(PAPER,15,BORDER));
            card.setPadding(dp(14),dp(12),dp(14),dp(12));
            put(card,"Folio "+row.folio()+" · "+row.hour(),18,INK,true,0);
            put(card,"Comisión "+DeliveredToday.money(row.fee()),16,READY,true,5);
            put(card,row.due()==0?"Sin saldo por cobrar":"Por cobrar en Caja: "+DeliveredToday.money(row.due()),14,SUB,false,4);
            add(panel,card,9);
        }
        if(todayLive&&completed.isEmpty())put(panel,"Todavía no hay entregas para hoy.",15,SUB,false,13);
        if(!demo)add(panel,button("Actualizar resumen",false,this::openToday),14);
    }
    private void home() {
        put(panel, "Repartidor", 34, INK, true, 5);
        put(panel, "Consulta qué pedidos llevar y cuánto queda por cobrar, sin llamar a caja.", 17, SUB, false, 7);
        if (auth == null) {
            put(panel, "Esta versión no está conectada a la caja. Puedes explorar la bandeja sin internet.", 15, SUB, false, 18);
        } else {
            put(panel, "Acceso de repartidor", 20, INK, true, 22);
            emailBox = field("Correo", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText secret = field("Contraseña", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            TextView error = put(panel, loginError, 14, BRAND, true, 5);
            Button sign = button("Iniciar sesión", true, () -> {});
            sign.setOnClickListener(v -> {
                String email = emailBox.getText().toString().trim(), pass = secret.getText().toString();
                if (email.isEmpty() || pass.isEmpty()) { error.setText("Escribe tu correo y contraseña."); return; }
                sign.setEnabled(false);
                error.setText("Conectando…");
                auth.signInWithEmailAndPassword(email,pass).addOnCompleteListener(this, task -> {
                    sign.setEnabled(true);
                    secret.setText("");
                    if (!task.isSuccessful()) { loginError = "No se pudo iniciar sesión. Revisa los datos o la conexión."; error.setText(loginError); return; }
                    loginError = "";
                    getSystemService(InputMethodManager.class).hideSoftInputFromWindow(secret.getWindowToken(), 0);
                    listen();
                });
            });
            add(panel, sign, 10);
        }
        add(panel, button("Probar con pedidos ficticios", auth == null, this::startDemo), 18);
    }
    private EditText field(String label, int input) {
        put(panel, label, 14, INK, true, 8);
        EditText out = new EditText(this); out.setSingleLine(); out.setInputType(input); out.setHint(label); out.setTextSize(16);
        out.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        add(panel, out, 0); return out;
    }
    private void askPush(){
        if(demo||!signedIn())return;
        if(Build.VERSION.SDK_INT>=33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},110);
            return;
        }
        showPushCode();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request!=110)return;
        if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)showPushCode();
        else Toast.makeText(this,"Puedes permitir avisos en Ajustes de Android.",Toast.LENGTH_LONG).show();
    }
    private void showPushCode(){
        if(demo||!signedIn())return;
        if(!DeliveryPushService.mayNotify(this)){
            Toast.makeText(this,"Los avisos están desactivados en Ajustes de Android.",Toast.LENGTH_LONG).show();
            return;
        }
        String uid=auth.getCurrentUser().getUid();
        DeliveryPushService.saveConsent(this,uid);
        com.google.firebase.messaging.FirebaseMessaging messaging=com.google.firebase.messaging.FirebaseMessaging.getInstance();
        messaging.setAutoInitEnabled(true);
        messaging.getToken().addOnCompleteListener(this,task->{
            if(!active||demo||!signedIn()||!uid.equals(auth.getCurrentUser().getUid()))return;
            if(!task.isSuccessful()||task.getResult()==null||task.getResult().trim().isEmpty()){
                Toast.makeText(this,"No pudimos preparar el aviso. Revisa internet y vuelve a intentar.",Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this).setTitle("Avisos push de prueba")
              .setMessage("Los avisos están permitidos para esta sesión. Solo necesitas el código si vas a vincular el envío en el servidor.")
              .setPositiveButton("Copiar código de prueba",(dialog,which)->{
                ClipboardManager clipboard=getSystemService(ClipboardManager.class);
                ClipData clip=ClipData.newPlainText("Código de aviso de prueba",task.getResult());
                if(Build.VERSION.SDK_INT>=33){
                    android.os.PersistableBundle extra=new android.os.PersistableBundle();
                    extra.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true);
                    clip.getDescription().setExtras(extra);
                }
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this,"Código copiado",Toast.LENGTH_SHORT).show();
              }).setNegativeButton("Cerrar",null).show();
        });
    }
    private void showList() {
        add(panel,button("Hoy · Entregas y comisiones",false,this::openToday),10);
        LinearLayout filters = new LinearLayout(this);
        int ready = 0;
        for (Delivery row : rows) if (row.status() == Delivery.Status.READY) ready++;
        for (int i = 0; i < 3; i++) {
            Delivery.Status which = i == 0 ? null : i == 1 ? Delivery.Status.READY : Delivery.Status.PREPARING;
            String title = i == 0 ? "Todos · " + rows.size() : i == 1 ? "Listos · " + ready : "En prep. · " + (rows.size() - ready);
            Button action = button(title, which == filter, () -> {
                filter = which; scroll.scrollTo(0, 0); draw();
            });
            action.setSelected(which == filter);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) p.leftMargin = dp(5);
            filters.addView(action,p);
        }
        add(panel, filters, 16);
        boolean any = false;
        for (Delivery row : rows) {
            if (filter != null && filter != row.status()) continue;
            any = true;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(ripple(PAPER, BORDER));
            card.setPadding(dp(16),dp(13),dp(16),dp(13));
            card.setOnClickListener(v -> { selected = row.id(); draw(); });
            card.setFocusable(true);
            boolean isReady = row.status() == Delivery.Status.READY;
            TextView label = put(card, operativo ? row.dispatchLabel() : row.status().label, 14, isReady ? READY : BRAND, true, 0);
            if (isReady) { label.setBackground(shape(LIGHT_GREEN, 8, 0)); label.setPadding(dp(8),dp(3),dp(8),dp(3)); }
            put(card, "Folio " + row.folio(), 23, INK, true, 5);
            put(card, fallback(row.colonia(), "Colonia sin capturar"), 16, SUB, false, 3);
            if (operativo && live && !demo && !row.phone().isEmpty())
                put(card, "Tel. " + row.phone(), 16, INK, true, 4);
            put(card, row.payment(), 16, INK, true, 6);
            add(panel, card, 10);
        }
        if (!any) put(panel, demo || live ? "No hay pedidos en esta vista." : "No hay pedidos confirmados para mostrar.", 16, SUB, false, 20);
        if (!demo) {
            add(panel, button("Actualizar bandeja", false, this::listen), 18);
            add(panel, button(operativo?"Cambiar al piloto":"Abrir reparto real", false, this::switchChannel), 8);
            add(panel, button(operativo?"Permitir avisos de reparto":"Avisos push de prueba", false, this::askPush), 8);
        }
        add(panel, button(demo ? "Salir de la demo" : "Cerrar sesión", false, this::leave), 12);
    }
    private String fallback(String value, String empty) { return value.isEmpty() ? empty : value; }
    private boolean currentDelivery(Delivery row) {
        return active && operativo && live && signedIn() && !demo && find(selected)==row
            && auth.getCurrentUser().getUid().equals(currentUid);
    }
    private void copyText(Delivery row, String label, String value) {
        if (!(currentDelivery(row) || (demo && active && find(selected)==row)) || value.isEmpty()) return;
        ClipData clip = ClipData.newPlainText(label, value);
        if (Build.VERSION.SDK_INT >= 33) {
            android.os.PersistableBundle extras = new android.os.PersistableBundle();
            extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(extras);
        }
        getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Copiado", Toast.LENGTH_SHORT).show();
    }
    private void editMapSearch(Delivery row) {
        if (!(currentDelivery(row) || demo) || row.missingAddress()) return;
        EditText query = new EditText(this);
        query.setHint("Calle, número y colonia");
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS);
        query.setMaxLines(3);
        query.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        query.setText(row.mapQuery().isEmpty() ? row.destination() : row.mapQuery());
        query.setSelection(query.length());
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
            .setTitle("Revisar búsqueda")
            .setMessage("Ajusta calle, número y colonia solo para esta búsqueda. El pedido se conserva.")
            .setView(query)
            .setNegativeButton("Cancelar",null)
            .setNeutralButton("Copiar búsqueda",(d,w)->copyText(row,"Búsqueda",query.getText().toString().trim()));
        if (!demo) dialog.setPositiveButton("Buscar en Maps",(d,w)->openMaps(row,query.getText().toString().trim()));
        dialog.show();
    }
    private void openMaps(Delivery row, String query) {
        if (!currentDelivery(row) || row.missingAddress() || query.isEmpty()) return;
        Uri search = Uri.parse("https://www.google.com/maps/search/").buildUpon()
            .appendQueryParameter("api","1").appendQueryParameter("query",query).build();
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,search).setPackage("com.google.android.apps.maps"));
        } catch (ActivityNotFoundException | SecurityException noApp) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, search)); }
            catch (ActivityNotFoundException | SecurityException noBrowser) {
                Toast.makeText(this, "No se pudo abrir Maps. Usa Copiar dirección.",Toast.LENGTH_LONG).show();
            }
        }
    }
    private void dialCustomer(Delivery row) {
        if (!currentDelivery(row) || row.phone().isEmpty()) return;
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", row.phone(), null)));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(this,"No hay un marcador disponible en este dispositivo.",Toast.LENGTH_SHORT).show();
        }
    }
    private void showDetail(Delivery row) {
        add(panel, button("Volver a pedidos", false, () -> { selected = null; draw(); }), 13);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(16),dp(14),dp(16),dp(16));
        info.setBackground(shape(PAPER, 18, BORDER));
        put(info, "Folio " + row.folio(), 26, INK, true, 0).setTextIsSelectable(true);
        put(info, operativo ? row.dispatchLabel() : row.status().label, 16, row.status() == Delivery.Status.READY ? READY : BRAND, true, 4);
        put(info, "COLONIA", 12, SUB, true, 16);
        put(info, fallback(row.colonia(), "Colonia sin capturar"), 18, INK, true, 2).setTextIsSelectable(true);
        put(info, "DOMICILIO", 12, SUB, true, 16);
        put(info, operativo ? fallback(row.address(), "Espera la dirección de Caja antes de salir.")
            : fallback(row.direccion(), "Sin domicilio capturado · consulta a caja"), 18, INK, false, 2)
            .setTextIsSelectable(!row.missingAddress());
        boolean linked=currentDelivery(row);
        if (linked) {
            if (row.phone().isEmpty()) put(info, "Caja no compartió un teléfono en este pedido", 15, SUB, false, 12);
            else put(info, "Teléfono · " + row.phone(), 18, INK, true, 12).setTextIsSelectable(true);
        }
        put(info, "REFERENCIAS", 12, SUB, true, 16);
        put(info, fallback(row.referencias(), "Sin referencias"), 17, INK, false, 2)
            .setTextIsSelectable(!row.referencias().isEmpty());
        put(info, row.payment(), 19, READY, true, 18).setTextIsSelectable(true);
        add(panel, info, 12);
        if ((linked || demo) && !row.missingAddress()) {
            String target = row.mapQuery();
            if (linked && !target.isEmpty()) {
                add(panel,button("Abrir en Google Maps",true,()->openMaps(row,target)),10);
                LinearLayout preview = new LinearLayout(this);
                preview.setGravity(android.view.Gravity.CENTER_VERTICAL);
                preview.addView(text(row.mapPreview(),15,INK,true),new LinearLayout.LayoutParams(0,-2,1));
                preview.addView(button("Editar búsqueda",false,()->editMapSearch(row)));
                add(panel,preview,6);
            } else {
                add(panel,button("Revisar búsqueda",linked,()->editMapSearch(row)),10);
            }
            add(panel,button("Copiar dirección",false,()->copyText(row,"Dirección",row.destination())),8);
        }
        if (linked && !row.phone().isEmpty()) {
            add(panel,button("Llamar al cliente",row.missingAddress(),()->dialCustomer(row)),8);
            add(panel,button("Copiar teléfono",false,()->copyText(row,"Teléfono",row.phone())),8);
        }
    }
}
