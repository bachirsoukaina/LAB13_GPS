package com.example.lab13_gps;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.android.volley.AuthFailureError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TrackingHomeActivity extends AppCompatActivity {

    private static final int LOC_PERM_CODE = 77;
    private static final String SAVE_ENDPOINT = "http://10.0.2.2/lab13_gps/saveCoord.php";

    private TextView tvStatus;
    private TextView tvCoordsDisplay;
    private Button btnOpenMap;

    private LocationManager locManager;
    private RequestQueue httpQueue;

    private double currentLat = 0.0;
    private double currentLng = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tracking_home);

        tvStatus       = findViewById(R.id.tv_status_label);
        tvCoordsDisplay = findViewById(R.id.tv_coords_display);
        btnOpenMap     = findViewById(R.id.btn_open_map);

        httpQueue  = Volley.newRequestQueue(getApplicationContext());
        locManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        btnOpenMap.setOnClickListener(v ->
            startActivity(new Intent(TrackingHomeActivity.this, LiveMapActivity.class))
        );

        checkAndRequestPermissions();
    }

    private void checkAndRequestPermissions() {
        boolean fineOk   = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)   == PackageManager.PERMISSION_GRANTED;
        boolean coarseOk = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (fineOk && coarseOk) {
            beginTracking();
        } else {
            ActivityCompat.requestPermissions(this,
                new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                }, LOC_PERM_CODE);
        }
    }

    private void beginTracking() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        tvStatus.setText("GPS actif — en écoute...");

        locManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            45000,   // toutes les 45 secondes
            100,     // ou tous les 100 mètres
            new LocationListener() {
                @Override
                public void onLocationChanged(@NonNull Location loc) {
                    currentLat = loc.getLatitude();
                    currentLng = loc.getLongitude();

                    String display = String.format(Locale.getDefault(),
                        "Lat: %.6f\nLng: %.6f\nAlt: %.1fm  |  Précision: ±%.0fm",
                        currentLat, currentLng, loc.getAltitude(), loc.getAccuracy());

                    tvCoordsDisplay.setText(display);
                    tvStatus.setText("Position mise à jour ✓");

                    pushCoordinates(currentLat, currentLng);
                }

                @Override public void onProviderEnabled(@NonNull String p)  { tvStatus.setText("GPS activé"); }
                @Override public void onProviderDisabled(@NonNull String p) { tvStatus.setText("GPS désactivé ⚠"); }
                @Override public void onStatusChanged(String p, int s, Bundle e) {}
            }
        );
    }

    private void pushCoordinates(final double lat, final double lng) {
        StringRequest req = new StringRequest(Request.Method.POST, SAVE_ENDPOINT,
            response -> { /* succès silencieux */ },
            error    -> Toast.makeText(this, "Erreur réseau: " + error.getMessage(), Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() throws AuthFailureError {
                String deviceId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
                String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());

                Map<String, String> body = new HashMap<>();
                body.put("lat",       String.valueOf(lat));
                body.put("lng",       String.valueOf(lng));
                body.put("timestamp", ts);
                body.put("device_id", deviceId);
                return body;
            }
        };
        httpQueue.add(req);
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == LOC_PERM_CODE && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            beginTracking();
        } else {
            Toast.makeText(this, "Permission GPS refusée — fonctionnement limité.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        locManager.removeUpdates(location -> {});
    }
}