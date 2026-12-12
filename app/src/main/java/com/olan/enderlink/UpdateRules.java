package com.olan.enderlink;
import java.security.MessageDigest;import java.io.*;
public final class UpdateRules {
    public static final String REPO="olanvictor/EnderLink";
    public static boolean validDigest(String digest){return digest!=null&&digest.matches("sha256:[0-9a-fA-F]{64}");}
    public static String sha256(File f)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}StringBuilder s=new StringBuilder("sha256:");for(byte b:md.digest())s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();}
    public static boolean validAsset(String url){try{java.net.URI u=new java.net.URI(url);return "https".equals(u.getScheme())&&"github.com".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&u.getPort()==-1&&u.getPath().startsWith("/"+REPO+"/releases/download/")&&u.getPath().endsWith("/EnderLink.apk")&&u.getQuery()==null&&u.getFragment()==null;}catch(Exception e){return false;}}
    public static long versionCode(String name){if(name==null||!name.matches("EnderLink-vc[1-9][0-9]{0,8}\\.json"))return -1;return Long.parseLong(name.substring(12,name.length()-5));}
}
