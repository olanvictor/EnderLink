package com.olan.enderlink;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

// Official HTTPS endpoint, validated with a synthetic ticket. Never accept a user-supplied URL.
public final class SupportActivity extends Activity {
    static final String ENDPOINT = "https://enderlink-support.playsl3vi.workers.dev";
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout body;
    private EditText title,message;
    private TextView status;
    private Button create,refresh,reply,close,newTicket;
    private boolean busy;
    private Switch notifyReplies;
    private String id,token;
    @Override public void onCreate(Bundle b){
        android.content.SharedPreferences settings=getSharedPreferences("settings",MODE_PRIVATE);
        String theme=settings.getString("theme","Escuro");
        if(theme.equals("Claro")||(theme.equals("Sistema")&&(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES))setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        prefs=getSharedPreferences("support-private",MODE_PRIVATE);
        id=prefs.getString("id","");token=prefs.getString("token","");
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);body.setPadding(pad,pad,pad,pad);scroll.addView(body);setContentView(scroll);
        TextView heading=new TextView(this);heading.setText("Suporte EnderLink");heading.setTextSize(25);body.addView(heading);
        addText("Atendimento sem conta. Envie apenas uma descrição do problema. Não inclua senhas, tokens, IPs, nomes reais ou dados de outras pessoas. Nenhum log é enviado automaticamente. O texto será armazenado no atendimento privado do GitHub por meio do Cloudflare.");
        button("Privacidade do suporte",()->startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/olanvictor/EnderLink/blob/main/PRIVACY.md"))));
        status=addText("");
        if(ENDPOINT.isEmpty()){status.setText("Suporte em preparação. O serviço ainda não está disponível; nenhum dado será enviado.");button("Voltar",this::finish);return;}
        title=new EditText(this);title.setHint("Assunto");title.setSingleLine(true);title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});body.addView(title);
        message=new EditText(this);message.setHint("Descreva o problema ou escreva uma mensagem");message.setMinLines(4);message.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3000)});body.addView(message);
        create=button("Enviar novo ticket",this::confirmCreate);
        refresh=button("Consultar respostas",()->perform("GET","",null,false));
        reply=button("Enviar mensagem",this::sendReply);
        close=button("Encerrar ticket",()->new AlertDialog.Builder(this).setMessage("Encerrar o ticket? Isso não exclui os dados.").setNegativeButton("Cancelar",null).setPositiveButton("Encerrar",(d,w)->perform("POST","/close",new JSONObject(),false)).show());
        newTicket=button("Iniciar outro ticket",this::resetClosedTicket);
        notifyReplies=new Switch(this);notifyReplies.setText("Avisar sobre novas respostas (opcional)");notifyReplies.setChecked(prefs.getBoolean("notify",false));body.addView(notifyReplies);
        notifyReplies.setOnCheckedChangeListener((v,checked)->{prefs.edit().putBoolean("notify",checked).apply();if(checked&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},73);SupportJob.schedule(this);});
        addText("Quando ativado, consulta seu ticket aproximadamente a cada 6 horas, conforme o Android permitir. O aviso não mostra a mensagem. Sem serviço de push externo.");
        button("Voltar",this::finish);
        updateControls();
        SupportJob.schedule(this);
        status.setText(id.isEmpty()?"Nenhum ticket neste aparelho.": "Ticket salvo neste aparelho. Consulte as respostas. Se a criação ficou pendente, reenvie com o mesmo assunto e descrição.");
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==73){if(!SupportJob.permitted(this))notifyReplies.setChecked(false);SupportJob.schedule(this);}}
    @Override protected void onResume(){super.onResume();if(prefs!=null)SupportJob.schedule(this);}
    private TextView addText(String s){TextView t=new TextView(this);t.setText(s);t.setTextSize(15);t.setPadding(0,12,0,12);t.setTextIsSelectable(true);body.addView(t);return t;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->action.run());body.addView(b);return b;}
    private void updateControls(){
        boolean confirmed=prefs.getBoolean("confirmed",false);
        boolean closed=prefs.getBoolean("closed",false);
        create.setEnabled(!busy&&!confirmed);refresh.setEnabled(!busy&&!id.isEmpty());reply.setEnabled(!busy&&confirmed&&!closed);close.setEnabled(!busy&&confirmed&&!closed);newTicket.setEnabled(!busy&&confirmed&&closed);
    }
    private void resetClosedTicket(){
        if(busy||!prefs.getBoolean("closed",false))return;
        new AlertDialog.Builder(this).setTitle("Iniciar outro ticket?").setMessage("O ticket anterior permanece no atendimento privado, mas você perderá o acesso a ele neste aparelho. Isso não exclui os dados.").setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,w)->{if(prefs.edit().clear().commit()){id="";token="";notifyReplies.setChecked(false);SupportJob.schedule(this);getSystemService(android.app.NotificationManager.class).cancel(73);title.setText("");message.setText("");status.setText("Nenhum ticket neste aparelho.");updateControls();}else status.setText("Não foi possível limpar a credencial local.");}).show();
    }
    private void confirmCreate(){
        if(busy)return;
        String subject=title.getText().toString().trim(),description=message.getText().toString().trim();
        if(subject.length()<3||description.length()<5){status.setText("Preencha assunto e descrição.");return;}
        new AlertDialog.Builder(this).setTitle("Enviar ao suporte?").setMessage("A descrição e a versão do app serão enviadas ao atendimento privado. Não envie dados pessoais. Guarde o acesso neste aparelho; limpar os dados do app elimina sua credencial local.").setNegativeButton("Cancelar",null).setPositiveButton("Enviar",(d,w)->{
            try{
                if(id.isEmpty()){id=randomHex(16);token=randomHex(32);if(!prefs.edit().putString("id",id).putString("token",token).commit()){id="";token="";throw new IOException("Não foi possível salvar a credencial.");}}
                JSONObject data=new JSONObject().put("id",id).put("token",token).put("title",subject).put("message",description).put("version",BuildConfig.VERSION_NAME);
                perform("POST","",data,true);
            }catch(Exception e){status.setText("Não foi possível preparar o ticket.");}
        }).show();
    }
    private void sendReply(){String msg=message.getText().toString().trim();if(msg.isEmpty()){status.setText("Escreva a mensagem.");return;}
        try{perform("POST","/messages",new JSONObject().put("message",msg),false);}catch(JSONException e){status.setText("Mensagem inválida.");}}
    private static String randomHex(int bytes){byte[] b=new byte[bytes];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(java.util.Locale.ROOT,"%02x",v&255));return s.toString();}
    private void perform(String method,String action,JSONObject data,boolean creating){
        if(busy||id.isEmpty())return;busy=true;updateControls();status.setText("Consultando suporte…");
        final String ticket=id,secret=token;
        io.execute(()->{
            try{
                JSONObject result=request(method,creating?"/v1/tickets":"/v1/tickets/"+ticket+action,data,secret);
                runOnUiThread(()->{if(isDestroyed())return;busy=false;
                    if(creating){prefs.edit().putBoolean("confirmed",true).putBoolean("closed",false).apply();message.setText("");status.setText("Ticket enviado. Consulte as respostas nesta tela.");}
                    else if(method.equals("GET")){
                        prefs.edit().putBoolean("confirmed",true).putBoolean("closed","closed".equals(result.optString("state"))).putString("seenReply",SupportJob.latest(result)).apply();
                        getSystemService(android.app.NotificationManager.class).cancel(73);
                        StringBuilder s=new StringBuilder("Estado: "+("closed".equals(result.optString("state"))?"Encerrado":"Aberto"));
                        JSONArray replies=result.optJSONArray("replies");
                        if(replies==null||replies.length()==0)s.append("\nNenhuma resposta ainda.");
                        else for(int i=0;i<replies.length();i++){JSONObject x=replies.optJSONObject(i);if(x!=null)s.append("\n\n").append(x.optString("date")).append("\n").append(x.optString("text"));}
                        status.setText(s.toString());
                    }else if(action.equals("/close")){prefs.edit().putBoolean("closed",true).apply();status.setText("Ticket encerrado. Dados não foram excluídos.");}
                    else{message.setText("");status.setText("Mensagem enviada.");}
                    SupportJob.schedule(this);
                    updateControls();
                });
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy=false;status.setText(e instanceof IOException?e.getMessage():"Não foi possível consultar o suporte.");updateControls();});}
        });
    }
    static JSONObject request(String method,String path,JSONObject data,String secret)throws Exception{
        URL url=new URL(ENDPOINT+path);if(!url.getProtocol().equals("https"))throw new IOException("HTTPS obrigatório.");
        javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)url.openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestMethod(method);c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+secret);
            if(data!=null){byte[] raw=data.toString().getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(raw.length);try(OutputStream out=c.getOutputStream()){out.write(raw);}}
            int code=c.getResponseCode();
            if(code<200||code>=300){if(code==429)throw new IOException("Limite temporário de solicitações. Tente mais tarde.");if(code==409)throw new IOException("Ticket pendente ou encerrado. Não crie duplicatas.");if(code==404)throw new IOException("Ticket não localizado.");throw new IOException("Suporte indisponível (HTTP "+code+").");}
            return new JSONObject(new String(NetStatus.read(c.getInputStream(),524288),StandardCharsets.UTF_8));
        }finally{c.disconnect();}
    }
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
