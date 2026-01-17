package com.example.x2cordova;

import android.app.Application;
import android.util.Log;
import com.example.cordovaperformance.WebViewManager;

public class App extends Application {
    
    private static final String TAG = "App";
    
    @Override
    public void onCreate() {
        super.onCreate();
        
        Log.d(TAG, "🚀 Application starting...");
        
        // ✅ STEP 1: Pre-parse plugins during app startup
        // This happens once, before any activity
        new Thread(() -> {
            try {
                Thread.sleep(50); // Let app initialize first
                
                Log.d(TAG, "📋 Pre-parsing plugin metadata...");
                WebViewManager.getInstance().preparePluginMetadata(this);
                
            } catch (Exception e) {
                Log.e(TAG, "Error in plugin preparation", e);
            }
        }).start();
    }
}