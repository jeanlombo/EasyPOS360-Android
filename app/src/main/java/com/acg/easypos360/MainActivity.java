package com.acg.easypos360;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.*;
import android.widget.*;
import android.view.View;
import org.json.JSONTokener;
import org.json.JSONObject;
import java.util.Locale;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private WebView web;
    private DraftStore draftStore;
    private DayStore dayStore;
    private TextView status;
    private Uri server;
    private String pendingTicket;
    private int pendingWidth=58;
    private boolean selecting=false;
    private final AtomicBoolean printing=new AtomicBoolean(false);
    private final UUID spp=UUID.fromString("00001101-0000-1000-8000-00805f9b34fb");
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final int navy=Color.rgb(16,45,66), teal=Color.rgb(8,125,113);
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        draftStore=new DraftStore(this);dayStore=new DayStore(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.WHITE);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(x.left,x.top,x.right,x.bottom);return i;});
        LinearLayout brandRow=new LinearLayout(this);brandRow.setGravity(android.view.Gravity.CENTER_VERTICAL);brandRow.setPadding(dp(14),dp(10),dp(14),dp(10));brandRow.setBackgroundColor(navy);
        ImageView brandIcon=new ImageView(this);brandIcon.setImageResource(R.drawable.easypos_brand_icon);brandIcon.setContentDescription("Logo EasyPOS 360");brandIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);brandRow.addView(brandIcon,new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);brand.setPadding(dp(9),0,0,0);brandRow.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView name=new TextView(this);name.setText("EasyPOS 360  ·  JdeL SARL");name.setTextSize(17);name.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);name.setTextColor(Color.WHITE);brand.addView(name);
        status=new TextView(this);status.setText("Configurer le serveur pour commencer");status.setTextSize(12);status.setTextColor(0xffbbd8e2);brand.addView(status);root.addView(brandRow);
        LinearLayout toolbar=new LinearLayout(this);toolbar.setBackgroundColor(navy);toolbar.setPadding(dp(8),dp(2),dp(8),dp(3));
        addButton(toolbar,"Serveur",v->configure());addButton(toolbar,"Ticket",v->widthDialog(false));addButton(toolbar,"Test BT",v->widthDialog(true));addButton(toolbar,"↻",v->{if(server!=null)web.reload();else configure();});root.addView(toolbar);
        LinearLayout localBar=new LinearLayout(this);localBar.setBackgroundColor(navy);localBar.setPadding(dp(8),0,dp(8),dp(8));addButton(localBar,"Caisse",v->{if(server==null){toast("Configurez le serveur.");return;}new DayUi(this,dayStore,serverKey(server),this::prepare).open();});addButton(localBar,"Synchroniser",v->{if(server!=null)web.loadUrl(server.toString().replaceAll("/index\\.php$", "").replaceAll("/+$", "")+"/index.php?page=offline_day");else configure();});addButton(localBar,"Paniers",v->showLocalDrafts());root.addView(localBar);
        web=new WebView(this);WebSettings w=web.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setCacheMode(WebSettings.LOAD_NO_CACHE);/* Keep the existing bridge protocol marker for PHP V1.0.1; APK version is set in Gradle. */w.setUserAgentString(w.getUserAgentString()+" EasyPOS360Android/1.0.1-pilote");
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onJsPrompt(WebView view,String url,String message,String value,JsPromptResult result){
                if("easypos-day-v1".equals(message)){handleDayPrompt(url,value,result);return true;}
                if("easypos-catalog-v1".equals(message)){handleCatalogPrompt(url,value,result);return true;}
                if(!"easypos-drafts-v1".equals(message)){result.cancel();return true;}
                try {
                    Uri u=Uri.parse(url);
                    if(!allowed(u)||!"pos".equals(u.getQueryParameter("page"))||!appPath(u).equals(appPath(server)))throw new SecurityException("Page non autorisée.");
                    if(value==null||value.length()>1800000)throw new IllegalArgumentException("Requête trop volumineuse.");
                    JSONObject request=new JSONObject(value);String scope=request.getString("scope");
                    if(!scope.matches("[1-9][0-9]{0,18}:[1-9][0-9]{0,18}:[1-9][0-9]{0,18}"))throw new SecurityException("Périmètre invalide.");
                    String op=request.getString("op"), key=serverKey(u);JSONObject reply=new JSONObject().put("ok",true);
                    if("read".equals(op)){String raw=draftStore.read(key,scope);reply.put("raw",raw==null?JSONObject.NULL:raw);}
                    else if("write".equals(op)){if(!request.has("expected"))throw new IllegalArgumentException("Version manquante.");draftStore.write(key,scope,request.isNull("expected")?null:request.getString("expected"),request.getString("raw"));}
                    else throw new IllegalArgumentException("Action inconnue.");
                    result.confirm(reply.toString());
                }catch(Exception ex){try{result.confirm(new JSONObject().put("ok",false).put("message","Stockage SQLite indisponible ou conflit. Réessayez sans recréer le panier.").toString());}catch(Exception ignored){result.cancel();}}
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){if(!req.isForMainFrame())return true;return navigate(req.getUrl());}
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return navigate(Uri.parse(url));}
            @Override public void onPageFinished(WebView v,String url){if(allowed(Uri.parse(url))){CookieManager.getInstance().flush();if(!loadFailed)status.setText("Serveur : "+server.getHost());}}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){loadFailed=false;status.setText("Connexion…");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){loadFailed=true;status.setText("Connexion indisponible · vérifier le réseau / serveur");}}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame()){loadFailed=true;status.setText("Erreur serveur HTTP "+e.getStatusCode());}}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError e){h.cancel();loadFailed=true;status.setText("Certificat HTTPS invalide · connexion refusée");}
        });
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        String saved=getPreferences(0).getString("server","");if(saved.isEmpty()||!valid(Uri.parse(saved)))configure();else {server=Uri.parse(saved);if(state==null||web.restoreState(state)==null)web.loadUrl(saved);}
    }
    private String appPath(Uri u){String p=u.getPath();if(p==null)p="";if(p.endsWith("/index.php"))p=p.substring(0,p.length()-10);while(p.endsWith("/"))p=p.substring(0,p.length()-1);return p;}
    private String serverKey(Uri u){return u.getScheme().toLowerCase(Locale.ROOT)+"://"+u.getHost().toLowerCase(Locale.ROOT)+":"+port(u)+appPath(u);}
    private void handleDayPrompt(String url,String raw,JsPromptResult result){try{
        Uri u=Uri.parse(url);if(!allowed(u)||!appPath(u).equals(appPath(server))||!"offline_day".equals(u.getQueryParameter("page")))throw new SecurityException("Page non autorisée.");
        if(raw==null||raw.length()>1800000)throw new IllegalArgumentException("Données trop volumineuses.");
        JSONObject req=new JSONObject(raw),out=new JSONObject().put("ok",true);String k=serverKey(server),op=req.getString("op");
        JSONObject st=dayStore.read(k);int business=req.getInt("business"),device=req.getInt("device");if(business<1||device<1)throw new SecurityException("Activez ce terminal avant de commencer.");
        if(st!=null&&!st.optBoolean("synced")){JSONObject sn=st.getJSONObject("snapshot");if(sn.getInt("business")!=business||sn.getInt("device")!=device)throw new SecurityException("Une autre caisse est en attente sur cet appareil.");}
        if("status".equals(op)){boolean pending=st!=null&&!st.optBoolean("synced");boolean same=st!=null&&st.getJSONObject("snapshot").getInt("business")==business&&st.getJSONObject("snapshot").getInt("device")==device;boolean today=same&&st.getJSONObject("snapshot").getLong("end")>System.currentTimeMillis()/1000;out.put("pending",pending).put("closed",same&&st.optBoolean("closed")).put("synced",same&&st.optBoolean("synced")).put("closedToday",today&&st.optBoolean("synced"));}
        else if("open".equals(op)){if(st==null||st.getJSONObject("snapshot").getInt("business")!=business||st.getJSONObject("snapshot").getInt("device")!=device)throw new SecurityException("Caisse locale non disponible.");handler.post(()->new DayUi(this,dayStore,k,this::prepare).open());}
        else if("begin".equals(op)){if(draftStore.count(k)>0)throw new IllegalStateException("Confirmez les anciens paniers avant import.");android.content.SharedPreferences prefs=getSharedPreferences("day_pending_scope",0);String scope=business+":"+device,previous=prefs.getString(k,"");if(st==null&&dayStore.pending(k)&&!previous.isEmpty()&&!previous.equals(scope))throw new SecurityException("Reprenez l’importation sur le commerce et le POS d’origine.");if(!prefs.edit().putString(k,scope).commit())throw new IllegalStateException("Impossible de conserver le périmètre de caisse.");out.put("key",dayStore.begin(k));}
        else if("save".equals(op)){JSONObject sn=req.getJSONObject("data");if(sn.getInt("business")!=business||sn.getInt("device")!=device)throw new SecurityException("Périmètre incorrect.");dayStore.install(k,sn);getSharedPreferences("day_pending_scope",0).edit().remove(k).apply();}
        else if("journal".equals(op)){if(st==null||st.getJSONObject("snapshot").getInt("business")!=business||st.getJSONObject("snapshot").getInt("device")!=device)throw new SecurityException("Journal non disponible.");out.put("journal",dayStore.journal(k));}
        else if("ack".equals(op))dayStore.ack(k,req.getString("id"));
        else throw new IllegalArgumentException("Action inconnue.");result.confirm(out.toString());
    }catch(Exception e){try{result.confirm(new JSONObject().put("ok",false).put("message",e.getMessage()==null?"Erreur SQLite":e.getMessage()).toString());}catch(Exception ignored){result.cancel();}}}
    private void showLocalDrafts(){
        if(server==null){toast("Configurez d’abord le serveur.");return;}
        try {int n=draftStore.count(serverKey(server));new AlertDialog.Builder(this).setTitle("Paniers sauvegardés sur cet appareil").setMessage(n+" panier(s) dans SQLite pour ce serveur. Aucun paiement hors ligne. Pour consulter ou confirmer les paniers, reconnectez-vous à la caisse avec le même compte et la même licence. Les anciens paniers web sont importés lors de l’ouverture de la caisse.").setPositiveButton("Fermer",null).show();}
        catch(Exception ex){toast("Lecture SQLite impossible. Ne supprimez pas les données de l’application.");}
    }
    private void handleCatalogPrompt(String url,String value,JsPromptResult result){
        try{
            Uri u=Uri.parse(url);if(!allowed(u)||!appPath(u).equals(appPath(server)))throw new SecurityException("Page non autorisée.");
            if(value==null||value.length()>1800000)throw new IllegalArgumentException("Catalogue trop volumineux.");
            JSONObject req=new JSONObject(value);String scope=req.getString("scope"),op=req.getString("op"),key=serverKey(u);
            if(!scope.isEmpty()&&!scope.matches("[1-9][0-9]{0,18}:[1-9][0-9]{0,18}:[1-9][0-9]{0,18}"))throw new SecurityException("Périmètre invalide.");
            if("scope".equals(op))draftStore.restrictCatalog(key,scope);
            else if("cache".equals(op)&&!scope.isEmpty()&&"pos".equals(u.getQueryParameter("page"))){
                if(draftStore.read(key,scope)==null)throw new IllegalStateException("Paniers non initialisés.");
                JSONObject payload=new JSONObject().put("name",req.getString("name")).put("products",req.getJSONArray("products"));draftStore.cacheCatalog(key,scope,payload.toString());
            }else throw new IllegalArgumentException("Action non autorisée.");
            result.confirm(new JSONObject().put("ok",true).toString());
        }catch(Exception ex){try{result.confirm(new JSONObject().put("ok",false).put("message","Catalogue local non actualisé. Vérifiez le compte, la taille du catalogue et la licence.").toString());}catch(Exception ignored){result.cancel();}}
    }
    private void showCatalog(){
        if(server==null){toast("Configurez le serveur.");return;}
        try{String key=serverKey(server);JSONObject data=draftStore.catalog(key);if(data==null||!CatalogMath.fresh(data.getLong("savedAt"),System.currentTimeMillis())){new AlertDialog.Builder(this).setTitle("Catalogue indisponible").setMessage("Connectez-vous à une boutique avec un terminal actif, puis ouvrez Caisse / Vente en ligne. Le catalogue local est valable 24 heures et ne permet pas d’encaisser.").setPositiveButton("Fermer",null).show();return;}new OfflineCatalog(this,draftStore,key,data).show();}catch(Exception ex){toast("Impossible de lire le catalogue local. Ne supprimez pas les données.");}
    }
    private boolean loadFailed=false;
    private void addButton(LinearLayout bar,String label,View.OnClickListener listener){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(12);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(3),0,dp(3),0);b.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);boolean primary="Caisse".equals(label);b.setTextColor(primary?Color.WHITE:0xffe5f3f6);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(primary?teal:0xff244b5d);bg.setCornerRadius(dp(10));b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x30ffffff),bg,null));b.setElevation(0);b.setOnClickListener(listener);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.setMargins(dp(3),dp(2),dp(3),dp(2));bar.addView(b,lp);}
    private boolean navigate(Uri u){if("easypos360".equals(u.getScheme())){if("print".equals(u.getHost())&&("/58".equals(u.getPath())||"/80".equals(u.getPath()))){readTicket("/80".equals(u.getPath())?80:58);}return true;}return !allowed(u);}
    private int port(Uri u){return u.getPort()!=-1?u.getPort():("https".equals(u.getScheme())?443:80);}
    private boolean sameOrigin(Uri a,Uri b){return a!=null&&b!=null&&a.getScheme()!=null&&a.getScheme().equalsIgnoreCase(b.getScheme())&&a.getHost()!=null&&a.getHost().equalsIgnoreCase(b.getHost())&&port(a)==port(b)&&b.getUserInfo()==null;}
    private boolean allowed(Uri u){return sameOrigin(server,u);}
    private boolean valid(Uri u){String h=u.getHost();if(h==null||u.getUserInfo()!=null||u.getFragment()!=null||u.getQuery()!=null||u.getPort()>65535||u.getPort()==0)return false;if("https".equals(u.getScheme()))return true;if(!"http".equals(u.getScheme()))return false;String[] oct=h.split("\\.",-1);if(oct.length!=4)return false;int[] n=new int[4];try{for(int i=0;i<4;i++){if(!oct[i].matches("[0-9]{1,3}"))return false;n[i]=Integer.parseInt(oct[i]);if(n[i]>255)return false;}}catch(Exception ex){return false;}return n[0]==10||(n[0]==192&&n[1]==168)||(n[0]==172&&n[1]>=16&&n[1]<=31);}
    private void configure(){if(server!=null&&dayStore.pending(serverKey(server))){toast("Journée locale en attente : ne changez pas le serveur.");return;}EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);e.setHint("https://pos.exemple.com/");if(server!=null)e.setText(server.toString());AlertDialog d=new AlertDialog.Builder(this).setTitle("Serveur EasyPOS 360").setMessage("HTTPS en production. HTTP uniquement pour le réseau local de test. Ne changez pas d’adresse après activation sans raison.").setView(e).setNegativeButton("Annuler",null).setPositiveButton("Connecter",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{Uri u=Uri.parse(e.getText().toString().trim());if(!valid(u)){e.setError("Adresse HTTPS ou IPv4 privée valide requise");return;}d.dismiss();if(server!=null&&!sameOrigin(server,u)){new AlertDialog.Builder(this).setTitle("Changer de serveur ?").setMessage("L’ancienne activation est liée à son adresse. Vous devrez peut-être demander un nouveau code.").setNegativeButton("Annuler",null).setPositiveButton("Changer",(a,b)->connect(u)).show();}else connect(u);}));d.show();}
    private void connect(Uri u){server=u;getPreferences(0).edit().putString("server",u.toString()).apply();web.loadUrl(u.toString());}
    private void widthDialog(boolean test){new AlertDialog.Builder(this).setTitle(test?"Test de l’imprimante":"Largeur du ticket").setItems(new String[]{"58 mm","80 mm"},(d,n)->{int width=n==0?58:80;if(test)prepare("EASYPOS 360\nJdeL SARL\nTEST IMPRIMANTE "+width+" mm\n--------------------------------\nCeci n’est pas une vente.\nUSD / CDF\nMerci !",width);else readTicket(width);}).setNegativeButton("Annuler",null).show();}
    private void readTicket(int width){String url=web.getUrl();if(url==null||!allowed(Uri.parse(url))||!"receipt".equals(Uri.parse(url).getQueryParameter("page"))){toast("Ouvrez un ticket de vente avant d’imprimer.");return;}web.evaluateJavascript("(function(){var r=document.getElementById('receipt');if(!r||!r.dataset.ticketId)return null;return Array.from(r.children).map(function(el){if(el.tagName==='TABLE'){return Array.from(el.querySelectorAll('tr')).map(function(tr){return Array.from(tr.cells).map(function(c){return c.innerText.replace(/\\s+/g,' ').trim();}).join(' | ');}).join('\\n');}return el.innerText;}).join('\\n');})()",raw->{try{if(!url.equals(web.getUrl()))return;Object o=new JSONTokener(raw).nextValue();if(!(o instanceof String)||((String)o).trim().isEmpty()){toast("Ticket indisponible.");return;}prepare((String)o,width);}catch(Exception ex){toast("Lecture du ticket impossible.");}});}
    private void prepare(String ticket,int width){if(selecting||printing.get()){toast("Une impression est déjà en cours.");return;}pendingTicket=ticket;pendingWidth=width;if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},12);return;}choosePrinter();}
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] results){super.onRequestPermissionsResult(req,perms,results);if(req==12&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)choosePrinter();else if(req==12)toast("Autorisation Appareils à proximité nécessaire.");}
    private void choosePrinter(){if(selecting||printing.get()||pendingTicket==null)return;try{BluetoothManager bm=getSystemService(BluetoothManager.class);BluetoothAdapter a=bm==null?null:bm.getAdapter();if(a==null||!a.isEnabled()){toast("Activez le Bluetooth dans les réglages Android.");return;}ArrayList<BluetoothDevice> devices=new ArrayList<>(a.getBondedDevices());if(devices.isEmpty()){toast("Associez d’abord l’imprimante dans les réglages Bluetooth.");return;}String[] names=new String[devices.size()];for(int j=0;j<names.length;j++){BluetoothDevice d=devices.get(j);names[j]=d.getName()+" · "+d.getAddress();}String ticket=pendingTicket;int width=pendingWidth;selecting=true;AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Imprimer "+width+" mm · choisissez l’imprimante SPP").setItems(names,(d,n)->send(devices.get(n),ticket,width)).setNegativeButton("Annuler",null).create();dialog.setOnDismissListener(d->selecting=false);dialog.show();}catch(SecurityException ex){toast("Autorisation Bluetooth refusée.");}}
    private void send(BluetoothDevice device,String ticket,int width){if(!printing.compareAndSet(false,true))return;status.setText("Envoi du ticket…");new Thread(()->{BluetoothSocket socket=null;Runnable timeout=null;try{byte[] bytes=TicketFormatter.encode(ticket,width);socket=device.createRfcommSocketToServiceRecord(spp);final BluetoothSocket target=socket;timeout=()->{try{target.close();}catch(Exception ignored){}};handler.postDelayed(timeout,20000);socket.connect();OutputStream out=socket.getOutputStream();out.write(bytes);out.flush();runOnUiThread(()->{status.setText("Données envoyées · vérifier le papier");toast("Ticket envoyé, vérifiez l’impression physique.");});}catch(Exception ex){runOnUiThread(()->{status.setText("Impression non confirmée");toast("Échec ou impression partielle possible. Vérifiez le papier avant de réessayer.");});}finally{if(timeout!=null)handler.removeCallbacks(timeout);if(socket!=null)try{socket.close();}catch(Exception ignored){}printing.set(false);}}).start();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){if(draftStore!=null)draftStore.close();if(dayStore!=null)dayStore.close();super.onDestroy();}
    @Override protected void onPause(){super.onPause();CookieManager.getInstance().flush();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);web.saveState(b);}
    @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
}
