package it.eventradar.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.widget.Toast;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int LOCATION_PERMISSION = 50;
    private static final int PICK_IMAGE = 51;
    private WebView web;
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private Intent pendingShare;
    private boolean pageReady = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(20,43,56));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(241,245,244));
        setContentView(web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                if (url.equals("file:///android_asset/index.html")) {
                    pageReady = true;
                    if (pendingShare != null) { consumeShare(pendingShare); pendingShare = null; }
                }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri uri = req.getUrl();
                if ("file".equals(uri.getScheme())) return !uri.toString().startsWith("file:///android_asset/");
                openExternal(uri.toString());
                return true;
            }
        });
        pendingShare = getIntent();
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if (pageReady) consumeShare(intent); else pendingShare = intent;
    }

    private void post(String method, String payload) {
        runOnUiThread(() -> web.evaluateJavascript("window." + method + "(" + JSONObject.quote(payload) + ")", null));
    }
    private void openExternal(String url) {
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return;
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception e) { Toast.makeText(this, "Collegamento non disponibile", Toast.LENGTH_SHORT).show(); }
    }
    private void consumeShare(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String type = intent.getType();
        if (type != null && type.startsWith("image/")) {
            Uri uri = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class)
                : intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) readImage(uri);
        } else {
            CharSequence shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
            if (shared != null) post("receiveSharedText", shared.toString());
        }
    }
    private void readImage(Uri uri) {
        try {
            InputImage image = InputImage.fromFilePath(this, uri);
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                .addOnSuccessListener(result -> post("receiveSharedText", result.getText()))
                .addOnFailureListener(e -> post("showNativeStatus", "Lettura locandina non riuscita: " + e.getMessage()));
        } catch (Exception e) { post("showNativeStatus", "Immagine non leggibile: " + e.getMessage()); }
    }
    private void locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION);
            return;
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            String provider = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : LocationManager.GPS_PROVIDER;
            if (!lm.isProviderEnabled(provider)) { post("showNativeStatus", "Attiva la localizzazione del telefono."); return; }
            Location last = lm.getLastKnownLocation(provider);
            if (last != null) post("receiveLocation", last.getLatitude() + "," + last.getLongitude());
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, getMainExecutor(), location -> {
                    if (location != null) post("receiveLocation", location.getLatitude() + "," + location.getLongitude());
                    else if (last == null) post("showNativeStatus", "Posizione non trovata. Riprova all'aperto.");
                });
            } else {
                lm.requestSingleUpdate(provider, new LocationListener() {
                    @Override public void onLocationChanged(Location location) { post("receiveLocation", location.getLatitude() + "," + location.getLongitude()); }
                    @Override public void onStatusChanged(String p,int s,Bundle b) {}
                    @Override public void onProviderEnabled(String p) {}
                    @Override public void onProviderDisabled(String p) {}
                }, Looper.getMainLooper());
            }
        } catch (Exception e) { post("showNativeStatus", "GPS: " + e.getMessage()); }
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode == LOCATION_PERMISSION && grants.length > 0) {
            boolean yes = false; for (int g : grants) yes |= g == PackageManager.PERMISSION_GRANTED;
            if (yes) locate(); else post("showNativeStatus", "Permesso posizione non concesso.");
        }
    }
    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req,result,data);
        if (req == PICK_IMAGE && result == RESULT_OK && data != null && data.getData() != null) readImage(data.getData());
    }
    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        network.shutdownNow(); if (web != null) web.destroy(); super.onDestroy();
    }

    private class Bridge {
        @JavascriptInterface public void refreshCatalog() {
            network.execute(() -> {
                HttpURLConnection c = null;
                try {
                    URL u = new URL("https://raw.githubusercontent.com/nunziorock87/eventradar-android/main/catalog.json");
                    c = (HttpURLConnection) u.openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(15000);
                    c.setRequestProperty("Accept", "application/json");
                    c.setUseCaches(false);
                    if (c.getResponseCode()!=200) throw new Exception("HTTP "+c.getResponseCode());
                    StringBuilder response = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                        char[] buffer = new char[4096]; int n;
                        while ((n=reader.read(buffer))!=-1) {
                            response.append(buffer,0,n);
                            if(response.length()>2500000) throw new Exception("Catalogo troppo grande");
                        }
                    }
                    JSONObject root = new JSONObject(response.toString());
                    if(root.optJSONArray("events")==null) throw new Exception("Dati non validi");
                    post("receiveCatalog",root.toString());
                } catch (Exception ex) { post("catalogError",ex.getMessage()==null?"rete non disponibile":ex.getMessage()); }
                finally { if(c!=null)c.disconnect(); }
            });
        }
        @JavascriptInterface public void requestLocation() { runOnUiThread(MainActivity.this::locate); }
        @JavascriptInterface public void pickImage() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
                startActivityForResult(i,PICK_IMAGE);
            });
        }
        @JavascriptInterface public void openUrl(String url) { runOnUiThread(() -> openExternal(url)); }
        @JavascriptInterface public void saveTicketmasterKey(String key) {
            getPreferences(MODE_PRIVATE).edit().putString("ticketmaster_key",key.trim()).apply();
        }
        @JavascriptInterface public boolean hasTicketmasterKey() {
            return !getPreferences(MODE_PRIVATE).getString("ticketmaster_key", "").isEmpty();
        }
        @JavascriptInterface public void syncTicketmaster(double lat, double lon, int radiusKm) {
            String key = getPreferences(MODE_PRIVATE).getString("ticketmaster_key", "");
            if (key.isEmpty()) { post("showNativeStatus", "Per Ticketmaster serve una chiave API gratuita."); return; }
            network.execute(() -> {
                HttpURLConnection connection = null;
                try {
                    String target = "https://app.ticketmaster.com/discovery/v2/events.json?apikey=" + URLEncoder.encode(key,"UTF-8")
                        + "&latlong=" + lat + "," + lon + "&radius=" + Math.max(10,Math.min(150,radiusKm))
                        + "&unit=km&countryCode=IT&size=100&sort=date,asc";
                    connection=(HttpURLConnection)new URL(target).openConnection();
                    connection.setConnectTimeout(12000); connection.setReadTimeout(12000);
                    if (connection.getResponseCode() != 200) throw new Exception("Ticketmaster HTTP " + connection.getResponseCode());
                    StringBuilder response=new StringBuilder();
                    try(BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                        String line; while ((line=reader.readLine())!=null && response.length()<1500000) response.append(line);
                    }
                    JSONObject root=new JSONObject(response.toString());
                    JSONArray normalized=new JSONArray();
                    JSONArray items=root.optJSONObject("_embedded") != null ? root.getJSONObject("_embedded").optJSONArray("events") : null;
                    if(items!=null) for(int i=0;i<items.length();i++) {
                        JSONObject event=items.optJSONObject(i); if(event==null)continue;
                        JSONObject dates=event.optJSONObject("dates");
                        JSONObject start=dates!=null?dates.optJSONObject("start"):null;
                        JSONObject embedded=event.optJSONObject("_embedded");
                        JSONArray venues=embedded!=null?embedded.optJSONArray("venues"):null;
                        JSONObject venue=venues!=null&&venues.length()>0?venues.optJSONObject(0):null;
                        JSONObject location=venue!=null?venue.optJSONObject("location"):null;
                        String date=start!=null?start.optString("localDate",""):"";
                        if(!date.matches("\\d{4}-\\d{2}-\\d{2}") || location==null)continue;
                        double a=location.optDouble("latitude",Double.NaN), b=location.optDouble("longitude",Double.NaN);
                        if(!Double.isFinite(a)||!Double.isFinite(b))continue;
                        JSONObject obj=new JSONObject();
                        obj.put("id","ticketmaster:"+event.optString("id"));obj.put("title",event.optString("name"));
                        obj.put("date",date);obj.put("lat",a);obj.put("lon",b);
                        obj.put("place",venue.optString("name", ""));obj.put("source","Ticketmaster");
                        obj.put("url",event.optString("url", ""));
                        JSONObject cls=event.optJSONArray("classifications")!=null?event.optJSONArray("classifications").optJSONObject(0):null;
                        JSONObject segment=cls!=null?cls.optJSONObject("segment"):null;
                        obj.put("category",segment!=null?segment.optString("name","Eventi"):"Eventi");
                        normalized.put(obj);
                    }
                    post("receiveEvents",normalized.toString());
                } catch(Exception e){post("showNativeStatus", "Sincronizzazione Ticketmaster: " + e.getMessage());}
                finally { if(connection!=null)connection.disconnect(); }
            });
        }
    }
}
