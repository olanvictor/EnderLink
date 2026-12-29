package com.olan.enderlink;
import java.net.IDN;
import java.util.Locale;
public final class ServerSpec {
    public final String name, host, console, mode; public final int port;
    public ServerSpec(String name,String host,String port,String console,String mode) {
        this.name=name.trim(); if(this.name.isEmpty() || this.name.length()>80 || this.name.matches("(?s).*[;\\p{Cntrl}].*")) throw new IllegalArgumentException("Nome inválido (1–80 caracteres, sem ponto e vírgula).");
        String h=host.trim(); if(h.length()>253 || h.isEmpty() || h.contains(":")) throw new IllegalArgumentException("Informe domínio ou IPv4, sem protocolo ou porta.");
        h=IDN.toASCII(h, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
        if(!h.matches("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?") || h.contains("..")) throw new IllegalArgumentException("Endereço inválido.");
        if(h.matches("[0-9.]+")){String[] a=h.split("\\."); if(a.length!=4)throw new IllegalArgumentException("IPv4 inválido."); for(String x:a)if(x.length()>3||Integer.parseInt(x)>255)throw new IllegalArgumentException("IPv4 inválido.");}
        this.host=h; try {this.port=Integer.parseInt(port.trim());}catch(Exception e){throw new IllegalArgumentException("Porta inválida.");} if(this.port<1||this.port>65535)throw new IllegalArgumentException("Porta entre 1 e 65535.");
        if(!java.util.Arrays.asList("PS5","PS4","Xbox","Switch").contains(console))throw new IllegalArgumentException("Console inválido.");
        if(!mode.equals("NetherNet")&&!mode.equals("RakNet"))throw new IllegalArgumentException("Protocolo inválido."); this.console=console;this.mode=mode;
    }
    // Aternos routes Bedrock/NetherNet by hostname on its shared port.
    // Keep the value entered by the user until they choose to change it.
    public boolean needsAternosPortHint() {
        return mode.equals("NetherNet") && host.endsWith(".aternos.me") && port != 19132;
    }
    public String endpoint(){return host+":"+port;}
}
