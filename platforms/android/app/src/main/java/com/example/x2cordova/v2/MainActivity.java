package com.example.x2cordova;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import org.apache.cordova.CordovaWebView;
import com.example.cordovaperformance.WebViewManager;

public class MainActivity extends CordovaActivity {
    
    private static final String TAG = "MainActivity";
    private long activityCreateTime;
    private boolean usingPreloadedWebView = false;
    
    @Override
    public void onCreate(Bundle savedInstanceState) {
        activityCreateTime = System.currentTimeMillis();
        Log.d(TAG, "🏁 MainActivity.onCreate() started");
        
        super.onCreate(savedInstanceState);
        
        // Initialize (will use preloaded WebView via makeWebView())
        init();
        
        // ✅ STEP 3: Update activity context if using preloaded WebView
        if (usingPreloadedWebView) {
            Log.d(TAG, "🔄 Updating plugin contexts to MainActivity...");
            WebViewManager.getInstance().updateActivityContext(this);
        }
        
        // Load the app URL (or navigate using hash if already loaded)
        if (!usingPreloadedWebView) {
            loadUrl(launchUrl);
        } else {
            // WebView already loaded, just navigate if needed
            Log.d(TAG, "⚡ Using preloaded content");
            navigateToView("#home"); // or your SSO hash
        }
        
        long totalTime = System.currentTimeMillis() - activityCreateTime;
        Log.d(TAG, "✅ MainActivity.onCreate() completed in " + totalTime + "ms");
    }
    
    @Override
    protected CordovaWebView makeWebView() {
        Log.d(TAG, "🔧 makeWebView() called");
        
        WebViewManager manager = WebViewManager.getInstance();
        
        // ✅ Check for preloaded WebView with plugins
        if (manager.isPreloaded()) {
            CordovaWebView preloadedWebView = manager.getCordovaWebView();
            
            if (preloadedWebView != null) {
                Log.d(TAG, "✅ Using PRELOADED WebView with initialized plugins");
                
                // Detach from previous parent
                manager.detachWebView();
                
                usingPreloadedWebView = true;
                manager.markAsConsumed();
                
                return preloadedWebView;
            }
        }
        
        Log.d(TAG, "⚠️  No preloaded WebView, creating fresh instance");
        return super.makeWebView();
    }
    
    @Override
    protected void onWebViewInitialized() {
        super.onWebViewInitialized();
        
        long initTime = System.currentTimeMillis() - activityCreateTime;
        Log.d(TAG, "🎉 WebView initialized in " + initTime + "ms");
        
        // Show WebView
        if (appView != null) {
            appView.getView().setVisibility(View.VISIBLE);
            if (progressBar != null) {
                progressBar.setVisibility(View.GONE);
            }
        }
        
        // Test plugins
        testPlugins();
    }
    
    private void navigateToView(String hash) {
        if (appView != null && appView.getEngine() != null) {
            String js = "window.location.hash = '" + hash + "';";
            appView.getEngine().evaluateJavascript(js, null);
            Log.d(TAG, "📍 Navigated to: " + hash);
        }
    }
    
    private void testPlugins() {
        if (appView == null) return;
        
        String testScript = 
            "console.log('=== Plugin Test ===');" +
            "console.log('Cordova version:', cordova.version);" +
            "console.log('Platform:', cordova.platformId);" +
            "if (window.cordova && cordova.plugins) {" +
            "  console.log('Available plugins:', Object.keys(cordova.plugins));" +
            "  console.log('✅ Plugins are READY!');" +
            "} else {" +
            "  console.error('❌ Plugins NOT available!');" +
            "}" +
            "'Plugin test executed'";
        
        appView.getEngine().evaluateJavascript(testScript, result -> {
            Log.d(TAG, "Plugin test result: " + result);
        });
        
        // Test specific plugin call
        testSpecificPlugin();
    }
    
    private void testSpecificPlugin() {
        // Example: Test Device plugin
        String deviceTest = 
            "if (window.device) {" +
            "  console.log('Device model:', device.model);" +
            "  console.log('Device platform:', device.platform);" +
            "  console.log('✅ Device plugin working!');" +
            "  'Device: ' + device.model;" +
            "} else {" +
            "  console.error('❌ Device plugin not available!');" +
            "  'Device plugin not available';" +
            "}";
        
        appView.getEngine().evaluateJavascript(deviceTest, result -> {
            Log.d(TAG, "Device plugin test: " + result);
        });
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        
        // Ensure plugins receive lifecycle events
        if (usingPreloadedWebView && appView != null) {
            Log.d(TAG, "🔄 Notifying plugins of onResume");
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        
        if (usingPreloadedWebView && appView != null) {
            Log.d(TAG, "🔄 Notifying plugins of onPause");
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        if (isFinishing()) {
            Log.d(TAG, "🧹 Activity finishing");
            // WebViewManager will handle cleanup
        }
    }
}