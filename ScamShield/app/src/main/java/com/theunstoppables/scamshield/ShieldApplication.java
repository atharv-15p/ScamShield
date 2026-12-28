package com.theunstoppables.scamshield;

import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

// Keep the analysis shortcut accessible from the existing single-activity dashboard.
public final class ShieldApplication extends Application implements Application.ActivityLifecycleCallbacks {
    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }
    @Override public void onActivityCreated(Activity a, Bundle state) {
        if (!a.getClass().getName().equals("com.theunstoppables.scamshield.MainActivity")) return;
        a.getWindow().getDecorView().post(() -> {
            if (a.isDestroyed() || a.isFinishing()) return;
            FrameLayout content = a.findViewById(android.R.id.content);
            View dashboard = content.getChildAt(0);
            if (dashboard == null) return;
            Button button = new Button(a);
            button.setText("Live call analysis   ›");
            button.setTextSize(18);
            button.setAllCaps(false);
            button.setTextColor(0xff36d6c5);
            button.setBackgroundColor(0xff142438);
            button.setOnClickListener(v -> a.startActivity(new Intent(a, CallAnalysisActivity.class)));
            button.setOnApplyWindowInsetsListener((v,insets) -> {
                int[] position=new int[2];
                content.getLocationInWindow(position);
                int top=Math.max(0,insets.getSystemWindowInsetTop()-position[1]);
                v.setPadding(0,top+12,0,12);
                int height=Math.round(54*a.getResources().getDisplayMetrics().density);
                v.setMinimumHeight(top+height);
                return insets;
            });
            button.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)dashboard.getLayoutParams();
                if(lp.topMargin!=b){lp.topMargin=b;dashboard.setLayoutParams(lp);}
            });
            content.addView(button,new FrameLayout.LayoutParams(-1,-2));
            button.requestApplyInsets();
        });
    }
    public void onActivityStarted(Activity a){}
    public void onActivityResumed(Activity a){}
    public void onActivityPaused(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a, Bundle b){}
    public void onActivityDestroyed(Activity a){}
}
