package com.olan.enderlink;
import android.app.*;import android.app.job.*;import android.content.*;import android.os.*;
public final class UpdateJob extends JobService {
    private volatile Thread worker;
    static int hours(Context c){int n=c.getSharedPreferences("settings",0).getInt("updateHours",24);return n==6||n==12?n:24;}
    static void schedule(Context c,boolean enabled){
        JobScheduler s=c.getSystemService(JobScheduler.class);
        if(!enabled){s.cancel(72);return;}
        long interval=hours(c)*3600000L;
        JobInfo existing=s.getPendingJob(72);if(existing!=null&&existing.getIntervalMillis()==interval)return;
        s.schedule(new JobInfo.Builder(72,new ComponentName(c,UpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(interval).build());
    }
    public boolean onStartJob(JobParameters p){
        worker=new Thread(()->{
            try{
                boolean beta=getSharedPreferences("settings",0).getBoolean("beta",false);
                Updater.Release r=Updater.refresh(this,beta);
                if(r!=null&&!Thread.currentThread().isInterrupted()&&beta==getSharedPreferences("settings",0).getBoolean("beta",false)){
                    NotificationManager n=getSystemService(NotificationManager.class);
                    n.createNotificationChannel(new NotificationChannel("updates","Atualizações",NotificationManager.IMPORTANCE_DEFAULT));
                    PendingIntent open=PendingIntent.getActivity(this,72,new Intent(this,MainActivity.class).putExtra("updates",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                    n.notify(72,new Notification.Builder(this,"updates").setSmallIcon(R.drawable.ic_logo).setContentTitle("EnderLink: atualização disponível").setContentText(r.tag+" • toque para verificar").setContentIntent(open).setAutoCancel(true).build());
                }
            }catch(Exception ignored){}finally{jobFinished(p,false);}
        });worker.start();return true;
    }
    public boolean onStopJob(JobParameters p){if(worker!=null)worker.interrupt();return false;}
}
