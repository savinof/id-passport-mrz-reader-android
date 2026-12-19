package it.links.scanmrz;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class FrontPicActivity extends AppCompatActivity {
    private boolean passport;
    private final ActivityResultLauncher<String> camera = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) startScan();
                else Toast.makeText(this, R.string.camera_required, Toast.LENGTH_LONG).show();
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) passport = state.getBoolean("passport");
        setContentView(R.layout.activity_front_pic);
        findViewById(R.id.btnCie).setOnClickListener(v -> choose(false));
        findViewById(R.id.btnPe).setOnClickListener(v -> choose(true));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("passport", passport);
        super.onSaveInstanceState(state);
    }

    private void choose(boolean isPassport) {
        passport = isPassport;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) startScan();
        else camera.launch(Manifest.permission.CAMERA);
    }

    private void startScan() {
        MainActivity.isPE = passport;
        MainActivity.REQUEST_TYPE = passport ? MainActivity.REAR_PIC_REQUEST : MainActivity.FRONT_PIC_REQUEST;
        ShowPreviewActivity.fotoFronte = null;
        ShowPreviewActivity.fotoRetro = null;
        startActivity(new Intent(this, MainActivity.class));
    }
}
