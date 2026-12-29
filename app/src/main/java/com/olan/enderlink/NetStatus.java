package com.olan.enderlink;
import java.net.*;import java.io.*;import org.json.JSONObject;
final class NetStatus {
    // Slow hosting and TLS may need longer than the former 2.5/3.5 s limits.
    private static final int CONNECT_TIMEOUT_MS=8000, READ_TIMEOUT_MS=8000;
    static String inspect(ServerSpec s){StringBuilder b=new StringBuilder();try{b.append("DNS: ").append(InetAddress.getByName(s.host).getHostAddress()).append('\n');}catch(Exception e){return "DNS: falhou — "+e.getClass().getSimpleName();}
        for(String scheme:new String[]{"https","http"}){HttpURLConnection c=null;long t=System.nanoTime();try{c=(HttpURLConnection)new URL(scheme+"://"+s.endpoint()+"/v1/join").openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(CONNECT_TIMEOUT_MS);c.setReadTimeout(READ_TIMEOUT_MS);int code=c.getResponseCode();b.append(scheme.toUpperCase()).append(": HTTP ").append(code);if(code==200){JSONObject j=new JSONObject(new String(read(c.getInputStream(),65536),java.nio.charset.StandardCharsets.UTF_8));if(j.has("protocol")&&j.has("version")){b.append(" • NetherNet sinalização respondeu • ").append((System.nanoTime()-t)/1000000).append(" ms HTTP\nVersão: ").append(j.optString("version","—")).append(" • Jogadores: ").append(j.optString("players","—")).append('/').append(j.optString("maxPlayers","—"));int protocol=j.optInt("protocol",-1);b.append("\nProtocolo anunciado: ").append(protocol);if(protocol!=2259)b.append(" (diferente do protocolo 2259 testado no motor; não confirma incompatibilidade)");if(!j.has("dataVersion")||!j.has("nonce")||!j.has("transportLayer")||!j.has("connection"))b.append("\nMetadados sem alguns campos modernos. O HTTP 200 não confirma a entrada no jogo.");}}b.append('\n');}catch(Exception e){b.append(scheme.toUpperCase()).append(": ").append(e.getClass().getSimpleName()).append(e instanceof SocketTimeoutException?" — tempo de conexão ou resposta excedido":certificateFailure(e)?" — certificado ou hostname não confiável":"").append('\n');}finally{if(c!=null)c.disconnect();}}
        try{RakNet.Status r=RakNet.probe(new InetSocketAddress(s.host,s.port),2000);b.append("RakNet UDP: ").append(r.ms).append(" ms • ").append(r.version).append(" • ").append(r.players);}catch(Exception e){b.append("RakNet UDP: sem resposta válida (normal em servidores somente NetherNet)");}return b.toString();}
    // Metadata only. Never disable certificate or hostname verification.
    static String signaling(ServerSpec s,String mode,java.util.function.Consumer<String> log)throws IOException {
        if ("HTTP".equals(mode)) { probeSignaling(s,"http");return "http"; }
        try { probeSignaling(s,"https");return "https"; }
        catch(IOException e) {
            if(certificateFailure(e))throw new IOException("HTTPS: certificado ou hostname não confiável. Verifique o certificado do servidor.",e);
            if("HTTPS".equals(mode))throw new IOException("HTTPS falhou: "+e.getMessage(),e);
            log.accept("HTTPS indisponível ("+e.getMessage()+"); verificando HTTP sem criptografia.");
        }
        probeSignaling(s,"http");return "http";
    }
    private static boolean certificateFailure(Throwable error) {
        for(Throwable t=error;t!=null;t=t.getCause()){
            if(t instanceof javax.net.ssl.SSLPeerUnverifiedException||t instanceof java.security.cert.CertificateException||t instanceof java.security.cert.CertPathValidatorException)return true;
        }
        return false;
    }
    private static void probeSignaling(ServerSpec s,String scheme)throws IOException{
        HttpURLConnection c=null;
        try{
            c=(HttpURLConnection)new URL(scheme+"://"+s.endpoint()+"/v1/join").openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(CONNECT_TIMEOUT_MS);c.setReadTimeout(READ_TIMEOUT_MS);
            int code=c.getResponseCode();if(code!=200)throw new IOException(scheme.toUpperCase(java.util.Locale.ROOT)+" HTTP "+code);
            JSONObject j=new JSONObject(new String(read(c.getInputStream(),65536),java.nio.charset.StandardCharsets.UTF_8));
            if(j.optInt("protocol",-1)<=0||j.optString("version","").isEmpty())throw new IOException("Resposta não é uma sinalização NetherNet válida.");
        }catch(SocketTimeoutException e){throw new IOException(scheme.toUpperCase(java.util.Locale.ROOT)+": tempo de conexão ou resposta excedido. Confira o endereço e a porta TCP de sinalização.",e);}catch(org.json.JSONException e){throw new IOException("Resposta JSON inválida.",e);}finally{if(c!=null)c.disconnect();}
    }
    static byte[] read(InputStream in,int limit)throws IOException{try(InputStream i=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=i.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Resposta grande demais");out.write(b,0,n);}return out.toByteArray();}}
}
