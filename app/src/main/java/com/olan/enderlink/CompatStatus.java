package com.olan.enderlink;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class CompatStatus {
    static final String LOCAL="Motor integrado: NetherNetProxy pós-v0.2.1 (c8173c9; dependências de rede atualizadas)\nMinecraft Bedrock 26.70 / protocolo 2259: Windows testado na Alpha 3; PS5 transferiu, mas login remoto falhou.\nBedrock 26.71: versão observada; teste físico pendente.\nPS4, Xbox e Switch: ainda não validados.\nJava: depende do Geyser ou do servidor de destino.";
    static String fetch()throws Exception{
        HttpURLConnection c=Updater.https("https://raw.githubusercontent.com/"+UpdateRules.REPO+"/protocol-status/compatibility.json");
        try{
            int status=c.getResponseCode();
            if(status!=200)throw new java.io.IOException("Monitor HTTP "+status+"; relatório ainda indisponível.");
            JSONObject j=new JSONObject(new String(NetStatus.read(c.getInputStream(),131072),StandardCharsets.UTF_8));
            if(j.optInt("schema")!=1)throw new java.io.IOException("Formato de relatório desconhecido.");
            JSONObject sources=j.getJSONObject("sources");
            StringBuilder b=new StringBuilder("Última coleta (UTC): ").append(j.optString("checked_at","—"));
            String[][] labels={{"java","Minecraft Java"},{"bedrock","Minecraft Bedrock (notas oficiais)"},{"bedrock_schema","Esquema Bedrock publicado"},{"nethernetproxy","NetherNetProxy"},{"geyser","Geyser"},{"floodgate","Floodgate"},{"viaversion","ViaVersion"}};
            for(String[] item:labels){
                JSONObject v=sources.optJSONObject(item[0]);b.append('\n').append(item[1]).append(": ");
                String value=v==null?"":v.optString("value","");
                b.append(value.isEmpty()?"indisponível":value);
                if(v==null||!v.optBoolean("ok"))b.append(" (coleta falhou; pode estar desatualizado)");
            }
            String scan=j.optString("packet_scan");
            b.append("\nPacotes NetherNet: ").append(scan.equals("sem_alteracoes_detectadas")?"sem alterações detectadas":scan.equals("alteracoes_detectadas")?"alterações detectadas; revisão necessária":"inconclusivo");
            b.append("\n\nVersões observadas não garantem compatibilidade. O monitor não modifica o servidor nem o motor instalado.");
            return b.toString();
        }finally{c.disconnect();}
    }
}
