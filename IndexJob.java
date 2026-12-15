package app.hutaoking.mellow;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

public final class IndexJob extends JobService {
    static final int RECENT=814,COMPLETE=815;
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(js==null)return;
        for(int id:new int[]{RECENT,COMPLETE}){
            if(js.getPendingJob(id)!=null)continue;
            boolean wide=id==COMPLETE;
            JobInfo job=new JobInfo.Builder(id,new ComponentName(c,IndexJob.class))
              .setRequiredNetworkType(wide?JobInfo.NETWORK_TYPE_UNMETERED:JobInfo.NETWORK_TYPE_ANY)
              .setPersisted(true).setRequiresCharging(wide).setPeriodic(wide?86400000L:1800000L).build();
            js.schedule(job);
        }
    }
    final ExecutorService pool=Executors.newSingleThreadExecutor();
    final java.util.Map<Integer,Future<?>> tasks=new java.util.HashMap<>();
    public boolean onStartJob(JobParameters params){
        int id=params.getJobId();
        tasks.put(id,pool.submit(()->{
            Series.sync(getApplicationContext(),false,id==COMPLETE);
            if(!Thread.currentThread().isInterrupted())new Handler(Looper.getMainLooper()).post(()->{
                if(tasks.remove(id)!=null)jobFinished(params,false);
            });
        }));
        return true;
    }
    public boolean onStopJob(JobParameters p){
        Future<?> task=tasks.remove(p.getJobId());
        if(task!=null)task.cancel(true);
        return false;
    }
    public void onDestroy(){pool.shutdownNow();super.onDestroy();}
}
