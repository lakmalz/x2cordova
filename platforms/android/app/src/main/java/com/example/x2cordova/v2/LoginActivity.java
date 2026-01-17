package com.example.x2cordova;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import androidx.appcompat.app.AppCompatActivity;
import com.example.cordovaperformance.WebViewManager;

public class LoginActivity extends AppCompatActivity {
    
    private static final String TAG = "LoginActivity";
    private boolean loginSuccessful = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        
        // ✅ STEP 2: Preload WebView with plugins while user is logging in
        preloadWebViewWithPlugins();
    }
    
    private void preloadWebViewWithPlugins() {
        new Thread(() -> {
            try {
                // Wait a bit for UI to render
                Thread.sleep(100);
                
                runOnUiThread(() -> {
                    Log.d(TAG, "🚀 Preloading WebView with initialized plugins...");
                    
                    WebViewManager manager = WebViewManager.getInstance();
                    
                    // Ensure plugin metadata is prepared
                    if (!manager.arePluginsPrepared()) {
                        manager.preparePluginMetadata(this);
                    }
                    
                    // ✅ Preload WebView with plugins
                    String url = "file:///android_asset/www/index.html";
                    manager.preloadWebViewWithPlugins(this, url);
                    
                    Log.d(TAG, "✅ WebView preloaded - ready for MainActivity");
                });
                
            } catch (Exception e) {
                Log.e(TAG, "Error preloading WebView", e);
            }
        }).start();
    }
    
    private void onLoginSuccess() {
        loginSuccessful = true;
        
        Log.d(TAG, "✅ Login successful - launching MainActivity");
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        
        // Keep LoginActivity alive to maintain WebView reference
        // or finish() to clear from back stack
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (isFinishing() && !loginSuccessful) {
            Log.d(TAG, "🧹 Login cancelled - cleaning up");
            WebViewManager.getInstance().cleanup();
        }
    }
}