package com.example.cordovaperformance;

import android.content.Context;
import android.util.Log;
import androidx.appcompat.app.AppCompatActivity;
import org.apache.cordova.*;
import org.apache.cordova.engine.SystemWebView;
import org.apache.cordova.engine.SystemWebViewEngine;
import java.util.ArrayList;
import java.lang.ref.WeakReference;

public class WebViewManager {
    private static final String TAG = "WebViewPerformance";
    private static WebViewManager instance;
    
    // WebView components
    private SystemWebView systemWebView;
    private SystemWebViewEngine webViewEngine;
    private CordovaWebView cordovaWebView;
    
    // ✅ NEW: Pre-parsed plugin entries
    private ArrayList<PluginEntry> preparedPluginEntries;
    private CordovaPreferences preparedPreferences;
    
    // State tracking
    private boolean isPreloaded = false;
    private boolean pluginsPreloaded = false;
    
    private WebViewManager() {}

    public static synchronized WebViewManager getInstance() {
        if (instance == null) {
            instance = new WebViewManager();
        }
        return instance;
    }

    /**
     * ✅ STEP 1: Pre-parse config.xml and prepare plugin metadata
     * Call this from Application.onCreate() or LoginActivity.onCreate()
     */
    public void preparePluginMetadata(Context context) {
        if (pluginsPreloaded) {
            Log.d(TAG, "⚡ Plugin metadata already prepared");
            return;
        }
        
        long startTime = System.currentTimeMillis();
        Log.d(TAG, "📋 Preparing plugin metadata...");
        
        try {
            // Parse config.xml
            ConfigXmlParser parser = new ConfigXmlParser();
            parser.parse(context);
            
            // Store plugin entries and preferences
            preparedPluginEntries = parser.getPluginEntries();
            preparedPreferences = parser.getPreferences();
            
            pluginsPreloaded = true;
            
            long duration = System.currentTimeMillis() - startTime;
            Log.d(TAG, "✅ Plugin metadata prepared in " + duration + "ms");
            Log.d(TAG, "📦 Found " + preparedPluginEntries.size() + " plugins");
            
            // Log plugin list
            for (PluginEntry entry : preparedPluginEntries) {
                Log.d(TAG, "  - " + entry.service + " (" + entry.pluginClass + ")");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error preparing plugin metadata", e);
            pluginsPreloaded = false;
        }
    }

    /**
     * ✅ STEP 2: Preload WebView with prepared plugins
     * Call this from LoginActivity after preparePluginMetadata()
     */
    public void preloadWebViewWithPlugins(AppCompatActivity activity, String url) {
        if (isPreloaded && cordovaWebView != null) {
            Log.d(TAG, "⚡ WebView already preloaded");
            return;
        }
        
        if (!pluginsPreloaded) {
            Log.w(TAG, "⚠️  Plugin metadata not prepared, preparing now...");
            preparePluginMetadata(activity);
        }
        
        long startTime = System.currentTimeMillis();
        Log.d(TAG, "🚀 Preloading WebView with plugins...");
        
        try {
            // ✅ Use Application Context for WebView
            Context appContext = activity.getApplicationContext();
            
            // Create WebView
            systemWebView = new SystemWebView(appContext);
            
            // Configure settings
            configureWebViewSettings();
            
            // ✅ Create Cordova components with Activity context
            // We'll need to update this context later in MainActivity
            CordovaInterfaceImpl cordovaInterface = new CordovaInterfaceImpl(activity);
            
            // Create WebView engine
            webViewEngine = new SystemWebViewEngine(systemWebView);
            cordovaWebView = new CordovaWebViewImpl(webViewEngine);
            
            // ✅ Initialize with pre-loaded plugin entries
            Log.d(TAG, "🔌 Initializing " + preparedPluginEntries.size() + " plugins...");
            cordovaWebView.init(cordovaInterface, preparedPluginEntries, preparedPreferences);
            
            // Load URL
            if (url != null && !url.isEmpty()) {
                cordovaWebView.loadUrlIntoView(url, false);
            }
            
            isPreloaded = true;
            
            long duration = System.currentTimeMillis() - startTime;
            Log.d(TAG, "✅ WebView preloaded with plugins in " + duration + "ms");
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error preloading WebView", e);
            cleanup();
        }
    }
    
    /**
     * ✅ STEP 3: Update activity context when moving to MainActivity
     * CRITICAL for plugin lifecycle
     */
    public void updateActivityContext(CordovaActivity newActivity) {
        if (cordovaWebView == null) {
            Log.w(TAG, "⚠️  No WebView to update context");
            return;
        }
        
        Log.d(TAG, "🔄 Updating activity context for plugins...");
        
        try {
            // Get plugin manager
            PluginManager pluginManager = cordovaWebView.getPluginManager();
            
            if (pluginManager != null) {
                // ✅ Update CordovaInterface with new activity
                CordovaInterfaceImpl newCordovaInterface = new CordovaInterfaceImpl(newActivity);
                
                // Update the plugin manager's activity reference
                pluginManager.init(
                    cordovaWebView,
                    newCordovaInterface,
                    preparedPluginEntries,
                    preparedPreferences
                );
                
                // Notify plugins about the new activity
                pluginManager.onStart();
                pluginManager.onResume(false);
                
                Log.d(TAG, "✅ Activity context updated for all plugins");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error updating activity context", e);
        }
    }

    private void configureWebViewSettings() {
        android.webkit.WebSettings settings = systemWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(android.webkit.WebSettings.LOAD_DEFAULT);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
    }

    public CordovaWebView getCordovaWebView() {
        return cordovaWebView;
    }

    public SystemWebView getSystemWebView() {
        return systemWebView;
    }
    
    public ArrayList<PluginEntry> getPreparedPluginEntries() {
        return preparedPluginEntries;
    }
    
    public CordovaPreferences getPreparedPreferences() {
        return preparedPreferences;
    }

    public boolean isPreloaded() {
        return isPreloaded && cordovaWebView != null;
    }
    
    public boolean arePluginsPrepared() {
        return pluginsPreloaded;
    }

    public void detachWebView() {
        if (systemWebView != null && systemWebView.getParent() != null) {
            ((android.view.ViewGroup) systemWebView.getParent()).removeView(systemWebView);
        }
    }

    public void markAsConsumed() {
        isPreloaded = false;
    }

    public void cleanup() {
        Log.d(TAG, "🧹 Cleaning up WebViewManager");
        
        if (cordovaWebView != null) {
            cordovaWebView.handleDestroy();
            cordovaWebView = null;
        }
        
        if (systemWebView != null) {
            systemWebView.clearCache(true);
            systemWebView.clearHistory();
            systemWebView.destroy();
            systemWebView = null;
        }
        
        isPreloaded = false;
        pluginsPreloaded = false;
        webViewEngine = null;
        preparedPluginEntries = null;
        preparedPreferences = null;
    }
}