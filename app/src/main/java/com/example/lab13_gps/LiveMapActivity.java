package com.example.lab13_gps;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

public class LiveMapActivity extends AppCompatActivity {

    private static final String FETCH_ENDPOINT = "http://10.0.2.2/lab13_gps/fetchCoords.php";

    private MapView osmMap;
    private ProgressBar pbLoading;
    private TextView tvMarkerCount;
    private RequestQueue httpQueue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(getApplicationContext(),
            getSharedPreferences("osm_prefs", MODE_PRIVATE));

        setContentView(R.layout.activity_live_map);

        osmMap        = findViewById(R.id.osm_map_view);
        pbLoading     = findViewById(R.id.pb_map_loading);
        tvMarkerCount = findViewById(R.id.tv_marker_count);

        osmMap.setTileSource(TileSourceFactory.MAPNIK);
        osmMap.setMultiTouchControls(true);
        osmMap.setBuiltInZoomControls(false);
        osmMap.getController().setZoom(14.0);
        osmMap.getController().setCenter(new GeoPoint(33.5731, -7.5898)); // Casablanca par défaut

        httpQueue = Volley.newRequestQueue(getApplicationContext());
        fetchAndRenderPoints();
    }

    private void fetchAndRenderPoints() {
        JsonObjectRequest req = new JsonObjectRequest(
            Request.Method.GET, FETCH_ENDPOINT, null,
            response -> {
                pbLoading.setVisibility(View.GONE);
                try {
                    JSONArray coords = response.getJSONArray("records");
                    plotPointsOnMap(coords);
                } catch (JSONException e) {
                    Toast.makeText(this, "Erreur parsing JSON", Toast.LENGTH_SHORT).show();
                }
            },
            error -> {
                pbLoading.setVisibility(View.GONE);
                Toast.makeText(this, "Impossible de charger les données", Toast.LENGTH_LONG).show();
            }
        );
        httpQueue.add(req);
    }

    private void plotPointsOnMap(JSONArray coords) throws JSONException {
        List<GeoPoint> pathPoints = new ArrayList<>();

        for (int i = 0; i < coords.length(); i++) {
            JSONObject rec = coords.getJSONObject(i);
            double lat = rec.getDouble("lat");
            double lng = rec.getDouble("lng");
            String ts  = rec.optString("timestamp", "");

            GeoPoint gp = new GeoPoint(lat, lng);
            pathPoints.add(gp);

            Marker pin = new Marker(osmMap);
            pin.setPosition(gp);
            pin.setTitle("Point #" + (i + 1));
            pin.setSnippet(ts);
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            pin.setIcon(new BitmapDrawable(getResources(), buildDotMarker(i == 0)));

            osmMap.getOverlays().add(pin);
        }

        // Tracer une ligne reliant les points (trajectoire)
        if (pathPoints.size() > 1) {
            Polyline trail = new Polyline();
            trail.setPoints(pathPoints);
            trail.getOutlinePaint().setColor(Color.parseColor("#3949AB"));
            trail.getOutlinePaint().setStrokeWidth(5f);
            osmMap.getOverlays().add(0, trail);
        }

        // Centrer sur le dernier point
        if (!pathPoints.isEmpty()) {
            osmMap.getController().animateTo(pathPoints.get(0));
        }

        tvMarkerCount.setText(coords.length() + " point(s) affiché(s)");
        osmMap.invalidate();
    }

    /** Génère un marqueur circulaire programmatiquement — pas besoin de fichier PNG */
    private Bitmap buildDotMarker(boolean isLatest) {
        int size = 40;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(isLatest ? Color.parseColor("#E53935") : Color.parseColor("#3949AB"));
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2, fill);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setColor(Color.WHITE);
        border.setStrokeWidth(3f);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2, border);

        return bmp;
    }

    @Override
    protected void onResume()  { super.onResume();  osmMap.onResume(); }
    @Override
    protected void onPause()   { super.onPause();   osmMap.onPause(); }
    @Override
    protected void onDestroy() { super.onDestroy(); osmMap.onDetach(); }
}