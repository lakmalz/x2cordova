package com.example.cordovaperformance;

import android.content.Context;
import android.util.Log;
import android.view.ViewGroup;
import androidx.appcompat.app.AppCompatActivity;
import org.apache.cordova.*;
import org.apache.cordova.engine.SystemWebView;
import org.apache.cordova.engine.SystemWebViewEngine;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;

public class WebViewManager {
    private static final String TAG = "WebViewPerformance";
    private static WebViewManager instance;
    
    private SystemWebView systemWebView;
    private SystemWebViewEngine webViewEngine;
    private CordovaWebView cordovaWebView;
    private CordovaInterfaceImpl currentCordovaInterface;
    
    private ArrayList<PluginEntry> preparedPluginEntries;
    private CordovaPreferences preparedPreferences;
    
    private boolean isPreloaded = false;
    private boolean pluginsPreloaded = false;
    private long pluginInitStartTime = 0;
    private long pluginInitEndTime = 0;

    private WebViewManager() {}

    public static synchronized WebViewManager getInstance() {
        if (instance == null) {
            instance = new WebViewManager();
        }
        return instance;
    }

    /**
     * ✅ Prepare plugin metadata from config.xml
     */
    public void preparePluginMetadata(Context context) {
        if (pluginsPreloaded) {
            Log.d(TAG, "⚡ Plugin metadata already prepared");
            return;
        }
        
        long startTime = System.currentTimeMillis();
        Log.d(TAG, "📋 Preparing plugin metadata...");
        
        try {
            ConfigXmlParser parser = new ConfigXmlParser();
            parser.parse(context);
            
            preparedPluginEntries = parser.getPluginEntries();
            preparedPreferences = parser.getPreferences();
            
            pluginsPreloaded = true;
            
            long duration = System.currentTimeMillis() - startTime;
            Log.d(TAG, "✅ Plugin metadata prepared in " + duration + "ms");
            Log.d(TAG, "📦 Found " + preparedPluginEntries.size() + " plugins");
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error preparing plugin metadata", e);
            e.printStackTrace();
            pluginsPreloaded = false;
        }
    }

    /**
     * ✅ CORRECTED: Preload WebView with plugins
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
            // Use Application Context for WebView
            Context appContext = activity.getApplicationContext();
            
            long webViewStart = System.currentTimeMillis();
            systemWebView = new SystemWebView(appContext);
            long webViewEnd = System.currentTimeMillis();
            Log.d(TAG, "⏱️  SystemWebView creation: " + (webViewEnd - webViewStart) + "ms");
            
            // Configure WebView settings
            configureWebViewSettings();
            
            // Create Cordova components
            long cordovaStart = System.currentTimeMillis();
            currentCordovaInterface = new CordovaInterfaceImpl(activity);
            webViewEngine = new SystemWebViewEngine(systemWebView);
            cordovaWebView = new CordovaWebViewImpl(webViewEngine);
            long cordovaEnd = System.currentTimeMillis();
            Log.d(TAG, "⏱️  Cordova components: " + (cordovaEnd - cordovaStart) + "ms");
            
            // ✅ CORRECT: Initialize with proper signature
            pluginInitStartTime = System.currentTimeMillis();
            Log.d(TAG, "🔌 Initializing plugins (" + preparedPluginEntries.size() + ")...");
            
            cordovaWebView.init(currentCordovaInterface, preparedPluginEntries, preparedPreferences);
            
            pluginInitEndTime = System.currentTimeMillis();
            long pluginDuration = pluginInitEndTime - pluginInitStartTime;
            Log.d(TAG, "⏱️  Plugin initialization: " + pluginDuration + "ms");
            
            // Verify plugins
            verifyPluginsInitialized();
            
            // Load URL
            if (url != null && !url.isEmpty()) {
                long urlStart = System.currentTimeMillis();
                cordovaWebView.loadUrlIntoView(url, false);
                long urlEnd = System.currentTimeMillis();
                Log.d(TAG, "⏱️  URL load: " + (urlEnd - urlStart) + "ms");
            }
            
            isPreloaded = true;
            
            long totalDuration = System.currentTimeMillis() - startTime;
            Log.d(TAG, "✅ WebView preloaded in " + totalDuration + "ms");
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error preloading WebView", e);
            e.printStackTrace();
            cleanup();
        }
    }

    /**
     * ✅ CORRECTED: Update activity context for plugins
     * This is the proper way to update plugin contexts
     */
    public void updateActivityContext(CordovaActivity newActivity) {
        if (cordovaWebView == null) {
            Log.w(TAG, "⚠️  No WebView to update");
            return;
        }
        
        Log.d(TAG, "🔄 Updating activity context for plugins...");
        
        try {
            PluginManager pluginManager = cordovaWebView.getPluginManager();
            
            if (pluginManager == null) {
                Log.e(TAG, "❌ PluginManager is null!");
                return;
            }
            
            // ✅ Create new CordovaInterface with new activity
            CordovaInterfaceImpl newCordovaInterface = new CordovaInterfaceImpl(newActivity);
            
            // ✅ CORRECT METHOD 1: Update CordovaInterface via reflection
            // The PluginManager holds a reference to CordovaInterface
            // We need to update it
            try {
                Field cordovaField = PluginManager.class.getDeclaredField("ctx");
                cordovaField.setAccessible(true);
                cordovaField.set(pluginManager, newCordovaInterface);
                Log.d(TAG, "✅ Updated PluginManager's CordovaInterface");
            } catch (Exception e) {
                Log.e(TAG, "❌ Failed to update PluginManager context via reflection", e);
            }
            
            // ✅ CORRECT METHOD 2: Update each plugin's cordova reference
            updateIndividualPluginContexts(pluginManager, newCordovaInterface);
            
            // Update our stored reference
            currentCordovaInterface = newCordovaInterface;
            
            // Notify plugins about lifecycle events
            pluginManager.onStart();
            pluginManager.onResume(false);
            
            Log.d(TAG, "✅ Activity context updated successfully");
            
            // Verify after update
            verifyPluginsAfterContextUpdate();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error updating activity context", e);
            e.printStackTrace();
        }
    }
    
    /**
     * ✅ Update each individual plugin's context
     */
    private void updateIndividualPluginContexts(PluginManager pluginManager, 
                                                 CordovaInterface newCordova) {
        if (preparedPluginEntries == null) return;
        
        Log.d(TAG, "🔄 Updating individual plugin contexts...");
        
        int updatedCount = 0;
        int failedCount = 0;
        
        for (PluginEntry entry : preparedPluginEntries) {
            try {
                CordovaPlugin plugin = pluginManager.getPlugin(entry.service);
                
                if (plugin != null) {
                    // Update the plugin's cordova reference
                    Field cordovaField = CordovaPlugin.class.getDeclaredField("cordova");
                    cordovaField.setAccessible(true);
                    cordovaField.set(plugin, newCordova);
                    
                    updatedCount++;
                    Log.d(TAG, "  ✅ Updated " + entry.service);
                } else {
                    Log.w(TAG, "  ⚠️  Plugin not found: " + entry.service);
                    failedCount++;
                }
            } catch (Exception e) {
                Log.e(TAG, "  ❌ Failed to update " + entry.service + ": " + e.getMessage());
                failedCount++;
            }
        }
        
        Log.d(TAG, "📊 Context update: " + updatedCount + " updated, " + failedCount + " failed");
    }
    
    /**
     * ✅ Verify plugins after context update
     */
    private void verifyPluginsAfterContextUpdate() {
        if (cordovaWebView == null) return;
        
        Log.d(TAG, "🔍 Verifying plugins after context update...");
        
        PluginManager pluginManager = cordovaWebView.getPluginManager();
        if (pluginManager == null) return;
        
        int activeCount = 0;
        int inactiveCount = 0;
        
        for (PluginEntry entry : preparedPluginEntries) {
            CordovaPlugin plugin = pluginManager.getPlugin(entry.service);
            
            if (plugin != null) {
                boolean hasWebView = plugin.webView != null;
                boolean hasCordova = plugin.cordova != null;
                boolean hasActivity = false;
                
                if (plugin.cordova != null) {
                    try {
                        hasActivity = plugin.cordova.getActivity() != null;
                    } catch (Exception e) {
                        // Ignore
                    }
                }
                
                if (hasWebView && hasCordova && hasActivity) {
                    activeCount++;
                    Log.d(TAG, "  ✅ " + entry.service + " - ACTIVE");
                } else {
                    inactiveCount++;
                    Log.w(TAG, "  ⚠️  " + entry.service + " - INACTIVE (WebView:" + 
                          hasWebView + ", Cordova:" + hasCordova + ", Activity:" + hasActivity + ")");
                }
            } else {
                inactiveCount++;
                Log.e(TAG, "  ❌ " + entry.service + " - NOT FOUND");
            }
        }
        
        Log.d(TAG, "📊 After update: " + activeCount + " active, " + inactiveCount + " inactive");
    }

    /**
     * ✅ Verify plugins during initial load
     */
    private void verifyPluginsInitialized() {
        if (cordovaWebView == null) return;
        
        PluginManager pluginManager = cordovaWebView.getPluginManager();
        if (pluginManager == null) {
            Log.e(TAG, "❌ PluginManager is null!");
            return;
        }
        
        Log.d(TAG, "🔍 Verifying plugin initialization...");
        
        int initializedCount = 0;
        int failedCount = 0;
        
        for (PluginEntry entry : preparedPluginEntries) {
            CordovaPlugin plugin = pluginManager.getPlugin(entry.service);
            
            if (plugin != null) {
                initializedCount++;
                Log.d(TAG, "  ✅ " + entry.service + " - INITIALIZED");
            } else {
                failedCount++;
                Log.e(TAG, "  ❌ " + entry.service + " - FAILED");
            }
        }
        
        Log.d(TAG, "📊 Plugin Status: " + initializedCount + " initialized, " + failedCount + " failed");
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

    public void detachWebView() {
        if (systemWebView != null && systemWebView.getParent() != null) {
            ((ViewGroup) systemWebView.getParent()).removeView(systemWebView);
        }
    }

    public void markAsConsumed() {
        isPreloaded = false;
    }

    public void cleanup() {
        Log.d(TAG, "🧹 Cleaning up WebViewManager");
        
        if (cordovaWebView != null) {
            try {
                cordovaWebView.handleDestroy();
            } catch (Exception e) {
                Log.e(TAG, "Error destroying CordovaWebView", e);
            }
            cordovaWebView = null;
        }
        
        if (systemWebView != null) {
            try {
                systemWebView.clearCache(true);
                systemWebView.clearHistory();
                systemWebView.clearFormData();
                systemWebView.destroy();
            } catch (Exception e) {
                Log.e(TAG, "Error destroying SystemWebView", e);
            }
            systemWebView = null;
        }
        
        isPreloaded = false;
        pluginsPreloaded = false;
        webViewEngine = null;
        currentCordovaInterface = null;
        preparedPluginEntries = null;
        preparedPreferences = null;
    }
    
    public long getPluginInitializationTime() {
        return pluginInitEndTime - pluginInitStartTime;
    }
}