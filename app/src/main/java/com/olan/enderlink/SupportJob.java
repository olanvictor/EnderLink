package com.olan.enderlink;

import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.*;

// Optional, low-frequency polling. No push provider or message content in notifications.
public final class SupportJob extends JobService {
    private static final int JOB=73;
    private volatile Thread worker;
    static boolean permitted(Context c){
        return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)
            &&c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    static void schedule(Context c){
        SharedPreferences p=c.getSharedPreferences("support-private",0);
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        if(!p.getBoolean("notify",false)||!p.getBoolean("confirmed",false)||p.getBoolean("closed",false)||!permitted(c)){
            scheduler.cancel(JOB);return;
        }
        if(scheduler.getPendingJob(JOB)==null)scheduler.schedule(new JobInfo.Builder(JOB,new ComponentName(c,SupportJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*3600000L).build());
    }
    static String latest(JSONObject result){
        JSONArray replies=result.optJSONArray("replies");
        if(replies==null||replies.length()==0)return "";
        JSONObject last=replies.optJSONObject(replies.length()-1);
        return last==null?"":last.optString("id","");
    }
    @Override public boolean onStartJob(JobParameters job){
        worker=new Thread(()->{
            try{
                SharedPreferences p=getSharedPreferences("support-private",0);
                String id=p.getString("id",""),token=p.getString("token","");
                if(!p.getBoolean("notify",false)||!p.getBoolean("confirmed",false)||p.getBoolean("closed",false)||!permitted(this)||!id.matches("[a-f0-9]{32}")||!token.matches("[a-f0-9]{64}"))return;
                JSONObject result=SupportActivity.request("GET","/v1/tickets/"+id,null,token);
                if(Thread.currentThread().isInterrupted()||!id.equals(p.getString("id",""))||!p.getBoolean("notify",false)||p.getBoolean("closed",false)||!permitted(this))return;
                String last=latest(result);
                if(!last.isEmpty()&&!last.equals(p.getString("seenReply",""))&&!last.equals(p.getString("notifiedReply",""))){
                    NotificationManager n=getSystemService(NotificationManager.class);
                    n.createNotificationChannel(new NotificationChannel("support","Respostas do suporte",NotificationManager.IMPORTANCE_DEFAULT));
                    PendingIntent open=PendingIntent.getActivity(this,JOB,new Intent(this,SupportActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                    n.notify(JOB,new Notification.Builder(this,"support").setSmallIcon(R.drawable.ic_logo).setContentTitle("EnderLink: nova resposta")
                        .setContentText("Abra o suporte para consultar.").setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build());
                    p.edit().putString("notifiedReply",last).apply();
                }
                if("closed".equals(result.optString("state")))p.edit().putBoolean("closed",true).apply();
            }catch(Exception ignored){}finally{if(!Thread.currentThread().isInterrupted())jobFinished(job,false);}
        });worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters p){if(worker!=null)worker.interrupt();return false;}
}
