package com.acg.easypos360;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.math.BigDecimal;
import java.text.DateFormat;
import java.text.Normalizer;
import java.util.*;

/** Local preparation only. No stock move, payment, or receipt is created here. */
final class OfflineCatalog {
    private final Activity a;private final DraftStore store;private final String server,scope;private final JSONObject data;private final long savedAt;
    private final ArrayList<JSONObject> all=new ArrayList<>(),visible=new ArrayList<>();private final LinkedHashMap<Long,Integer> selected=new LinkedHashMap<>();
    private TextView summary;private Button save;private ArrayAdapter<String> adapter;private EditText search;private AlertDialog dialog;
    OfflineCatalog(Activity a,DraftStore store,String server,JSONObject data)throws Exception{this.a=a;this.store=store;this.server=server;this.data=data;scope=data.getString("scope");savedAt=data.getLong("savedAt");JSONArray rows=data.getJSONArray("products");for(int i=0;i<rows.length();i++)all.add(rows.getJSONObject(i));}
    private int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size){TextView t=new TextView(a);t.setText(s);t.setTextSize(size);t.setTextColor(0xff16354b);return t;}
    private static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
    private long id(JSONObject p){return p.optLong("id");}
    private int quantity(JSONObject p,int fallback){Integer q=selected.get(id(p));return q==null?fallback:q;}
    private int limit(JSONObject p){return (int)Math.max(0,Math.min(100000,Math.floor(p.optDouble("available",0))));}
    private String price(JSONObject p){return CatalogMath.money(p.optString("price","0")).toPlainString();}
    private BigDecimal total(){BigDecimal t=BigDecimal.ZERO;for(JSONObject p:all){int q=quantity(p,0);if(q>0)t=t.add(CatalogMath.amount(price(p),q));}return t.setScale(2);}
    void show(){
        LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(8),dp(18),dp(12));
        TextView note=text(data.optString("name")+"\nCopie du "+DateFormat.getDateTimeInstance().format(new Date(savedAt))+"\nStock indicatif non réservé. Aucun encaissement ni ticket hors ligne.",14);body.addView(note);
        search=new EditText(a);search.setSingleLine(true);search.setHint("Nom ou code-barres");body.addView(search);
        ListView list=new ListView(a);adapter=new ArrayAdapter<>(a,android.R.layout.simple_list_item_1,new ArrayList<String>());list.setAdapter(adapter);body.addView(list,new LinearLayout.LayoutParams(-1,Math.min(dp(260),a.getResources().getDisplayMetrics().heightPixels/3)));
        summary=text("0 article · 0,00 USD",18);body.addView(summary);save=new Button(a);save.setAllCaps(false);save.setText("Enregistrer le panier localement");save.setEnabled(false);body.addView(save);
        Button review=new Button(a);review.setAllCaps(false);review.setText("Voir / modifier le panier");body.addView(review);review.setOnClickListener(v->review());
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){render();}public void afterTextChanged(Editable e){}});
        list.setOnItemClickListener((parent,view,position,itemId)->{if(position<visible.size())edit(visible.get(position));});
        save.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Sauvegarder le panier ?").setMessage(total().toPlainString()+" USD · non encaissé. Confirmez la disponibilité et le paiement uniquement après reconnexion.").setNegativeButton("Annuler",null).setPositiveButton("Sauvegarder",(d,w)->persist()).show());
        dialog=new AlertDialog.Builder(a).setTitle("Catalogue hors ligne").setView(body).setNegativeButton("Fermer",null).create();dialog.show();dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);render();
    }
    private void render(){String term=norm(search.getText().toString().trim());visible.clear();adapter.clear();for(JSONObject p:all){if(!norm(p.optString("name")).contains(term)&&!norm(p.optString("barcode")).contains(term))continue;visible.add(p);int q=quantity(p,0);adapter.add(p.optString("name")+" · "+price(p)+" USD\nStock copié : "+p.optString("available")+(q>0?" · Panier : "+q:""));}adapter.notifyDataSetChanged();summary.setText(selected.size()+" article(s) · "+total().toPlainString()+" USD");save.setEnabled(!selected.isEmpty()&&total().signum()>0);}
    private void edit(JSONObject p){int max=limit(p);if(max<1||CatalogMath.money(price(p)).signum()<=0){toast("Article indisponible pour ce pilote (quantité entière, prix positif).");return;}EditText q=new EditText(a);q.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);q.setText(String.valueOf(quantity(p,1)));q.selectAll();AlertDialog d=new AlertDialog.Builder(a).setTitle(p.optString("name")).setMessage(price(p)+" USD · quantité entière de 0 à "+max+" (0 = retirer)").setView(q).setNegativeButton("Annuler",null).setPositiveButton("Valider",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{int n=Integer.parseInt(q.getText().toString());if(n<0||n>max||n>0&&!selected.containsKey(id(p))&&selected.size()>=100)throw new IllegalArgumentException();if(n==0)selected.remove(id(p));else selected.put(id(p),n);d.dismiss();render();}catch(Exception e){q.setError("Quantité invalide ou limite de 100 articles.");}}));d.show();}
    private void review(){ArrayList<JSONObject> rows=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();for(JSONObject p:all){int q=quantity(p,0);if(q>0){rows.add(p);labels.add(p.optString("name")+" × "+q+" · "+CatalogMath.amount(price(p),q).toPlainString()+" USD");}}if(rows.isEmpty()){toast("Panier vide.");return;}new AlertDialog.Builder(a).setTitle("Panier · "+total().toPlainString()+" USD").setItems(labels.toArray(new String[0]),(d,i)->edit(rows.get(i))).setNegativeButton("Retour",null).show();}
    private void persist(){save.setEnabled(false);try{if(selected.isEmpty()||total().signum()<=0)throw new IllegalStateException("Panier vide.");JSONArray lines=new JSONArray();for(JSONObject p:all){int q=quantity(p,0);if(q>0)lines.put(new JSONObject().put("id",id(p)).put("qty",q).put("name",p.optString("name")).put("price",Double.parseDouble(price(p))));}JSONObject draft=new JSONObject().put("key",UUID.randomUUID().toString().replace("-","")).put("created",System.currentTimeMillis()).put("lines",lines).put("total",total().doubleValue()).put("attempted",false);store.appendCatalogDraft(server,scope,savedAt,draft);selected.clear();render();toast("Panier enregistré dans SQLite. Aucun paiement enregistré.");}catch(Exception ex){toast("Panier non enregistré : "+ex.getMessage());save.setEnabled(!selected.isEmpty());}}
    private void toast(String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
}
